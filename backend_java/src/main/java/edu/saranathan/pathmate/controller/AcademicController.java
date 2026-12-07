package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.security.AuthUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class AcademicController {

    private final JdbcTemplate jdbc;

    public AcademicController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/study/streak")
    public ResponseEntity<Map<String, Object>> getStudyStreak(HttpServletRequest request) {
        int userId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        Integer completedTasks = jdbc.queryForObject(
                "SELECT COUNT(*) FROM student_tasks WHERE student_id = ? AND status = 'completed'",
                Integer.class, userId
        );
        Integer checklistDone = jdbc.queryForObject(
                "SELECT COUNT(*) FROM fresher_checklist WHERE user_id = ? AND is_done = true",
                Integer.class, userId
        );
        int streakDays = Math.max(1, ((completedTasks != null ? completedTasks : 0) + (checklistDone != null ? checklistDone : 0)));
        return ResponseEntity.ok(Map.of(
                "success", true,
                "streak", streakDays,
                "completedTasks", completedTasks != null ? completedTasks : 0,
                "checklistCompleted", checklistDone != null ? checklistDone : 0
        ));
    }

    @GetMapping("/study-materials")
    public ResponseEntity<List<Map<String, Object>>> getStudyMaterials(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String semester
    ) {
        StringBuilder sql = new StringBuilder(
                "SELECT sm.*, d.name AS department_name FROM study_materials sm LEFT JOIN departments d ON sm.department_id = d.id WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (department != null && !department.isBlank() && !"All".equalsIgnoreCase(department)) {
            sql.append(" AND (LOWER(d.name) = LOWER(?) OR sm.department_id::text = ?)");
            params.add(department);
            params.add(department);
        }
        if (semester != null && !semester.isBlank() && !"All".equalsIgnoreCase(semester)) {
            sql.append(" AND sm.semester::text = ?");
            params.add(semester);
        }
        sql.append(" ORDER BY sm.created_at DESC");
        return ResponseEntity.ok(jdbc.queryForList(sql.toString(), params.toArray()));
    }

    @GetMapping("/placements")
    public ResponseEntity<List<Map<String, Object>>> getPlacements() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM placements ORDER BY drive_date DESC NULLS LAST, id DESC"));
    }

    @GetMapping("/academic-calendar")
    public ResponseEntity<List<Map<String, Object>>> getAcademicCalendar() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM academic_calendar ORDER BY start_date ASC, id ASC"));
    }

    @GetMapping("/hostel-info")
    public ResponseEntity<Map<String, Object>> getHostelInfo() {
        List<Map<String, Object>> info = jdbc.queryForList("SELECT * FROM hostel_info ORDER BY id ASC");
        List<Map<String, Object>> rooms = jdbc.queryForList("SELECT * FROM hostel_room_allocations ORDER BY id ASC");
        return ResponseEntity.ok(Map.of("info", info, "rooms", rooms));
    }

    @GetMapping("/anna-university")
    public ResponseEntity<List<Map<String, Object>>> getAnnaUniversityRules() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM anna_university_rules ORDER BY id ASC"));
    }

    @GetMapping("/departments")
    public ResponseEntity<List<Map<String, Object>>> getDepartments() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM departments ORDER BY id ASC"));
    }

    @GetMapping("/faculty")
    public ResponseEntity<List<Map<String, Object>>> getAllFaculty(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String search
    ) {
        StringBuilder sql = new StringBuilder(
                "SELECT f.*, d.name AS department_name FROM faculty f LEFT JOIN departments d ON f.department_id = d.id WHERE 1=1"
        );
        List<Object> params = new ArrayList<>();
        if (department != null && !department.isBlank() && !"All".equalsIgnoreCase(department)) {
            sql.append(" AND LOWER(d.name) = LOWER(?)");
            params.add(department);
        }
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(f.name) LIKE ? OR LOWER(f.designation) LIKE ?)");
            String q = "%" + search.trim().toLowerCase() + "%";
            params.add(q);
            params.add(q);
        }
        sql.append(" ORDER BY f.id ASC");
        return ResponseEntity.ok(jdbc.queryForList(sql.toString(), params.toArray()));
    }

    @GetMapping("/faculty/{departmentId}")
    public ResponseEntity<List<Map<String, Object>>> getFacultyByDepartment(@PathVariable int departmentId) {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT * FROM faculty WHERE department_id = ? ORDER BY id ASC",
                departmentId
        ));
    }

    @GetMapping("/timetable/{departmentId}/{section}")
    public ResponseEntity<List<Map<String, Object>>> getTimetable(
            @PathVariable int departmentId,
            @PathVariable String section
    ) {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT * FROM timetable WHERE department_id = ? AND LOWER(section) = LOWER(?) ORDER BY day_of_week, start_time",
                departmentId, section
        ));
    }

    @GetMapping("/emergency-contacts")
    public ResponseEntity<List<Map<String, Object>>> getEmergencyContacts() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM emergency_contacts ORDER BY id ASC"));
    }
}
