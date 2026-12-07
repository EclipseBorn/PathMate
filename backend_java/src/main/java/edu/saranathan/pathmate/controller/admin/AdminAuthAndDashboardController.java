package edu.saranathan.pathmate.controller.admin;

import edu.saranathan.pathmate.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminAuthAndDashboardController {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AdminAuthAndDashboardController(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/auth/login")
    public ResponseEntity<Map<String, Object>> adminLogin(@RequestBody Map<String, Object> body) {
        String username = str(body.get("username"), "").trim();
        String password = str(body.get("password"), "");

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM admin_users WHERE username = ? AND is_active = true LIMIT 1",
                username
        );
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid admin credentials"));
        }

        Map<String, Object> admin = rows.get(0);
        String hash = str(admin.get("password_hash"), "");
        if (!passwordEncoder.matches(password, hash)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid admin credentials"));
        }

        jdbc.update("UPDATE admin_users SET last_login = CURRENT_TIMESTAMP WHERE id = ?", admin.get("id"));
        logAdminActivity(admin.get("id"), "admin_login", "Admin " + username + " logged into control center");

        String role = str(admin.get("role"), "admin");
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("id", admin.get("id"));
        claims.put("userId", admin.get("id"));
        claims.put("username", admin.get("username"));
        claims.put("email", admin.get("email"));
        claims.put("role", role);
        claims.put("status", "active");
        claims.put("full_name", admin.get("full_name"));

        String token = jwtService.generateToken(claims, String.valueOf(admin.get("id")));
        Map<String, Object> safeAdmin = new LinkedHashMap<>(admin);
        safeAdmin.remove("password_hash");

        return ResponseEntity.ok(Map.of("success", true, "token", token, "admin", safeAdmin));
    }

    @GetMapping("/stats/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboardStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalStudents", count("SELECT COUNT(*) FROM users WHERE role = 'student' OR role IS NULL"));
        stats.put("totalEvents", count("SELECT COUNT(*) FROM events"));
        stats.put("totalClubs", count("SELECT COUNT(*) FROM clubs"));
        stats.put("totalNotices", count("SELECT COUNT(*) FROM notices"));
        stats.put("totalFaqs", count("SELECT COUNT(*) FROM faqs"));
        stats.put("pendingReviews", count("SELECT COUNT(*) FROM reviews WHERE status = 'pending'"));
        stats.put("pendingContacts", count("SELECT COUNT(*) FROM contact_requests WHERE status = 'pending'"));
        stats.put("totalFaculty", count("SELECT COUNT(*) FROM faculty"));
        stats.put("totalLocations", count("SELECT COUNT(*) FROM locations"));
        return ResponseEntity.ok(Map.of("success", true, "stats", stats));
    }

    @GetMapping("/activity")
    public ResponseEntity<List<Map<String, Object>>> getActivity() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM activity_logs ORDER BY created_at DESC LIMIT 50"));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<Map<String, Object>>> getAuditLogs() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM auth_audit_logs ORDER BY created_at DESC LIMIT 100"));
    }

    @GetMapping("/campus-stats")
    public ResponseEntity<List<Map<String, Object>>> getCampusStats() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM campus_stats ORDER BY id ASC"));
    }

    @PostMapping("/campus-stats")
    public ResponseEntity<Map<String, Object>> upsertCampusStat(@RequestBody Map<String, Object> body) {
        int studentsGuided = body.get("students_guided") instanceof Number n ? n.intValue() : 1200;
        int campusLocations = body.get("campus_locations") instanceof Number n ? n.intValue() : 27;
        int activeServices = body.get("active_services") instanceof Number n ? n.intValue() : 12;
        List<Map<String, Object>> res = jdbc.queryForList(
                """
                UPDATE campus_stats SET
                    students_guided = COALESCE(?, students_guided),
                    campus_locations = COALESCE(?, campus_locations),
                    active_services = COALESCE(?, active_services),
                    updated_at = NOW()
                WHERE id = (SELECT id FROM campus_stats ORDER BY id ASC LIMIT 1)
                RETURNING *
                """,
                studentsGuided, campusLocations, activeServices
        );
        if (res.isEmpty()) {
            res = jdbc.queryForList(
                    "INSERT INTO campus_stats (students_guided, campus_locations, active_services, updated_at) VALUES (?, ?, ?, NOW()) RETURNING *",
                    studentsGuided, campusLocations, activeServices
            );
        }
        return ResponseEntity.ok(res.get(0));
    }

    @GetMapping("/settings")
    public ResponseEntity<List<Map<String, Object>>> getSettings() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM system_settings ORDER BY key ASC"));
    }

    @PostMapping("/settings")
    public ResponseEntity<Map<String, Object>> saveSetting(@RequestBody Map<String, Object> body) {
        String key = str(body.get("key"), "");
        String val = str(body.get("value"), "");
        if (key.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Setting key is required"));
        }
        jdbc.update(
                """
                INSERT INTO system_settings (key, value, updated_at)
                VALUES (?, ?, NOW())
                ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = NOW()
                """,
                key, val
        );
        return ResponseEntity.ok(Map.of("success", true, "key", key, "value", val));
    }

    @GetMapping("/notifications")
    public ResponseEntity<List<Map<String, Object>>> getAdminNotifications() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM push_notifications ORDER BY created_at DESC LIMIT 50"));
    }

    @PostMapping("/notifications")
    public ResponseEntity<Map<String, Object>> sendNotification(@RequestBody Map<String, Object> body) {
        String title = str(body.get("title"), "Campus Alert");
        String message = str(body.get("message"), "");
        String targetAudience = str(body.get("target_audience"), str(body.get("target_role"), "all"));
        String priority = str(body.get("priority"), "normal");
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO push_notifications (title, message, target_audience, priority, is_sent) VALUES (?, ?, ?, ?, true) RETURNING *",
                title, message, targetAudience, priority
        );
        jdbc.update(
                "INSERT INTO student_notifications (title, message, is_read) VALUES (?, ?, false)",
                title, message
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "notification", inserted.get(0)));
    }

    @GetMapping("/roles/users")
    public ResponseEntity<List<Map<String, Object>>> getAdminUsers() {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT id, username, email, full_name, role, is_active, last_login, created_at FROM admin_users ORDER BY id ASC"
        ));
    }

    @PostMapping("/roles/users")
    public ResponseEntity<Map<String, Object>> createAdminUser(@RequestBody Map<String, Object> body) {
        String username = str(body.get("username"), "").trim();
        String password = str(body.get("password"), "Admin@2026");
        String email = str(body.get("email"), "");
        String fullName = str(body.get("full_name"), username);
        String role = str(body.get("role"), "moderator");

        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO admin_users (username, email, full_name, password_hash, role, is_active)
                VALUES (?, ?, ?, ?, ?, true)
                RETURNING id, username, email, full_name, role, is_active, created_at
                """,
                username, email, fullName, passwordEncoder.encode(password), role
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/roles/users/{id}")
    public ResponseEntity<Map<String, Object>> updateAdminUser(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        String role = str(body.get("role"), null);
        Boolean isActive = body.get("is_active") instanceof Boolean b ? b : null;
        String fullName = str(body.get("full_name"), null);
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE admin_users SET
                    role = COALESCE(?, role),
                    is_active = COALESCE(?, is_active),
                    full_name = COALESCE(?, full_name)
                WHERE id = ?
                RETURNING id, username, email, full_name, role, is_active
                """,
                role, isActive, fullName, id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Admin user not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/roles/users/{id}")
    public ResponseEntity<Map<String, Object>> deleteAdminUser(@PathVariable int id) {
        jdbc.update("DELETE FROM admin_users WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    private int count(String sql) {
        try {
            Integer c = jdbc.queryForObject(sql, Integer.class);
            return c != null ? c : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private void logAdminActivity(Object adminId, String actionType, String description) {
        try {
            jdbc.update("INSERT INTO activity_logs (action_type, description, admin_id) VALUES (?, ?, ?)",
                    actionType, description, adminId);
        } catch (Exception ignored) {
        }
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
