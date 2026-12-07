package edu.saranathan.pathmate.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.saranathan.pathmate.security.AuthUtils;
import edu.saranathan.pathmate.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/state")
public class UserStateController {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public UserStateController(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/user-state")
    public ResponseEntity<Map<String, Object>> getUserState(HttpServletRequest request) {
        AuthenticatedUser user = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(user);

        List<Object> readNotices = jdbc.queryForList("SELECT notice_id FROM notice_reads WHERE user_id = ?", userId)
                .stream().map(r -> r.get("notice_id")).toList();
        List<Object> bookmarkedNotices = jdbc.queryForList("SELECT notice_id FROM notice_bookmarks WHERE user_id = ?", userId)
                .stream().map(r -> r.get("notice_id")).toList();

        Map<String, Object> checklist = new LinkedHashMap<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT task_id, is_done FROM fresher_checklist WHERE user_id = ?", userId)) {
            checklist.put(String.valueOf(row.get("task_id")), row.get("is_done"));
        }

        Map<String, Object> preferences = new LinkedHashMap<>();
        for (Map<String, Object> row : jdbc.queryForList("SELECT key, value FROM user_preferences WHERE user_id = ?", userId)) {
            String key = String.valueOf(row.get("key"));
            String val = row.get("value") != null ? String.valueOf(row.get("value")) : null;
            try {
                preferences.put(key, val != null ? objectMapper.readValue(val, Object.class) : null);
            } catch (Exception e) {
                preferences.put(key, val);
            }
        }

        grantAchievementSafely(userId, "daily_login", "Daily Login",
                "Logged in to PathMate to check academic schedules.", "login");

        return ResponseEntity.ok(Map.of(
                "success", true,
                "readNotices", readNotices,
                "bookmarkedNotices", bookmarkedNotices,
                "fresherChecklist", checklist,
                "preferences", preferences
        ));
    }

    @PostMapping("/user-state/read-notice")
    public ResponseEntity<Map<String, Object>> markNoticeRead(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        AuthenticatedUser user = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(user);
        Object noticeId = body.get("noticeId");
        if (noticeId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "noticeId is required"));
        }
        jdbc.update(
                "INSERT INTO notice_reads (user_id, notice_id) VALUES (?, ?) ON CONFLICT (user_id, notice_id) DO NOTHING",
                userId, noticeId
        );
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/user-state/bookmark-notice")
    public ResponseEntity<Map<String, Object>> toggleBookmarkNotice(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        AuthenticatedUser user = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(user);
        Object noticeId = body.get("noticeId");
        if (noticeId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "noticeId is required"));
        }

        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notice_bookmarks WHERE user_id = ? AND notice_id = ?",
                Integer.class, userId, noticeId
        );
        boolean bookmarked;
        if (exists != null && exists > 0) {
            jdbc.update("DELETE FROM notice_bookmarks WHERE user_id = ? AND notice_id = ?", userId, noticeId);
            bookmarked = false;
        } else {
            jdbc.update("INSERT INTO notice_bookmarks (user_id, notice_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    userId, noticeId);
            bookmarked = true;
        }
        return ResponseEntity.ok(Map.of("success", true, "bookmarked", bookmarked));
    }

    @PostMapping("/user-state/checklist")
    public ResponseEntity<Map<String, Object>> updateChecklist(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        AuthenticatedUser user = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(user);
        String taskId = body.get("taskId") != null ? String.valueOf(body.get("taskId")) : null;
        boolean isDone = Boolean.TRUE.equals(body.get("isDone"));
        if (taskId == null || taskId.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "taskId is required"));
        }

        jdbc.update(
                """
                INSERT INTO fresher_checklist (user_id, task_id, is_done, updated_at)
                VALUES (?, ?, ?, NOW())
                ON CONFLICT (user_id, task_id) DO UPDATE SET is_done = EXCLUDED.is_done, updated_at = NOW()
                """,
                userId, taskId, isDone
        );
        return ResponseEntity.ok(Map.of("success", true, "taskId", taskId, "isDone", isDone));
    }

    @PostMapping("/user-state/preference")
    public ResponseEntity<Map<String, Object>> updatePreference(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) throws Exception {
        AuthenticatedUser user = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(user);
        String key = body.get("key") != null ? String.valueOf(body.get("key")) : null;
        if (key == null || key.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "key is required"));
        }
        String valueJson = objectMapper.writeValueAsString(body.get("value"));
        jdbc.update(
                """
                INSERT INTO user_preferences (user_id, key, value)
                VALUES (?, ?, ?)
                ON CONFLICT (user_id, key) DO UPDATE SET value = EXCLUDED.value
                """,
                userId, key, valueJson
        );
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/activity-timeline/{userId}")
    public ResponseEntity<Map<String, Object>> getActivityTimeline(
            @PathVariable int userId,
            HttpServletRequest request
    ) {
        AuthUtils.requireUser(request);
        List<Map<String, Object>> logs = jdbc.queryForList(
                "SELECT * FROM activity_timeline WHERE user_id = ? ORDER BY created_at DESC LIMIT 30",
                userId
        );
        return ResponseEntity.ok(Map.of("success", true, "timeline", logs));
    }

    @GetMapping("/achievements/{userId}")
    public ResponseEntity<Map<String, Object>> getAchievements(
            @PathVariable int userId,
            HttpServletRequest request
    ) {
        AuthUtils.requireUser(request);
        List<Map<String, Object>> items = jdbc.queryForList(
                "SELECT * FROM student_achievements WHERE user_id = ? ORDER BY earned_at DESC",
                userId
        );
        return ResponseEntity.ok(Map.of("success", true, "achievements", items));
    }

    @GetMapping("/notifications")
    public ResponseEntity<Map<String, Object>> getNotifications(HttpServletRequest request) {
        AuthenticatedUser user = AuthUtils.requireUser(request);
        int userId = AuthUtils.parseUserIdInt(user);
        List<Map<String, Object>> items = jdbc.queryForList(
                """
                SELECT * FROM student_notifications
                WHERE student_id = ? OR student_id IS NULL
                ORDER BY created_at DESC LIMIT 30
                """,
                userId
        );
        return ResponseEntity.ok(Map.of("success", true, "notifications", items));
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<Map<String, Object>> markNotificationRead(
            @PathVariable int id,
            HttpServletRequest request
    ) {
        AuthUtils.requireUser(request);
        jdbc.update("UPDATE student_notifications SET is_read = TRUE WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    private void grantAchievementSafely(int userId, String achievementId, String title, String desc, String icon) {
        try {
            jdbc.update(
                    """
                    INSERT INTO student_achievements (user_id, achievement_id, title, description, badge_icon)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (user_id, achievement_id) DO NOTHING
                    """,
                    userId, achievementId, title, desc, icon
            );
        } catch (Exception ignored) {
        }
    }
}
