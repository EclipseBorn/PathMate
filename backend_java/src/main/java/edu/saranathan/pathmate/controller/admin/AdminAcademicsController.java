package edu.saranathan.pathmate.controller.admin;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminAcademicsController {

    private final JdbcTemplate jdbc;

    public AdminAcademicsController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ── FACULTY ───────────────────────────────────────────────
    @GetMapping("/faculty")
    public ResponseEntity<List<Map<String, Object>>> getFaculty() {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT f.*, d.name AS department_name FROM faculty f LEFT JOIN departments d ON f.department_id = d.id ORDER BY f.id DESC"
        ));
    }

    @PostMapping("/faculty")
    public ResponseEntity<Map<String, Object>> createFaculty(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO faculty (name, designation, department_id, contact_email, cabin, qualification, office_hours)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                str(body.get("name"), ""),
                str(body.get("designation"), "Assistant Professor"),
                body.get("department_id") instanceof Number n ? n.intValue() : 1,
                str(body.get("contact_email"), str(body.get("email"), "")),
                str(body.get("cabin"), str(body.get("cabin_location"), "")),
                str(body.get("qualification"), ""),
                str(body.get("office_hours"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/faculty/{id}")
    public ResponseEntity<Map<String, Object>> updateFaculty(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE faculty SET
                    name = COALESCE(?, name),
                    designation = COALESCE(?, designation),
                    department_id = COALESCE(?, department_id),
                    contact_email = COALESCE(?, contact_email),
                    cabin = COALESCE(?, cabin),
                    qualification = COALESCE(?, qualification),
                    office_hours = COALESCE(?, office_hours)
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("name"), null),
                str(body.get("designation"), null),
                body.get("department_id") instanceof Number n ? n.intValue() : null,
                str(body.get("contact_email"), str(body.get("email"), null)),
                str(body.get("cabin"), str(body.get("cabin_location"), null)),
                str(body.get("qualification"), null),
                str(body.get("office_hours"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Faculty not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/faculty/{id}")
    public ResponseEntity<Map<String, Object>> deleteFaculty(@PathVariable int id) {
        jdbc.update("DELETE FROM faculty WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── DEPARTMENTS ───────────────────────────────────────────
    @GetMapping("/departments")
    public ResponseEntity<List<Map<String, Object>>> getDepartments() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM departments ORDER BY id ASC"));
    }

    @PostMapping("/departments")
    public ResponseEntity<Map<String, Object>> createDepartment(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO departments (name, full_name, intake, vision, mission) VALUES (?, ?, ?, ?, ?) RETURNING *",
                str(body.get("name"), ""),
                str(body.get("full_name"), ""),
                body.get("intake") instanceof Number n ? n.intValue() : 60,
                str(body.get("vision"), ""),
                str(body.get("mission"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/departments/{id}")
    public ResponseEntity<Map<String, Object>> updateDepartment(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE departments SET name = COALESCE(?, name), full_name = COALESCE(?, full_name), intake = COALESCE(?, intake), vision = COALESCE(?, vision), mission = COALESCE(?, mission) WHERE id = ? RETURNING *",
                str(body.get("name"), null),
                str(body.get("full_name"), null),
                body.get("intake") instanceof Number n ? n.intValue() : null,
                str(body.get("vision"), null),
                str(body.get("mission"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Department not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/departments/{id}")
    public ResponseEntity<Map<String, Object>> deleteDepartment(@PathVariable int id) {
        jdbc.update("DELETE FROM departments WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── PLACEMENTS ────────────────────────────────────────────
    @GetMapping("/placements")
    public ResponseEntity<List<Map<String, Object>>> getPlacements() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM placements ORDER BY drive_date DESC NULLS LAST, id DESC"));
    }

    @PostMapping("/placements")
    public ResponseEntity<Map<String, Object>> createPlacement(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO placements (company, package_details, eligibility, registration_link, venue, rounds, is_active) VALUES (?, ?, ?, ?, ?, ?, true) RETURNING *",
                str(body.get("company"), str(body.get("company_name"), "")),
                str(body.get("package_details"), str(body.get("package_lpa"), "")),
                str(body.get("eligibility"), ""),
                str(body.get("registration_link"), ""),
                str(body.get("venue"), ""),
                str(body.get("rounds"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/placements/{id}")
    public ResponseEntity<Map<String, Object>> updatePlacement(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE placements SET company = COALESCE(?, company), package_details = COALESCE(?, package_details), eligibility = COALESCE(?, eligibility), registration_link = COALESCE(?, registration_link), venue = COALESCE(?, venue), rounds = COALESCE(?, rounds), updated_at = NOW() WHERE id = ? RETURNING *",
                str(body.get("company"), str(body.get("company_name"), null)),
                str(body.get("package_details"), str(body.get("package_lpa"), null)),
                str(body.get("eligibility"), null),
                str(body.get("registration_link"), null),
                str(body.get("venue"), null),
                str(body.get("rounds"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Placement record not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/placements/{id}")
    public ResponseEntity<Map<String, Object>> deletePlacement(@PathVariable int id) {
        jdbc.update("DELETE FROM placements WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── STUDY MATERIALS ───────────────────────────────────────
    @GetMapping("/study-materials")
    public ResponseEntity<List<Map<String, Object>>> getStudyMaterials() {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT sm.*, d.name AS department_name FROM study_materials sm LEFT JOIN departments d ON sm.department_id = d.id ORDER BY sm.created_at DESC"
        ));
    }

    @PostMapping("/study-materials")
    public ResponseEntity<Map<String, Object>> createStudyMaterial(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO study_materials (title, subject, department_id, semester, document_type, file_url) VALUES (?, ?, ?, ?, ?, ?) RETURNING *",
                str(body.get("title"), ""),
                str(body.get("subject"), ""),
                body.get("department_id") instanceof Number n ? n.intValue() : 1,
                body.get("semester") instanceof Number n ? n.intValue() : 1,
                str(body.get("document_type"), str(body.get("material_type"), "Notes")),
                str(body.get("file_url"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/study-materials/{id}")
    public ResponseEntity<Map<String, Object>> updateStudyMaterial(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE study_materials SET title = COALESCE(?, title), subject = COALESCE(?, subject), department_id = COALESCE(?, department_id), semester = COALESCE(?, semester), document_type = COALESCE(?, document_type), file_url = COALESCE(?, file_url), updated_at = NOW() WHERE id = ? RETURNING *",
                str(body.get("title"), null),
                str(body.get("subject"), null),
                body.get("department_id") instanceof Number n ? n.intValue() : null,
                body.get("semester") instanceof Number n ? n.intValue() : null,
                str(body.get("document_type"), str(body.get("material_type"), null)),
                str(body.get("file_url"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Study material not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/study-materials/{id}")
    public ResponseEntity<Map<String, Object>> deleteStudyMaterial(@PathVariable int id) {
        jdbc.update("DELETE FROM study_materials WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── HOSTEL ────────────────────────────────────────────────
    @GetMapping("/hostel")
    public ResponseEntity<Map<String, Object>> getHostelData() {
        return ResponseEntity.ok(Map.of(
                "info", jdbc.queryForList("SELECT * FROM hostel_info ORDER BY id ASC"),
                "rooms", jdbc.queryForList("SELECT * FROM hostel_room_allocations ORDER BY id ASC")
        ));
    }

    @PostMapping("/hostel/info")
    public ResponseEntity<Map<String, Object>> createHostelInfo(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO hostel_info (info_type, title, content) VALUES (?, ?, ?) RETURNING *",
                str(body.get("info_type"), str(body.get("category"), "General")),
                str(body.get("title"), ""),
                str(body.get("content"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/hostel/info/{id}")
    public ResponseEntity<Map<String, Object>> updateHostelInfo(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE hostel_info SET info_type = COALESCE(?, info_type), title = COALESCE(?, title), content = COALESCE(?, content), updated_at = NOW() WHERE id = ? RETURNING *",
                str(body.get("info_type"), str(body.get("category"), null)),
                str(body.get("title"), null),
                str(body.get("content"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Hostel info not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/hostel/info/{id}")
    public ResponseEntity<Map<String, Object>> deleteHostelInfo(@PathVariable int id) {
        jdbc.update("DELETE FROM hostel_info WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/hostel/rooms")
    public ResponseEntity<Map<String, Object>> createHostelRoom(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO hostel_room_allocations (student_id, room_number, block_name) VALUES (?, ?, ?) RETURNING *",
                body.get("student_id"),
                str(body.get("room_number"), ""),
                str(body.get("block_name"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @DeleteMapping("/hostel/rooms/{id}")
    public ResponseEntity<Map<String, Object>> deleteHostelRoom(@PathVariable int id) {
        jdbc.update("DELETE FROM hostel_room_allocations WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── ACADEMIC CALENDAR & ANNA UNIVERSITY ───────────────────
    @GetMapping("/academic-calendar")
    public ResponseEntity<List<Map<String, Object>>> getCalendar() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM academic_calendar ORDER BY start_date ASC, id ASC"));
    }

    @PostMapping("/academic-calendar")
    public ResponseEntity<Map<String, Object>> createCalendarEvent(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO academic_calendar (event_name, start_date, end_date, description) VALUES (?, ?, ?, ?) RETURNING *",
                str(body.get("event_name"), str(body.get("title"), "")),
                str(body.get("start_date"), str(body.get("event_date"), null)),
                str(body.get("end_date"), null),
                str(body.get("description"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/academic-calendar/{id}")
    public ResponseEntity<Map<String, Object>> updateCalendarEvent(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE academic_calendar SET event_name = COALESCE(?, event_name), start_date = COALESCE(?, start_date), end_date = COALESCE(?, end_date), description = COALESCE(?, description) WHERE id = ? RETURNING *",
                str(body.get("event_name"), str(body.get("title"), null)),
                str(body.get("start_date"), str(body.get("event_date"), null)),
                str(body.get("end_date"), null),
                str(body.get("description"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Calendar event not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/academic-calendar/{id}")
    public ResponseEntity<Map<String, Object>> deleteCalendarEvent(@PathVariable int id) {
        jdbc.update("DELETE FROM academic_calendar WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/anna-university")
    public ResponseEntity<List<Map<String, Object>>> getAnnaUniversityRules() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM anna_university_rules ORDER BY id DESC"));
    }

    @PostMapping("/anna-university")
    public ResponseEntity<Map<String, Object>> createAnnaRule(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO anna_university_rules (regulation_year, curriculum_details, question_pattern_description, credits_structure, academic_rules_text) VALUES (?, ?, ?, ?, ?) RETURNING *",
                str(body.get("regulation_year"), str(body.get("regulation"), "R2021")),
                str(body.get("curriculum_details"), str(body.get("title"), "")),
                str(body.get("question_pattern_description"), ""),
                str(body.get("credits_structure"), ""),
                str(body.get("academic_rules_text"), str(body.get("content"), ""))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/anna-university/{id}")
    public ResponseEntity<Map<String, Object>> updateAnnaRule(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE anna_university_rules SET regulation_year = COALESCE(?, regulation_year), curriculum_details = COALESCE(?, curriculum_details), question_pattern_description = COALESCE(?, question_pattern_description), credits_structure = COALESCE(?, credits_structure), academic_rules_text = COALESCE(?, academic_rules_text), updated_at = NOW() WHERE id = ? RETURNING *",
                str(body.get("regulation_year"), str(body.get("regulation"), null)),
                str(body.get("curriculum_details"), str(body.get("title"), null)),
                str(body.get("question_pattern_description"), null),
                str(body.get("credits_structure"), null),
                str(body.get("academic_rules_text"), str(body.get("content"), null)),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Rule not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/anna-university/{id}")
    public ResponseEntity<Map<String, Object>> deleteAnnaRule(@PathVariable int id) {
        jdbc.update("DELETE FROM anna_university_rules WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
