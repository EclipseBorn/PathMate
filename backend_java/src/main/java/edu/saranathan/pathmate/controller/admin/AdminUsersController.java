package edu.saranathan.pathmate.controller.admin;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminUsersController {

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    public AdminUsersController(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    // ── STUDENTS ──────────────────────────────────────────────
    @GetMapping("/students")
    public ResponseEntity<List<Map<String, Object>>> getStudents(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String department
    ) {
        StringBuilder sql = new StringBuilder("""
                SELECT u.id, u.username, u.full_name, u.name, u.email, u.roll_number, u.register_number,
                       u.stay_type, u.hostel_block, u.role, u.status, u.gender, u.travel_mode, u.created_at,
                       d.name AS department_name
                FROM users u
                LEFT JOIN departments d ON u.department_id = d.id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(u.full_name) LIKE ? OR LOWER(u.email) LIKE ? OR LOWER(u.username) LIKE ?)");
            String q = "%" + search.trim().toLowerCase() + "%";
            params.add(q);
            params.add(q);
            params.add(q);
        }
        if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status)) {
            sql.append(" AND u.status = ?");
            params.add(status);
        }
        if (department != null && !department.isBlank() && !"all".equalsIgnoreCase(department)) {
            sql.append(" AND LOWER(d.name) = LOWER(?)");
            params.add(department);
        }
        sql.append(" ORDER BY u.created_at DESC");
        return ResponseEntity.ok(jdbc.queryForList(sql.toString(), params.toArray()));
    }

    @PostMapping("/students")
    public ResponseEntity<Map<String, Object>> createStudent(@RequestBody Map<String, Object> body) {
        String username = str(body.get("username"), "").trim();
        String email = str(body.get("email"), "").trim();
        String fullName = str(body.get("full_name"), str(body.get("name"), "")).trim();
        String password = str(body.get("password"), "Student@2026");
        String roll = str(body.get("register_number"), str(body.get("roll_number"), ""));
        String role = str(body.get("role"), "student");
        String status = str(body.get("status"), "active");

        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO users (username, email, full_name, name, password_hash, roll_number, register_number, role, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id, username, email, full_name, role, status, created_at
                """,
                username, email, fullName, fullName, passwordEncoder.encode(password), roll, roll, role, status
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/students/{id}")
    public ResponseEntity<Map<String, Object>> updateStudent(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        String fullName = str(body.get("full_name"), null);
        String email = str(body.get("email"), null);
        String role = str(body.get("role"), null);
        String status = str(body.get("status"), null);
        String stayType = str(body.get("stay_type"), null);

        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE users SET
                    full_name = COALESCE(?, full_name),
                    name = COALESCE(?, name),
                    email = COALESCE(?, email),
                    role = COALESCE(?, role),
                    status = COALESCE(?, status),
                    stay_type = COALESCE(?, stay_type)
                WHERE id = ?
                RETURNING id, username, email, full_name, role, status, stay_type
                """,
                fullName, fullName, email, role, status, stayType, id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Student not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @PostMapping("/students/{id}/reset-password")
    public ResponseEntity<Map<String, Object>> resetStudentPassword(
            @PathVariable int id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        String newPw = body != null ? str(body.get("password"), "PathMate@2026") : "PathMate@2026";
        jdbc.update("UPDATE users SET password_hash = ? WHERE id = ?", passwordEncoder.encode(newPw), id);
        return ResponseEntity.ok(Map.of("success", true, "message", "Password reset successfully"));
    }

    @DeleteMapping("/students/{id}")
    public ResponseEntity<Map<String, Object>> deleteStudent(@PathVariable int id) {
        jdbc.update("DELETE FROM users WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── SENIORS ───────────────────────────────────────────────
    @GetMapping("/seniors")
    public ResponseEntity<List<Map<String, Object>>> getSeniors() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM seniors ORDER BY id DESC"));
    }

    @PostMapping("/seniors")
    public ResponseEntity<Map<String, Object>> createSenior(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO seniors (name, department, year, skills, email, linkedin_url, phone)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                str(body.get("name"), ""),
                str(body.get("department"), "CSE"),
                body.get("year") instanceof Number n ? n.intValue() : 3,
                str(body.get("skills"), ""),
                str(body.get("email"), str(body.get("contact_email"), "")),
                str(body.get("linkedin_url"), ""),
                str(body.get("phone"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/seniors/{id}")
    public ResponseEntity<Map<String, Object>> updateSenior(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE seniors SET
                    name = COALESCE(?, name),
                    department = COALESCE(?, department),
                    year = COALESCE(?, year),
                    skills = COALESCE(?, skills),
                    email = COALESCE(?, email),
                    linkedin_url = COALESCE(?, linkedin_url),
                    phone = COALESCE(?, phone)
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("name"), null),
                str(body.get("department"), null),
                body.get("year") instanceof Number n ? n.intValue() : null,
                str(body.get("skills"), null),
                str(body.get("email"), str(body.get("contact_email"), null)),
                str(body.get("linkedin_url"), null),
                str(body.get("phone"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Senior not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/seniors/{id}")
    public ResponseEntity<Map<String, Object>> deleteSenior(@PathVariable int id) {
        jdbc.update("DELETE FROM seniors WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── ROOMMATES ─────────────────────────────────────────────
    @GetMapping("/roommates")
    public ResponseEntity<List<Map<String, Object>>> getRoommates() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM roommates ORDER BY id DESC"));
    }

    @PostMapping("/roommates")
    public ResponseEntity<Map<String, Object>> createRoommate(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO roommates (name, department, hostel_block, sleep_schedule, study_habits, contact_email, hobbies)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                str(body.get("name"), ""),
                str(body.get("department"), "CSE"),
                str(body.get("hostel_block"), "Block A"),
                str(body.get("sleep_schedule"), "Flexible"),
                str(body.get("study_habits"), str(body.get("habits"), "")),
                str(body.get("contact_email"), str(body.get("contact_info"), "")),
                str(body.get("hobbies"), str(body.get("bio"), ""))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/roommates/{id}")
    public ResponseEntity<Map<String, Object>> updateRoommate(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE roommates SET
                    name = COALESCE(?, name),
                    department = COALESCE(?, department),
                    hostel_block = COALESCE(?, hostel_block),
                    sleep_schedule = COALESCE(?, sleep_schedule),
                    study_habits = COALESCE(?, study_habits),
                    contact_email = COALESCE(?, contact_email),
                    hobbies = COALESCE(?, hobbies)
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("name"), null),
                str(body.get("department"), null),
                str(body.get("hostel_block"), null),
                str(body.get("sleep_schedule"), null),
                str(body.get("study_habits"), str(body.get("habits"), null)),
                str(body.get("contact_email"), str(body.get("contact_info"), null)),
                str(body.get("hobbies"), str(body.get("bio"), null)),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Roommate profile not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/roommates/{id}")
    public ResponseEntity<Map<String, Object>> deleteRoommate(@PathVariable int id) {
        jdbc.update("DELETE FROM roommates WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
