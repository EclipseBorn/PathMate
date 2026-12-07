package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.security.AuthUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class CampusContentController {

    private final JdbcTemplate jdbc;

    public CampusContentController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/notices")
    public ResponseEntity<List<Map<String, Object>>> getNotices() {
        List<Map<String, Object>> notices = jdbc.queryForList(
                "SELECT * FROM notices ORDER BY COALESCE(is_pinned, false) DESC, created_at DESC"
        );
        List<Map<String, Object>> allAtts = jdbc.queryForList("SELECT * FROM notice_attachments ORDER BY id ASC");
        Map<Object, List<Map<String, Object>>> byNotice = new HashMap<>();
        for (Map<String, Object> att : allAtts) {
            byNotice.computeIfAbsent(att.get("notice_id"), k -> new ArrayList<>()).add(att);
        }
        for (Map<String, Object> n : notices) {
            n.put("attachments", byNotice.getOrDefault(n.get("id"), List.of()));
        }
        return ResponseEntity.ok(notices);
    }

    @GetMapping("/clubs")
    public ResponseEntity<List<Map<String, Object>>> getClubs() {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT * FROM clubs WHERE status IS NULL OR status != 'ARCHIVED' ORDER BY COALESCE(featured, false) DESC, name ASC"
        ));
    }

    @GetMapping("/clubs/{id}")
    public ResponseEntity<Map<String, Object>> getClubById(@PathVariable int id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM clubs WHERE id = ?", id);
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Club not found"));
        }
        return ResponseEntity.ok(rows.get(0));
    }

    @GetMapping("/events")
    public ResponseEntity<List<Map<String, Object>>> getEvents() {
        return ResponseEntity.ok(jdbc.queryForList(
                "SELECT * FROM events WHERE status IS NULL OR status != 'ARCHIVED' ORDER BY COALESCE(featured, false) DESC, event_date ASC"
        ));
    }

    @GetMapping("/events/{id}")
    public ResponseEntity<Map<String, Object>> getEventById(@PathVariable int id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM events WHERE id = ?", id);
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Event not found"));
        }
        return ResponseEntity.ok(rows.get(0));
    }

    @PostMapping("/events/{id}/register")
    public ResponseEntity<Map<String, Object>> registerEvent(
            @PathVariable int id,
            HttpServletRequest request
    ) {
        int userId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        jdbc.update(
                "INSERT INTO event_registrations (event_id, student_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                id, userId
        );
        return ResponseEntity.ok(Map.of("success", true, "registered", true, "eventId", id));
    }

    @DeleteMapping("/events/{id}/register")
    public ResponseEntity<Map<String, Object>> unregisterEvent(
            @PathVariable int id,
            HttpServletRequest request
    ) {
        int userId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        jdbc.update("DELETE FROM event_registrations WHERE event_id = ? AND student_id = ?", id, userId);
        return ResponseEntity.ok(Map.of("success", true, "registered", false, "eventId", id));
    }

    @GetMapping("/committees")
    public ResponseEntity<List<Map<String, Object>>> getCommittees() {
        List<Map<String, Object>> committees = jdbc.queryForList("SELECT * FROM committees ORDER BY id ASC");
        List<Map<String, Object>> allMembers = jdbc.queryForList("SELECT * FROM committee_members ORDER BY id ASC");
        Map<Object, List<Map<String, Object>>> byCommittee = new HashMap<>();
        for (Map<String, Object> m : allMembers) {
            byCommittee.computeIfAbsent(m.get("committee_id"), k -> new ArrayList<>()).add(m);
        }
        for (Map<String, Object> c : committees) {
            c.put("members", byCommittee.getOrDefault(c.get("id"), List.of()));
        }
        return ResponseEntity.ok(committees);
    }

    @GetMapping("/suggested-faqs")
    public ResponseEntity<List<Map<String, Object>>> getSuggestedFaqs() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM faqs ORDER BY id ASC LIMIT 25"));
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getCampusStats() {
        Map<String, Object> counts = jdbc.queryForMap("""
                SELECT
                    (SELECT COUNT(*) FROM users WHERE role = 'student') AS students,
                    (SELECT COUNT(*) FROM clubs) AS clubs,
                    (SELECT COUNT(*) FROM events) AS events,
                    (SELECT COUNT(*) FROM notices) AS notices,
                    (SELECT COUNT(*) FROM locations) AS locations
                """);
        Map<String, Object> out = new LinkedHashMap<>(counts);
        out.put("customStats", jdbc.queryForList("SELECT * FROM campus_stats ORDER BY id ASC"));
        return ResponseEntity.ok(out);
    }

    @GetMapping("/activity-logs")
    public ResponseEntity<List<Map<String, Object>>> getActivityLogs() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM activity_logs ORDER BY created_at DESC LIMIT 30"));
    }

    @GetMapping("/settings")
    public ResponseEntity<Map<String, Object>> getPublicSettings() {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT key, value FROM system_settings");
        Map<String, Object> settings = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            settings.put(String.valueOf(r.get("key")), r.get("value"));
        }
        return ResponseEntity.ok(settings);
    }

    private int count(String sql) {
        try {
            Integer c = jdbc.queryForObject(sql, Integer.class);
            return c != null ? c : 0;
        } catch (Exception e) {
            return 0;
        }
    }
}
