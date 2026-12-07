package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.security.AuthUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/reviews")
public class ReviewsController {

    private static final Set<String> APPROVED_CATEGORIES = Set.of(
            "Overall Experience", "AI Assistant", "Campus Navigation", "Study Hub",
            "Student Dashboard", "Events", "Clubs", "Senior Connect", "Bus Routes", "General Feedback"
    );

    private final JdbcTemplate jdbc;

    public ReviewsController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createReview(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));

        Integer existing = jdbc.queryForObject("SELECT COUNT(*) FROM reviews WHERE student_id = ?", Integer.class, studentId);
        if (existing != null && existing > 0) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "You have already submitted a review. You can edit your existing review instead."
            ));
        }

        int rating = body.get("rating") instanceof Number n ? n.intValue() : 0;
        String title = str(body.get("title"), "").trim();
        String description = str(body.get("description"), "").trim();
        String category = str(body.get("category"), "");
        String visibility = str(body.get("visibility"), "public");

        if (rating < 1 || rating > 5) {
            return ResponseEntity.badRequest().body(Map.of("error", "Rating must be an integer between 1 and 5."));
        }
        if (title.length() < 3 || title.length() > 100) {
            return ResponseEntity.badRequest().body(Map.of("error", "Title must be between 3 and 100 characters."));
        }
        if (description.length() < 10 || description.length() > 1000) {
            return ResponseEntity.badRequest().body(Map.of("error", "Review text must be between 10 and 1000 characters."));
        }
        if (!APPROVED_CATEGORIES.contains(category)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid review category selected."));
        }
        if (!"public".equals(visibility) && !"anonymous".equals(visibility)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Visibility must be either public or anonymous."));
        }

        List<Map<String, Object>> users = jdbc.queryForList(
                "SELECT u.full_name, u.semester, d.name AS department_name FROM users u LEFT JOIN departments d ON u.department_id = d.id WHERE u.id = ?",
                studentId
        );
        if (users.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Student profile not found."));
        }
        Map<String, Object> student = users.get(0);
        String studentName = str(student.get("full_name"), "Verified Student");
        String dept = str(student.get("department_name"), "General");
        int sem = student.get("semester") instanceof Number n ? n.intValue() : 1;
        int year = Math.max(1, (int) Math.ceil(sem / 2.0));

        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO reviews (student_id, student_name, department, year, rating, title, description, category, visibility, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'pending')
                RETURNING *
                """,
                studentId, studentName, dept, year, rating, title, description, category, visibility
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "review", inserted.get(0)));
    }

    @GetMapping("/my")
    public ResponseEntity<Map<String, Object>> getMyReview(HttpServletRequest request) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM reviews WHERE student_id = ?", studentId);
        return ResponseEntity.ok(Map.of("success", true, "review", rows.isEmpty() ? null : rows.get(0)));
    }

    @PutMapping("/my")
    public ResponseEntity<Map<String, Object>> updateMyReview(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        Integer rating = body.get("rating") instanceof Number n ? n.intValue() : null;
        String title = str(body.get("title"), null);
        String description = str(body.get("description"), null);
        String category = str(body.get("category"), null);
        String visibility = str(body.get("visibility"), null);

        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE reviews SET
                    rating = COALESCE(?, rating),
                    title = COALESCE(?, title),
                    description = COALESCE(?, description),
                    category = COALESCE(?, category),
                    visibility = COALESCE(?, visibility),
                    status = 'pending',
                    updated_at = NOW()
                WHERE student_id = ?
                RETURNING *
                """,
                rating, title, description, category, visibility, studentId
        );
        if (updated.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "No existing review found"));
        }
        return ResponseEntity.ok(Map.of("success", true, "review", updated.get(0)));
    }

    @DeleteMapping("/my")
    public ResponseEntity<Map<String, Object>> deleteMyReview(HttpServletRequest request) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        int count = jdbc.update("DELETE FROM reviews WHERE student_id = ?", studentId);
        if (count == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Review not found"));
        }
        return ResponseEntity.ok(Map.of("success", true, "message", "Review deleted"));
    }

    @PostMapping("/{id}/helpful")
    public ResponseEntity<Map<String, Object>> markHelpful(
            @PathVariable int id,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM review_helpful_votes WHERE review_id = ? AND student_id = ?",
                Integer.class, id, studentId
        );
        if (exists != null && exists > 0) {
            jdbc.update("DELETE FROM review_helpful_votes WHERE review_id = ? AND student_id = ?", id, studentId);
            jdbc.update("UPDATE reviews SET helpful_count = GREATEST(0, COALESCE(helpful_count, 0) - 1) WHERE id = ?", id);
            return ResponseEntity.ok(Map.of("success", true, "helpful", false));
        } else {
            jdbc.update("INSERT INTO review_helpful_votes (review_id, student_id) VALUES (?, ?)", id, studentId);
            jdbc.update("UPDATE reviews SET helpful_count = COALESCE(helpful_count, 0) + 1 WHERE id = ?", id);
            return ResponseEntity.ok(Map.of("success", true, "helpful", true));
        }
    }

    @PostMapping("/{id}/report")
    public ResponseEntity<Map<String, Object>> reportReview(
            @PathVariable int id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        String reason = str(body.get("reason"), "Inappropriate content");
        jdbc.update(
                "INSERT INTO review_reports (review_id, student_id, reason) VALUES (?, ?, ?)",
                id, studentId, reason
        );
        return ResponseEntity.ok(Map.of("success", true, "message", "Review reported for moderation"));
    }

    @GetMapping("/public")
    public ResponseEntity<Map<String, Object>> getPublicReviews(
            @RequestParam(required = false) String category
    ) {
        String sql = """
                SELECT id, student_name, department, year, rating, title, description, category, visibility, helpful_count, created_at, featured, is_pinned
                FROM reviews
                WHERE status = 'approved' AND visibility = 'public'
                """
                + (category != null && !category.isBlank() && !"All".equalsIgnoreCase(category) ? " AND category = ?" : "")
                + " ORDER BY COALESCE(is_pinned, false) DESC, created_at DESC";

        List<Map<String, Object>> reviews = (category != null && !category.isBlank() && !"All".equalsIgnoreCase(category))
                ? jdbc.queryForList(sql, category)
                : jdbc.queryForList(sql);

        for (Map<String, Object> r : reviews) {
            if ("anonymous".equalsIgnoreCase(String.valueOf(r.get("visibility")))) {
                r.put("student_name", "Anonymous Student");
            }
        }

        Map<String, Object> stats = jdbc.queryForMap(
                "SELECT COUNT(*)::integer AS total_count, COALESCE(AVG(rating), 0)::numeric AS avg_rating FROM reviews WHERE status = 'approved'"
        );
        List<Map<String, Object>> categoriesBreakdown = jdbc.queryForList(
                "SELECT category, COUNT(*)::integer AS count, ROUND(AVG(rating)::numeric, 1) AS avg_rating FROM reviews WHERE status = 'approved' GROUP BY category"
        );

        return ResponseEntity.ok(Map.of(
                "success", true,
                "reviews", reviews,
                "stats", stats,
                "categoriesBreakdown", categoriesBreakdown
        ));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
