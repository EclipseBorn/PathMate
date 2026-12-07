package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.service.GeminiService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class OnboardingController {

    private final JdbcTemplate jdbc;
    private final GeminiService geminiService;

    public OnboardingController(JdbcTemplate jdbc, GeminiService geminiService) {
        this.jdbc = jdbc;
        this.geminiService = geminiService;
    }

    @PostMapping("/onboarding")
    public ResponseEntity<Map<String, Object>> completeOnboarding(@RequestBody Map<String, Object> body) {
        String name = str(body.get("name"), str(body.get("full_name"), "Fresher")).trim();
        String rollNumber = str(body.get("roll_number"), str(body.get("register_number"), "")).trim();
        String email = str(body.get("email"), "").trim();
        String stayType = str(body.get("stay_type"), "day_scholar");
        String hostelBlock = str(body.get("hostel_block"), "");
        String interestsText = str(body.get("interests_text"), "");

        @SuppressWarnings("unchecked")
        List<String> explicitInterests = body.get("interests") instanceof List<?> l
                ? l.stream().map(String::valueOf).toList()
                : List.of();

        List<Map<String, Object>> allInterests = jdbc.queryForList("SELECT id, label FROM interests");
        List<String> availableLabels = allInterests.stream().map(r -> String.valueOf(r.get("label"))).toList();

        Set<String> resolvedLabels = new LinkedHashSet<>(explicitInterests);
        if (!interestsText.isBlank()) {
            resolvedLabels.addAll(geminiService.mapTextToInterests(interestsText, availableLabels));
        }

        List<Map<String, Object>> userRows = email.isBlank()
                ? List.of()
                : jdbc.queryForList("SELECT id FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1", email);

        Object userId;
        if (!userRows.isEmpty()) {
            userId = userRows.get(0).get("id");
            jdbc.update(
                    "UPDATE users SET name = ?, full_name = ?, stay_type = ?, hostel_block = ? WHERE id = ?",
                    name, name, stayType, hostelBlock, userId
            );
        } else {
            List<Map<String, Object>> inserted = jdbc.queryForList(
                    """
                    INSERT INTO users (name, full_name, roll_number, email, stay_type, hostel_block, role, status)
                    VALUES (?, ?, ?, ?, ?, ?, 'student', 'active')
                    RETURNING id
                    """,
                    name, name, rollNumber.isBlank() ? null : rollNumber,
                    email.isBlank() ? null : email, stayType, hostelBlock
            );
            userId = inserted.get(0).get("id");
        }

        jdbc.update("DELETE FROM user_interests WHERE user_id = ?", userId);
        for (Map<String, Object> row : allInterests) {
            String label = String.valueOf(row.get("label"));
            if (resolvedLabels.stream().anyMatch(x -> x.equalsIgnoreCase(label))) {
                jdbc.update(
                        "INSERT INTO user_interests (user_id, interest_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                        userId, row.get("id")
                );
            }
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "success", true,
                "userId", userId,
                "mappedInterests", resolvedLabels
        ));
    }

    @GetMapping("/matches/{userId}")
    public ResponseEntity<Map<String, Object>> getMatches(@PathVariable int userId) {
        List<Map<String, Object>> clubs = jdbc.queryForList(
                """
                SELECT c.*, COUNT(ci.interest_id) AS overlap_score
                FROM clubs c
                LEFT JOIN club_interests ci ON c.id = ci.club_id
                LEFT JOIN user_interests ui ON ci.interest_id = ui.interest_id AND ui.user_id = ?
                GROUP BY c.id
                ORDER BY overlap_score DESC, c.name ASC
                """,
                userId
        );
        List<Map<String, Object>> events = jdbc.queryForList(
                "SELECT * FROM events WHERE status = 'PUBLISHED' OR status IS NULL ORDER BY event_date ASC LIMIT 20"
        );
        return ResponseEntity.ok(Map.of("success", true, "clubs", clubs, "events", events));
    }

    @PostMapping("/registrations")
    public ResponseEntity<Map<String, Object>> registerForEventOrClub(@RequestBody Map<String, Object> body) {
        Object userId = body.get("user_id");
        String type = body.get("event_id") != null ? "event"
                : str(body.get("club_or_event_type"), "club");
        Object targetId = body.get("club_or_event_id") != null ? body.get("club_or_event_id")
                : (body.get("event_id") != null ? body.get("event_id") : body.get("club_id"));

        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO user_registrations (user_id, club_or_event_type, club_or_event_id, status)
                VALUES (?, ?, ?, 'registered')
                RETURNING *
                """,
                userId, type, targetId
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "registration", inserted.get(0)));
    }

    @PostMapping("/checklist/{regId}")
    public ResponseEntity<Map<String, Object>> generateChecklist(
            @PathVariable int regId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        List<Map<String, Object>> existing = jdbc.queryForList(
                "SELECT * FROM checklist_items WHERE user_registration_id = ? ORDER BY step_order ASC, id ASC",
                regId
        );
        if (!existing.isEmpty()) {
            return ResponseEntity.ok(Map.of("success", true, "items", existing));
        }

        List<String> defaults = List.of(
                "Verify student ID & registration confirmation",
                "Check venue & reporting time on Campus Map",
                "Join the official WhatsApp/club announcement group"
        );
        List<Map<String, Object>> created = new ArrayList<>();
        int order = 1;
        for (String label : defaults) {
            created.addAll(jdbc.queryForList(
                    "INSERT INTO checklist_items (user_registration_id, step_order, step_text, is_done) VALUES (?, ?, ?, FALSE) RETURNING *",
                    regId, order++, label
            ));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "items", created));
    }

    @PatchMapping("/checklist-item/{id}")
    public ResponseEntity<Map<String, Object>> toggleChecklistItem(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        boolean completed = Boolean.TRUE.equals(body.get("is_done")) || Boolean.TRUE.equals(body.get("is_completed"));
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE checklist_items SET is_done = ? WHERE id = ? RETURNING *",
                completed, id
        );
        if (updated.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Checklist item not found"));
        }
        return ResponseEntity.ok(Map.of("success", true, "item", updated.get(0)));
    }

    @GetMapping("/timeline/{userId}")
    public ResponseEntity<Map<String, Object>> getTimeline(@PathVariable int userId) {
        List<Map<String, Object>> regs = jdbc.queryForList(
                "SELECT * FROM user_registrations WHERE user_id = ? ORDER BY created_at DESC",
                userId
        );
        List<Map<String, Object>> activity = jdbc.queryForList(
                "SELECT * FROM activity_timeline WHERE user_id = ? ORDER BY created_at DESC LIMIT 20",
                userId
        );
        return ResponseEntity.ok(Map.of("success", true, "registrations", regs, "timeline", activity));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
