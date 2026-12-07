package edu.saranathan.pathmate.controller;

import edu.saranathan.pathmate.security.AuthUtils;
import edu.saranathan.pathmate.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.sql.Date;
import java.util.*;

@RestController
@RequestMapping("/api/tasks")
public class TasksController {

    private final JdbcTemplate jdbc;

    public TasksController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getTasks(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String task_type,
            @RequestParam(required = false) String include_archived,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));

        jdbc.update(
                "UPDATE student_tasks SET status = 'overdue', updated_at = NOW() WHERE student_id = ? AND status = 'pending' AND due_date < CURRENT_DATE",
                studentId
        );

        StringBuilder sql = new StringBuilder("""
                SELECT t.*, m.activity_id AS mapped_activity_id, m.activity_type AS mapped_activity_type,
                       m.original_title, m.original_category, m.original_venue, m.original_date
                FROM student_tasks t
                LEFT JOIN student_task_activity_mapping m ON t.id = m.task_id
                WHERE t.student_id = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(studentId);

        if (!"true".equalsIgnoreCase(include_archived)) {
            sql.append(" AND t.is_archived = false");
        }
        if (status != null && !status.isBlank() && !"all".equalsIgnoreCase(status)) {
            sql.append(" AND t.status = ?");
            params.add(status);
        }
        if (category != null && !category.isBlank() && !"all".equalsIgnoreCase(category)) {
            sql.append(" AND t.category = ?");
            params.add(category);
        }
        if (priority != null && !priority.isBlank() && !"all".equalsIgnoreCase(priority)) {
            sql.append(" AND t.priority = ?");
            params.add(priority);
        }
        if (task_type != null && !task_type.isBlank() && !"all".equalsIgnoreCase(task_type)) {
            sql.append(" AND t.task_type = ?");
            params.add(task_type);
        }
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(t.title) LIKE ? OR LOWER(t.description) LIKE ? OR LOWER(t.notes) LIKE ?)");
            String like = "%" + search.trim().toLowerCase() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY t.due_date ASC NULLS LAST, t.created_at DESC");

        return ResponseEntity.ok(jdbc.queryForList(sql.toString(), params.toArray()));
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary(HttpServletRequest request) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        Map<String, Object> row = jdbc.queryForMap(
                """
                SELECT
                    COUNT(*) FILTER (WHERE is_archived = false) AS total,
                    COUNT(*) FILTER (WHERE status = 'pending' AND is_archived = false) AS pending,
                    COUNT(*) FILTER (WHERE status = 'completed' AND is_archived = false) AS completed,
                    COUNT(*) FILTER (WHERE status = 'overdue' AND is_archived = false) AS overdue,
                    COUNT(*) FILTER (WHERE due_date = CURRENT_DATE AND status != 'completed' AND is_archived = false) AS due_today
                FROM student_tasks WHERE student_id = ?
                """,
                studentId
        );
        return ResponseEntity.ok(row);
    }

    @GetMapping("/available-activities")
    public ResponseEntity<Map<String, Object>> getAvailableActivities(HttpServletRequest request) {
        AuthUtils.requireUser(request);
        List<Map<String, Object>> events = jdbc.queryForList(
                "SELECT id, title, description, event_date, venue, category FROM events WHERE status = 'PUBLISHED' OR status IS NULL ORDER BY event_date ASC LIMIT 30"
        );
        List<Map<String, Object>> clubs = jdbc.queryForList(
                "SELECT id, name, description, category, meeting_schedule FROM clubs ORDER BY name ASC LIMIT 30"
        );
        return ResponseEntity.ok(Map.of("events", events, "clubs", clubs));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createTask(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        String title = str(body.get("title"), "").trim();
        if (title.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Task title is required"));
        }

        String description = str(body.get("description"), "");
        String category = str(body.get("category"), "Academic");
        String priority = str(body.get("priority"), "medium");
        String status = str(body.get("status"), "pending");
        String taskType = str(body.get("task_type"), "personal");
        String dueDateStr = str(body.get("due_date"), null);
        String dueTime = str(body.get("due_time"), null);
        String notes = str(body.get("notes"), "");
        Date dueDate = (dueDateStr != null && !dueDateStr.isBlank()) ? Date.valueOf(dueDateStr.substring(0, 10)) : null;

        List<Map<String, Object>> inserted = jdbc.queryForList(
                """
                INSERT INTO student_tasks (student_id, title, description, category, priority, status, task_type, due_date, due_time, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING *
                """,
                studentId, title, description, category, priority, status, taskType, dueDate, dueTime, notes
        );

        Map<String, Object> task = inserted.get(0);
        if (body.get("activity_id") != null) {
            jdbc.update(
                    """
                    INSERT INTO student_task_activity_mapping (task_id, activity_id, activity_type, original_title, original_category, original_venue, original_date)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    task.get("id"),
                    body.get("activity_id"),
                    str(body.get("activity_type"), "event"),
                    str(body.get("original_title"), title),
                    str(body.get("original_category"), category),
                    str(body.get("original_venue"), ""),
                    str(body.get("original_date"), "")
            );
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(task);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateTask(
            @PathVariable int id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        String title = str(body.get("title"), null);
        String description = str(body.get("description"), null);
        String category = str(body.get("category"), null);
        String priority = str(body.get("priority"), null);
        String status = str(body.get("status"), null);
        String notes = str(body.get("notes"), null);
        String dueDateStr = str(body.get("due_date"), null);
        Date dueDate = (dueDateStr != null && !dueDateStr.isBlank()) ? Date.valueOf(dueDateStr.substring(0, 10)) : null;

        List<Map<String, Object>> updated = jdbc.queryForList(
                """
                UPDATE student_tasks SET
                    title = COALESCE(?, title),
                    description = COALESCE(?, description),
                    category = COALESCE(?, category),
                    priority = COALESCE(?, priority),
                    status = COALESCE(?, status),
                    due_date = COALESCE(?, due_date),
                    notes = COALESCE(?, notes),
                    updated_at = NOW()
                WHERE id = ? AND student_id = ?
                RETURNING *
                """,
                title, description, category, priority, status, dueDate, notes, id, studentId
        );

        if (updated.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Task not found"));
        }
        return ResponseEntity.ok(updated.get(0));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable int id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        String status = str(body.get("status"), "completed");
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE student_tasks SET status = ?, updated_at = NOW() WHERE id = ? AND student_id = ? RETURNING *",
                status, id, studentId
        );
        if (updated.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Task not found"));
        }
        return ResponseEntity.ok(updated.get(0));
    }

    @PatchMapping("/{id}/archive")
    public ResponseEntity<Map<String, Object>> archiveTask(
            @PathVariable int id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        boolean archived = body == null || !Boolean.FALSE.equals(body.get("is_archived"));
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE student_tasks SET is_archived = ?, updated_at = NOW() WHERE id = ? AND student_id = ? RETURNING *",
                archived, id, studentId
        );
        if (updated.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Task not found"));
        }
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteTask(
            @PathVariable int id,
            HttpServletRequest request
    ) {
        int studentId = AuthUtils.parseUserIdInt(AuthUtils.requireUser(request));
        int rows = jdbc.update("DELETE FROM student_tasks WHERE id = ? AND student_id = ?", id, studentId);
        if (rows == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Task not found"));
        }
        return ResponseEntity.ok(Map.of("success", true, "message", "Task deleted"));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
