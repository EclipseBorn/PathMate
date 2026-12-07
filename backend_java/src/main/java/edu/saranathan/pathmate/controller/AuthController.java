package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.security.AuthUtils;
import edu.saranathan.pathmate.security.AuthenticatedUser;
import edu.saranathan.pathmate.security.JwtService;
import edu.saranathan.pathmate.service.EmailService;
import edu.saranathan.pathmate.service.OtpService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OtpService otpService;
    private final EmailService emailService;

    public AuthController(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            OtpService otpService,
            EmailService emailService
    ) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.otpService = otpService;
        this.emailService = emailService;
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(HttpServletRequest request) {
        AuthenticatedUser auth = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(auth);

        List<Map<String, Object>> rows = jdbc.queryForList(
                """
                SELECT u.id, u.username, u.full_name, u.name, u.register_number, u.roll_number, u.email,
                       u.stay_type, u.hostel_block, u.role, u.status, u.created_at, u.gender, u.travel_mode,
                       u.preferred_theme, d.name AS department_name, d.full_name AS department
                FROM users u
                LEFT JOIN departments d ON u.department_id = d.id
                WHERE u.id = ?
                """,
                userId
        );

        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "error", "User account no longer exists"));
        }

        Map<String, Object> u = rows.get(0);
        String status = str(u.get("status"), "active");
        if ("blocked".equalsIgnoreCase(status) || "inactive".equalsIgnoreCase(status)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "error", "Account has been deactivated or blocked"));
        }

        Map<String, Object> userDto = new LinkedHashMap<>();
        userDto.put("id", u.get("id"));
        userDto.put("username", u.get("username"));
        String fullName = u.get("full_name") != null ? String.valueOf(u.get("full_name")) : str(u.get("name"), "");
        userDto.put("full_name", fullName);
        userDto.put("name", fullName);
        userDto.put("register_number", u.get("register_number") != null ? u.get("register_number") : u.get("roll_number"));
        userDto.put("email", u.get("email"));
        userDto.put("department", u.get("department") != null ? u.get("department")
                : str(u.get("department_name"), "Computer Science & Engineering"));
        userDto.put("hosteller", "hostel".equalsIgnoreCase(str(u.get("stay_type"), "")));
        userDto.put("role", str(u.get("role"), "student"));
        userDto.put("status", status);
        userDto.put("created_at", u.get("created_at"));
        userDto.put("gender", str(u.get("gender"), "Male"));
        userDto.put("travel_mode", str(u.get("travel_mode"), "own_transport"));
        userDto.put("preferred_theme", str(u.get("preferred_theme"), "light"));

        return ResponseEntity.ok(Map.of("success", true, "user", userDto));
    }

    @GetMapping("/check-username")
    public ResponseEntity<Map<String, Object>> checkUsername(@RequestParam(required = false) String username) {
        if (username == null || username.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Username parameter is required"));
        }
        String trimmed = username.trim();
        if (trimmed.length() < 3 || trimmed.length() > 30 || !trimmed.matches("^[a-zA-Z0-9._-]+$")) {
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "available", false,
                    "reason", "Username must be 3-30 characters using letters, numbers, dots, underscores, or hyphens."
            ));
        }

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(username) = LOWER(?)",
                Integer.class,
                trimmed
        );
        boolean available = count == null || count == 0;
        return ResponseEntity.ok(Map.of(
                "success", true,
                "available", available,
                "reason", available ? "Username is available" : "Username is already taken"
        ));
    }

    @PostMapping("/register/send-otp")
    public ResponseEntity<Map<String, Object>> sendOtp(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        String email = str(body.get("email"), "").trim();
        if (email.isBlank() || !email.contains("@")) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Valid email address is required."));
        }

        Integer existing = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(?)",
                Integer.class,
                email
        );
        if (existing != null && existing > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("success", false, "error", "An account with this email already exists."));
        }

        String ip = AuthUtils.extractIp(request);
        String ua = request.getHeader("User-Agent");
        String otp = otpService.requestNewOtp(email, ip, ua != null ? ua : "unknown");
        emailService.sendOtpEmail(email, otp);

        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Verification code sent to " + email
        ));
    }

    @PostMapping("/register/verify-otp")
    public ResponseEntity<Map<String, Object>> verifyOtp(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        String email = str(body.get("email"), "").trim();
        String otp = str(body.get("otp"), "").trim();
        if (email.isBlank() || otp.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Email and OTP are required."));
        }

        String ip = AuthUtils.extractIp(request);
        String ua = request.getHeader("User-Agent");
        OtpService.OtpVerifyResult res = otpService.verifyOtp(email, otp, ip, ua != null ? ua : "unknown");
        if (!res.valid()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", res.message()));
        }
        return ResponseEntity.ok(Map.of("success", true, "verified", true, "message", res.message()));
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        String username = str(body.get("username"), "").trim();
        String email = str(body.get("email"), "").trim().toLowerCase();
        String password = str(body.get("password"), "");
        String fullName = str(body.get("full_name"), str(body.get("name"), "")).trim();
        String rollNumber = str(body.get("roll_number"), str(body.get("register_number"), "")).trim();
        String deptInput = str(body.get("department"), "CSE").trim();
        boolean hosteller = Boolean.TRUE.equals(body.get("hosteller"))
                || "hostel".equalsIgnoreCase(str(body.get("stay_type"), ""));
        String gender = str(body.get("gender"), "Male");
        String travelMode = str(body.get("travel_mode"), "own_transport");
        String preferredLang = str(body.get("preferred_language"), "en");

        if (username.isBlank() || email.isBlank() || password.isBlank() || fullName.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "Username, email, full name, and password are required."
            ));
        }

        String pwErr = validatePasswordFormat(password);
        if (pwErr != null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", pwErr));
        }

        Integer dupCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE LOWER(username) = LOWER(?) OR LOWER(email) = LOWER(?)",
                Integer.class,
                username, email
        );
        if (dupCount != null && dupCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("success", false, "error", "Username or email is already registered."));
        }

        Integer deptId = resolveDepartmentId(deptInput);
        String passwordHash = passwordEncoder.encode(password);
        String stayType = hosteller ? "hostel" : "day_scholar";
        boolean emailVerified = otpService.isEmailVerified(email);

        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO users (
                    username, email, password_hash, full_name, name, roll_number, register_number,
                    department_id, stay_type, role, status, gender, travel_mode, preferred_language,
                    email_verified, preferred_theme
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'student', 'active', ?, ?, ?, ?, 'light')
                RETURNING id, username, email, full_name, role, status, stay_type, gender, travel_mode, preferred_theme
                """,
                username, email, passwordHash, fullName, fullName,
                rollNumber.isBlank() ? null : rollNumber,
                rollNumber.isBlank() ? null : rollNumber,
                deptId, stayType, gender, travelMode, preferredLang, emailVerified
        );

        Map<String, Object> user = inserted.get(0);
        String token = buildUserToken(user, deptInput);
        logAuthAudit(user.get("id"), "REGISTER", AuthUtils.extractIp(request), "New student registered");

        Map<String, Object> responseUser = new LinkedHashMap<>(user);
        responseUser.put("department", deptInput);
        responseUser.put("hosteller", hosteller);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "success", true,
                "token", token,
                "user", responseUser
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        String identifier = str(body.get("identifier"),
                str(body.get("username"), str(body.get("email"), ""))).trim();
        String password = str(body.get("password"), "");

        if (identifier.isBlank() || password.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "Username/email and password are required."
            ));
        }

        List<Map<String, Object>> rows = jdbc.queryForList(
                """
                SELECT u.*, d.name AS department_name, d.full_name AS department_full
                FROM users u
                LEFT JOIN departments d ON u.department_id = d.id
                WHERE LOWER(u.username) = LOWER(?) OR LOWER(u.email) = LOWER(?)
                LIMIT 1
                """,
                identifier, identifier
        );

        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "error", "Invalid username or password."));
        }

        Map<String, Object> user = rows.get(0);
        String hash = str(user.get("password_hash"), "");
        if (hash.isBlank() || !passwordEncoder.matches(password, hash)) {
            logAuthAudit(user.get("id"), "LOGIN_FAILED", AuthUtils.extractIp(request), "Wrong password");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "error", "Invalid username or password."));
        }

        String status = str(user.get("status"), "active");
        if (!"active".equalsIgnoreCase(status)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "error", "Account is currently " + status + ". Contact admin."));
        }

        String deptName = user.get("department_full") != null
                ? String.valueOf(user.get("department_full"))
                : str(user.get("department_name"), "Computer Science & Engineering");

        String token = buildUserToken(user, deptName);
        logAuthAudit(user.get("id"), "LOGIN_SUCCESS", AuthUtils.extractIp(request), "Student logged in");

        Map<String, Object> userDto = new LinkedHashMap<>();
        userDto.put("id", user.get("id"));
        userDto.put("username", user.get("username"));
        userDto.put("email", user.get("email"));
        String fn = user.get("full_name") != null ? String.valueOf(user.get("full_name")) : str(user.get("name"), "");
        userDto.put("full_name", fn);
        userDto.put("name", fn);
        userDto.put("register_number", user.get("register_number") != null ? user.get("register_number") : user.get("roll_number"));
        userDto.put("department", deptName);
        userDto.put("hosteller", "hostel".equalsIgnoreCase(str(user.get("stay_type"), "")));
        userDto.put("role", str(user.get("role"), "student"));
        userDto.put("status", status);
        userDto.put("gender", str(user.get("gender"), "Male"));
        userDto.put("travel_mode", str(user.get("travel_mode"), "own_transport"));
        userDto.put("preferred_theme", str(user.get("preferred_theme"), "light"));

        return ResponseEntity.ok(Map.of(
                "success", true,
                "token", token,
                "user", userDto
        ));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, Object>> changePassword(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        AuthenticatedUser auth = AuthUtils.getCurrentUserOrNull(request);
        String currentPassword = str(body.get("currentPassword"), str(body.get("oldPassword"), ""));
        String newPassword = str(body.get("newPassword"), "");
        String identifier = str(body.get("email"), str(body.get("username"), ""));

        String pwErr = validatePasswordFormat(newPassword);
        if (pwErr != null) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", pwErr));
        }

        Map<String, Object> user;
        if (auth != null) {
            List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM users WHERE id = ?", AuthUtils.parseUserIdInt(auth));
            if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
            user = rows.get(0);
        } else if (!identifier.isBlank()) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT * FROM users WHERE LOWER(email) = LOWER(?) OR LOWER(username) = LOWER(?)",
                    identifier, identifier
            );
            if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
            user = rows.get(0);
        } else {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "error", "Authentication or user identifier required"));
        }

        if (!currentPassword.isBlank()) {
            String hash = str(user.get("password_hash"), "");
            if (!passwordEncoder.matches(currentPassword, hash)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("success", false, "error", "Current password is incorrect"));
            }
        }

        jdbc.update("UPDATE users SET password_hash = ? WHERE id = ?",
                passwordEncoder.encode(newPassword), user.get("id"));
        logAuthAudit(user.get("id"), "PASSWORD_CHANGED", AuthUtils.extractIp(request), "Password updated");

        return ResponseEntity.ok(Map.of("success", true, "message", "Password updated successfully."));
    }

    @PostMapping("/change-language")
    public ResponseEntity<Map<String, Object>> changeLanguage(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        AuthenticatedUser auth = AuthUtils.requireUser(request);
        String language = str(body.get("language"), str(body.get("preferred_language"), "en"));
        jdbc.update("UPDATE users SET preferred_language = ? WHERE id = ?", language, AuthUtils.parseUserIdInt(auth));
        return ResponseEntity.ok(Map.of("success", true, "language", language));
    }

    @PostMapping("/change-theme")
    public ResponseEntity<Map<String, Object>> changeTheme(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        AuthenticatedUser auth = AuthUtils.requireUser(request);
        String theme = str(body.get("theme"), str(body.get("preferred_theme"), "light"));
        jdbc.update("UPDATE users SET preferred_theme = ? WHERE id = ?", theme, AuthUtils.parseUserIdInt(auth));
        return ResponseEntity.ok(Map.of("success", true, "preferred_theme", theme));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout() {
        return ResponseEntity.ok(Map.of("success", true, "message", "Logged out successfully"));
    }

    @PutMapping("/profile")
    public ResponseEntity<Map<String, Object>> updateProfile(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        AuthenticatedUser auth = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(auth);

        String fullName = str(body.get("full_name"), str(body.get("name"), null));
        String gender = str(body.get("gender"), null);
        String travelMode = str(body.get("travel_mode"), null);
        String stayType = body.containsKey("hosteller")
                ? (Boolean.TRUE.equals(body.get("hosteller")) ? "hostel" : "day_scholar")
                : str(body.get("stay_type"), null);
        String hostelBlock = str(body.get("hostel_block"), null);

        jdbc.update(
                """
                UPDATE users SET
                    full_name = COALESCE(?, full_name),
                    name = COALESCE(?, name),
                    gender = COALESCE(?, gender),
                    travel_mode = COALESCE(?, travel_mode),
                    stay_type = COALESCE(?, stay_type),
                    hostel_block = COALESCE(?, hostel_block)
                WHERE id = ?
                """,
                fullName, fullName, gender, travelMode, stayType, hostelBlock, userId
        );

        return me(request);
    }

    private String buildUserToken(Map<String, Object> user, String department) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("id", user.get("id"));
        claims.put("userId", user.get("id"));
        claims.put("username", user.get("username"));
        claims.put("email", user.get("email"));
        claims.put("role", str(user.get("role"), "student"));
        claims.put("status", str(user.get("status"), "active"));
        claims.put("department", department);
        claims.put("full_name", user.get("full_name"));
        return jwtService.generateToken(claims, String.valueOf(user.get("id")));
    }

    private Integer resolveDepartmentId(String deptInput) {
        if (deptInput == null || deptInput.isBlank()) return 1;
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id FROM departments WHERE LOWER(name) = LOWER(?) OR LOWER(full_name) = LOWER(?) LIMIT 1",
                deptInput, deptInput
        );
        if (!rows.isEmpty() && rows.get(0).get("id") instanceof Number n) {
            return n.intValue();
        }
        return 1;
    }

    private void logAuthAudit(Object userId, String action, String ip, String details) {
        try {
            jdbc.update(
                    "INSERT INTO auth_audit_logs (student_id, event_type, ip_address, details) VALUES (?, ?, ?, ?)",
                    userId, action, ip, details
            );
        } catch (Exception ignored) {
        }
    }

    private String validatePasswordFormat(String password) {
        if (password == null || password.isEmpty()) return "Password is required";
        if (password.length() < 8) return "Password must be at least 8 characters long";
        if (!password.matches(".*[A-Z].*") || !password.matches(".*[a-z].*")
                || !password.matches(".*[0-9].*") || !password.matches(".*[^a-zA-Z0-9].*")) {
            return "Password must contain uppercase, lowercase, numbers, and special characters";
        }
        return null;
    }

    private static String str(Object obj, String def) {
        return obj == null ? def : String.valueOf(obj);
    }
}
