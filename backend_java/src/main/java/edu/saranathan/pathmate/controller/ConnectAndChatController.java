package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.service.GeminiService;
import edu.saranathan.pathmate.service.ScraperService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class ConnectAndChatController {

    private final JdbcTemplate jdbc;
    private final GeminiService geminiService;
    private final ScraperService scraperService;

    public ConnectAndChatController(
            JdbcTemplate jdbc,
            GeminiService geminiService,
            ScraperService scraperService
    ) {
        this.jdbc = jdbc;
        this.geminiService = geminiService;
        this.scraperService = scraperService;
    }

    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody Map<String, Object> body) {
        String message = str(body.get("message"), str(body.get("query"), "")).trim();
        Object userId = body.get("userId");
        if (message.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty"));
        }

        // Gather grounded context from FAQs & campus docs
        List<Map<String, Object>> faqs = jdbc.queryForList(
                "SELECT question, answer FROM faqs WHERE LOWER(question) LIKE ? OR LOWER(answer) LIKE ? LIMIT 5",
                "%" + message.toLowerCase() + "%", "%" + message.toLowerCase() + "%"
        );
        StringBuilder context = new StringBuilder();
        for (Map<String, Object> f : faqs) {
            context.append("FAQ Q: ").append(f.get("question")).append("\nA: ").append(f.get("answer")).append("\n\n");
        }

        if (context.isEmpty()) {
            String url = scraperService.getRelevantUrl(message);
            context.append(scraperService.fetchWebsiteContent(url));
        }

        String reply = geminiService.answerGroundedQuestion(message, context.toString());

        try {
            jdbc.update(
                    "INSERT INTO chat_messages (user_id, role, content) VALUES (?, 'user', ?), (?, 'assistant', ?)",
                    userId, message, userId, reply
            );
        } catch (Exception ignored) {
        }

        return ResponseEntity.ok(Map.of(
                "success", true,
                "reply", reply,
                "answer", reply,
                "sources", faqs.size()
        ));
    }

    @PostMapping("/chat/report")
    public ResponseEntity<Map<String, Object>> reportChat(@RequestBody Map<String, Object> body) {
        String question = str(body.get("question"), str(body.get("message"), ""));
        jdbc.update(
                "INSERT INTO unknown_questions (question, status) VALUES (?, 'pending')",
                question
        );
        return ResponseEntity.ok(Map.of("success", true, "message", "Question logged for admin review"));
    }

    @PostMapping("/chat/report-answer")
    public ResponseEntity<Map<String, Object>> reportChatAnswer(@RequestBody Map<String, Object> body) {
        jdbc.update(
                "INSERT INTO ai_reports (question, ai_answer, reported_reason, resolution_status) VALUES (?, ?, ?, 'pending')",
                str(body.get("question"), ""),
                str(body.get("answer"), str(body.get("ai_answer"), "")),
                str(body.get("reason"), "Inaccurate answer")
        );
        return ResponseEntity.ok(Map.of("success", true, "message", "AI answer reported for admin review"));
    }

    @PostMapping("/translate")
    public ResponseEntity<Map<String, Object>> translate(@RequestBody Map<String, Object> body) {
        String text = str(body.get("text"), "");
        String target = str(body.get("targetLanguage"), str(body.get("target"), "en"));
        String translated = geminiService.translateText(text, target);
        return ResponseEntity.ok(Map.of("success", true, "translatedText", translated));
    }

    @GetMapping("/digest")
    public ResponseEntity<Map<String, Object>> getDigest() {
        List<Map<String, Object>> events = jdbc.queryForList("SELECT id, title, event_date FROM events LIMIT 10");
        List<Map<String, Object>> clubs = jdbc.queryForList("SELECT id, name, category FROM clubs LIMIT 10");
        String digest = geminiService.generateDigest(events, clubs);
        return ResponseEntity.ok(Map.of("success", true, "digest", digest, "events", events, "clubs", clubs));
    }

    @PostMapping("/roommate/opt-in")
    public ResponseEntity<Map<String, Object>> roommateOptIn(@RequestBody Map<String, Object> body) {
        Object userId = body.get("userId");
        boolean isVisible = !Boolean.FALSE.equals(body.get("is_visible"));
        jdbc.update(
                """
                INSERT INTO roommate_opt_in (user_id, is_visible)
                VALUES (?, ?)
                ON CONFLICT (user_id) DO UPDATE SET is_visible = EXCLUDED.is_visible
                """,
                userId, isVisible
        );
        return ResponseEntity.ok(Map.of("success", true, "message", "Roommate opt-in updated"));
    }

    @GetMapping("/roommate/matches/{userId}")
    public ResponseEntity<Map<String, Object>> getRoommateMatches(@PathVariable int userId) {
        List<Map<String, Object>> candidates = jdbc.queryForList(
                """
                SELECT r.*, u.full_name, u.email, d.name AS department_name
                FROM roommate_opt_in ro
                JOIN users u ON ro.user_id = u.id
                LEFT JOIN roommates r ON r.user_id = u.id
                LEFT JOIN departments d ON u.department_id = d.id
                WHERE ro.user_id != ? AND COALESCE(ro.is_visible, true) = true
                """,
                userId
        );
        return ResponseEntity.ok(Map.of("success", true, "matches", candidates));
    }

    @PostMapping("/roommate/request")
    public ResponseEntity<Map<String, Object>> createRoommateRequest(@RequestBody Map<String, Object> body) {
        Object requesterId = body.get("requester_id") != null ? body.get("requester_id") : body.get("senderId");
        Object requestedId = body.get("requested_id") != null ? body.get("requested_id") : body.get("receiverId");
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO roommate_match_requests (requester_id, requested_id, status) VALUES (?, ?, 'pending') RETURNING *",
                requesterId, requestedId
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "request", inserted.get(0)));
    }

    @PatchMapping("/roommate/request/{id}")
    public ResponseEntity<Map<String, Object>> updateRoommateRequest(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        String status = str(body.get("status"), "accepted");
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE roommate_match_requests SET status = ? WHERE id = ? RETURNING *",
                status, id
        );
        if (updated.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Request not found"));
        }
        return ResponseEntity.ok(Map.of("success", true, "request", updated.get(0)));
    }

    @GetMapping("/roommates")
    public ResponseEntity<List<Map<String, Object>>> getRoommates() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM roommates ORDER BY id DESC"));
    }

    @PostMapping("/roommates/profile")
    public ResponseEntity<Map<String, Object>> upsertRoommateProfile(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO roommates (name, department, hostel_block, sleep_schedule, study_habits, contact_email, hobbies)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                str(body.get("name"), "Student"),
                str(body.get("department"), "CSE"),
                str(body.get("hostel_block"), "Block A"),
                str(body.get("sleep_schedule"), "Flexible"),
                str(body.get("study_habits"), str(body.get("habits"), "")),
                str(body.get("contact_email"), str(body.get("contact_info"), "")),
                str(body.get("hobbies"), str(body.get("bio"), ""))
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "profile", inserted.get(0)));
    }

    @GetMapping("/seniors")
    public ResponseEntity<List<Map<String, Object>>> getSeniors() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM seniors ORDER BY id DESC"));
    }

    @PostMapping("/seniors")
    public ResponseEntity<Map<String, Object>> createSenior(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO seniors (name, department, year, skills, email, linkedin_url)
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                str(body.get("name"), ""),
                str(body.get("department"), "CSE"),
                body.get("year") instanceof Number n ? n.intValue() : 3,
                str(body.get("skills"), ""),
                str(body.get("email"), str(body.get("contact_email"), "")),
                str(body.get("linkedin_url"), "")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "senior", inserted.get(0)));
    }

    @PostMapping("/contact")
    public ResponseEntity<Map<String, Object>> submitContactRequest(@RequestBody Map<String, Object> body) {
        String name = str(body.get("name"), "").trim();
        String email = str(body.get("email"), "").trim();
        String category = str(body.get("category"), str(body.get("subject"), "General Inquiry")).trim();
        String message = str(body.get("message"), "").trim();
        String pageRef = str(body.get("page_reference"), "/contact");
        if (name.isBlank() || email.isBlank() || message.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Name, email, and message are required."));
        }
        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO contact_requests (user_id, name, email, category, message, page_reference, status)
                VALUES (?, ?, ?, ?, ?, ?, 'pending')
                RETURNING *
                """,
                body.get("user_id"), name, email, category, message, pageRef
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "contactRequest", inserted.get(0)));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
