package edu.saranathan.pathmate.controller.admin;

import edu.saranathan.pathmate.service.FileStorageService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminCampusLifeController {

    private final JdbcTemplate jdbc;
    private final FileStorageService fileStorageService;

    public AdminCampusLifeController(JdbcTemplate jdbc, FileStorageService fileStorageService) {
        this.jdbc = jdbc;
        this.fileStorageService = fileStorageService;
    }

    // ── EVENTS ────────────────────────────────────────────────
    @GetMapping("/events")
    public ResponseEntity<List<Map<String, Object>>> getEvents() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM events ORDER BY event_date DESC, id DESC"));
    }

    @PostMapping("/events")
    public ResponseEntity<Map<String, Object>> createEvent(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO events (title, description, category, event_date, venue, organizer, poster, image_url, registration_url, status, featured)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                str(body.get("title"), ""),
                str(body.get("description"), ""),
                str(body.get("category"), "Technical"),
                str(body.get("event_date"), null),
                str(body.get("venue"), ""),
                str(body.get("organizer"), ""),
                str(body.get("poster"), str(body.get("image_url"), "")),
                str(body.get("image_url"), str(body.get("poster"), "")),
                str(body.get("registration_url"), ""),
                str(body.get("status"), "PUBLISHED"),
                Boolean.TRUE.equals(body.get("featured"))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/events/{id}")
    public ResponseEntity<Map<String, Object>> updateEvent(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE events SET
                    title = COALESCE(?, title),
                    description = COALESCE(?, description),
                    category = COALESCE(?, category),
                    event_date = COALESCE(?, event_date),
                    venue = COALESCE(?, venue),
                    organizer = COALESCE(?, organizer),
                    poster = COALESCE(?, poster),
                    image_url = COALESCE(?, image_url),
                    registration_url = COALESCE(?, registration_url),
                    status = COALESCE(?, status),
                    featured = COALESCE(?, featured)
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("title"), null), str(body.get("description"), null), str(body.get("category"), null),
                str(body.get("event_date"), null), str(body.get("venue"), null), str(body.get("organizer"), null),
                str(body.get("poster"), null), str(body.get("image_url"), null),
                str(body.get("registration_url"), null), str(body.get("status"), null),
                body.get("featured") instanceof Boolean b ? b : null, id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Event not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @PatchMapping("/events/{id}/status")
    public ResponseEntity<Map<String, Object>> updateEventStatus(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE events SET status = ? WHERE id = ? RETURNING *",
                str(body.get("status"), "PUBLISHED"), id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Event not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/events/{id}")
    public ResponseEntity<Map<String, Object>> deleteEvent(@PathVariable int id) {
        jdbc.update("DELETE FROM events WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── CLUBS ─────────────────────────────────────────────────
    @GetMapping("/clubs")
    public ResponseEntity<List<Map<String, Object>>> getClubs() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM clubs ORDER BY id DESC"));
    }

    @PostMapping("/clubs")
    public ResponseEntity<Map<String, Object>> createClub(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO clubs (name, description, category, meeting_schedule, logo_url, featured, status, eligibility)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                str(body.get("name"), ""),
                str(body.get("description"), ""),
                str(body.get("category"), "Technical"),
                str(body.get("meeting_schedule"), ""),
                str(body.get("logo_url"), ""),
                Boolean.TRUE.equals(body.get("featured")),
                str(body.get("status"), "PUBLISHED"),
                str(body.get("eligibility"), "Open to all students")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/clubs/{id}")
    public ResponseEntity<Map<String, Object>> updateClub(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE clubs SET
                    name = COALESCE(?, name),
                    description = COALESCE(?, description),
                    category = COALESCE(?, category),
                    meeting_schedule = COALESCE(?, meeting_schedule),
                    logo_url = COALESCE(?, logo_url),
                    featured = COALESCE(?, featured),
                    status = COALESCE(?, status),
                    eligibility = COALESCE(?, eligibility)
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("name"), null), str(body.get("description"), null), str(body.get("category"), null),
                str(body.get("meeting_schedule"), null), str(body.get("logo_url"), null),
                body.get("featured") instanceof Boolean b ? b : null,
                str(body.get("status"), null), str(body.get("eligibility"), null), id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Club not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @PatchMapping("/clubs/{id}/status")
    public ResponseEntity<Map<String, Object>> updateClubStatus(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE clubs SET status = ? WHERE id = ? RETURNING *",
                str(body.get("status"), "PUBLISHED"), id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Club not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/clubs/{id}")
    public ResponseEntity<Map<String, Object>> deleteClub(@PathVariable int id) {
        jdbc.update("DELETE FROM clubs WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── NOTICES ───────────────────────────────────────────────
    @GetMapping("/notices")
    public ResponseEntity<List<Map<String, Object>>> getNotices() {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM notices ORDER BY created_at DESC");
        for (Map<String, Object> n : rows) {
            n.put("attachments", jdbc.queryForList("SELECT * FROM notice_attachments WHERE notice_id = ?", n.get("id")));
        }
        return ResponseEntity.ok(rows);
    }

    @PostMapping("/notices")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> createNotice(@RequestBody Map<String, Object> body) {
        String priority = Boolean.TRUE.equals(body.get("urgent")) ? "urgent" : str(body.get("priority"), "normal");
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO notices (title, content, category, priority, is_pinned, status)
                VALUES (?, ?, ?, ?, ?, 'PUBLISHED')
                RETURNING *
                """,
                str(body.get("title"), ""),
                str(body.get("content"), str(body.get("body"), "")),
                str(body.get("category"), "General"),
                priority,
                Boolean.TRUE.equals(body.get("is_pinned"))
        );
        Map<String, Object> notice = inserted.get(0);
        if (body.get("attachments") instanceof List<?> atts) {
            for (Object item : atts) {
                if (item instanceof Map<?, ?> m) {
                    String dataB64 = str(m.get("data_base64"), "");
                    String origName = str(m.get("original_name"), str(m.get("name"), "attachment"));
                    String mime = str(m.get("mime_type"), "application/octet-stream");
                    String url = str(m.get("storage_url"), "");
                    if (!dataB64.isBlank()) {
                        Map<String, Object> saved = fileStorageService.saveBase64File("notice_" + notice.get("id"), origName, mime, dataB64);
                        url = String.valueOf(saved.get("storage_url"));
                    }
                    jdbc.update(
                            "INSERT INTO notice_attachments (notice_id, file_name, original_name, file_type, mime_type, storage_url) VALUES (?, ?, ?, ?, ?, ?)",
                            notice.get("id"), origName, origName, fileStorageService.detectFileType(mime, origName), mime, url
                    );
                }
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(notice);
    }

    @PutMapping("/notices/{id}")
    public ResponseEntity<Map<String, Object>> updateNotice(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE notices SET
                    title = COALESCE(?, title),
                    content = COALESCE(?, content),
                    category = COALESCE(?, category),
                    priority = COALESCE(?, priority),
                    is_pinned = COALESCE(?, is_pinned),
                    updated_at = NOW()
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("title"), null), str(body.get("content"), null), str(body.get("category"), null),
                str(body.get("priority"), null),
                body.get("is_pinned") instanceof Boolean b2 ? b2 : null, id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Notice not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/notices/{id}")
    public ResponseEntity<Map<String, Object>> deleteNotice(@PathVariable int id) {
        jdbc.update("DELETE FROM notice_attachments WHERE notice_id = ?", id);
        jdbc.update("DELETE FROM notices WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── COMMITTEES ────────────────────────────────────────────
    @GetMapping("/committees")
    public ResponseEntity<List<Map<String, Object>>> getCommittees() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM committees ORDER BY id DESC"));
    }

    @PostMapping("/committees")
    public ResponseEntity<Map<String, Object>> createCommittee(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO committees (name, description, faculty_name, student_coordinators, location_text, status) VALUES (?, ?, ?, ?, ?, 'active') RETURNING *",
                str(body.get("name"), ""), str(body.get("description"), ""),
                str(body.get("faculty_name"), str(body.get("head_name"), "")),
                str(body.get("student_coordinators"), ""),
                str(body.get("location_text"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/committees/{id}")
    public ResponseEntity<Map<String, Object>> updateCommittee(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE committees SET name = COALESCE(?, name), description = COALESCE(?, description), faculty_name = COALESCE(?, faculty_name), student_coordinators = COALESCE(?, student_coordinators), location_text = COALESCE(?, location_text), updated_at = NOW() WHERE id = ? RETURNING *",
                str(body.get("name"), null), str(body.get("description"), null),
                str(body.get("faculty_name"), str(body.get("head_name"), null)),
                str(body.get("student_coordinators"), null),
                str(body.get("location_text"), null), id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Committee not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/committees/{id}")
    public ResponseEntity<Map<String, Object>> deleteCommittee(@PathVariable int id) {
        jdbc.update("DELETE FROM committees WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── BUS ROUTES ────────────────────────────────────────────
    @GetMapping("/bus-routes")
    public ResponseEntity<List<Map<String, Object>>> getBusRoutes() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM bus_routes ORDER BY id DESC"));
    }

    @PostMapping("/bus-routes")
    public ResponseEntity<Map<String, Object>> createBusRoute(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO bus_routes (title, description, session, image_url, status, is_archived)
                VALUES (?, ?, ?, ?, ?, false)
                RETURNING *
                """,
                str(body.get("title"), str(body.get("route_name"), "Bus Schedule")),
                str(body.get("description"), ""),
                str(body.get("session"), "Morning"),
                str(body.get("image_url"), ""),
                str(body.get("status"), "active")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/bus-routes/{id}")
    public ResponseEntity<Map<String, Object>> updateBusRoute(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE bus_routes SET
                    title = COALESCE(?, title),
                    description = COALESCE(?, description),
                    session = COALESCE(?, session),
                    image_url = COALESCE(?, image_url),
                    status = COALESCE(?, status),
                    is_archived = COALESCE(?, is_archived),
                    updated_at = NOW()
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("title"), str(body.get("route_name"), null)),
                str(body.get("description"), null),
                str(body.get("session"), null),
                str(body.get("image_url"), null),
                str(body.get("status"), null),
                body.get("is_archived") instanceof Boolean b ? b : null, id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Bus route not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/bus-routes/{id}")
    public ResponseEntity<Map<String, Object>> deleteBusRoute(@PathVariable int id) {
        jdbc.update("DELETE FROM bus_routes WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── CONTACT REQUESTS ──────────────────────────────────────
    @GetMapping("/contact-requests")
    public ResponseEntity<Map<String, Object>> getContactRequests() {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM contact_requests ORDER BY created_at DESC");
        return ResponseEntity.ok(Map.of("success", true, "requests", rows));
    }

    @PutMapping("/contact-requests/{id}/status")
    public ResponseEntity<Map<String, Object>> updateContactStatus(@PathVariable int id, @RequestBody Map<String, Object> body) {
        String status = str(body.get("status"), "resolved");
        String adminNotes = str(body.get("admin_notes"), null);
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE contact_requests SET status = ?, admin_notes = COALESCE(?, admin_notes), updated_at = NOW() WHERE id = ? RETURNING *",
                status, adminNotes, id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Contact request not found"));
        return ResponseEntity.ok(Map.of("success", true, "request", updated.get(0)));
    }

    @DeleteMapping("/contact-requests/{id}")
    public ResponseEntity<Map<String, Object>> deleteContactRequest(@PathVariable int id) {
        jdbc.update("DELETE FROM contact_requests WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── REVIEWS MODERATION ────────────────────────────────────
    @GetMapping("/reviews")
    public ResponseEntity<Map<String, Object>> getAdminReviews(@RequestParam(required = false) String status) {
        String sql = "SELECT * FROM reviews"
                + (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status) ? " WHERE status = ?" : "")
                + " ORDER BY created_at DESC";
        List<Map<String, Object>> rows = (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status))
                ? jdbc.queryForList(sql, status)
                : jdbc.queryForList(sql);
        return ResponseEntity.ok(Map.of("success", true, "reviews", rows));
    }

    @GetMapping("/reviews/analytics")
    public ResponseEntity<Map<String, Object>> getReviewAnalytics() {
        Map<String, Object> stats = jdbc.queryForMap("""
                SELECT
                    COUNT(*) AS total,
                    COUNT(*) FILTER (WHERE status = 'approved') AS approved,
                    COUNT(*) FILTER (WHERE status = 'pending') AS pending,
                    COUNT(*) FILTER (WHERE status = 'rejected') AS rejected,
                    COALESCE(ROUND(AVG(rating)::numeric, 2), 0) AS average_rating
                FROM reviews
                """);
        return ResponseEntity.ok(Map.of("success", true, "analytics", stats));
    }

    @PutMapping("/reviews/{id}")
    public ResponseEntity<Map<String, Object>> moderateReview(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE reviews SET
                    status = COALESCE(?, status),
                    featured = COALESCE(?, featured),
                    is_pinned = COALESCE(?, is_pinned),
                    admin_reply = COALESCE(?, admin_reply),
                    updated_at = NOW()
                WHERE id = ?
                RETURNING *
                """,
                str(body.get("status"), null),
                body.get("featured") instanceof Boolean b ? b : (body.get("is_featured") instanceof Boolean b2 ? b2 : null),
                body.get("is_pinned") instanceof Boolean b3 ? b3 : null,
                str(body.get("admin_reply"), null),
                id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Review not found"));
        return ResponseEntity.ok(Map.of("success", true, "review", updated.get(0)));
    }

    @DeleteMapping("/reviews/{id}")
    public ResponseEntity<Map<String, Object>> deleteReview(@PathVariable int id) {
        jdbc.update("DELETE FROM reviews WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
