package edu.saranathan.pathmate.controller.admin;

import edu.saranathan.pathmate.service.FileStorageService;
import edu.saranathan.pathmate.service.ScraperService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminKnowledgeAndMediaController {

    private final JdbcTemplate jdbc;
    private final FileStorageService fileStorageService;
    private final ScraperService scraperService;

    public AdminKnowledgeAndMediaController(
            JdbcTemplate jdbc,
            FileStorageService fileStorageService,
            ScraperService scraperService
    ) {
        this.jdbc = jdbc;
        this.fileStorageService = fileStorageService;
        this.scraperService = scraperService;
    }

    // ── FAQS & KNOWLEDGE BASE ─────────────────────────────────
    @GetMapping("/knowledge/faqs")
    public ResponseEntity<List<Map<String, Object>>> getFaqs() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM faqs ORDER BY id DESC"));
    }

    @PostMapping("/knowledge/faqs")
    public ResponseEntity<Map<String, Object>> createFaq(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO faqs (question, answer, category) VALUES (?, ?, ?) RETURNING *",
                str(body.get("question"), ""), str(body.get("answer"), ""), str(body.get("category"), "General")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @PutMapping("/knowledge/faqs/{id}")
    public ResponseEntity<Map<String, Object>> updateFaq(@PathVariable int id, @RequestBody Map<String, Object> body) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE faqs SET question = COALESCE(?, question), answer = COALESCE(?, answer), category = COALESCE(?, category), updated_at = NOW() WHERE id = ? RETURNING *",
                str(body.get("question"), null), str(body.get("answer"), null), str(body.get("category"), null), id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "FAQ not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    @DeleteMapping("/knowledge/faqs/{id}")
    public ResponseEntity<Map<String, Object>> deleteFaq(@PathVariable int id) {
        jdbc.update("DELETE FROM faqs WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/knowledge/unknown-questions")
    public ResponseEntity<List<Map<String, Object>>> getUnknownQuestions() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM unknown_questions ORDER BY created_at DESC"));
    }

    @PostMapping("/knowledge/unknown-questions/{id}/approve")
    public ResponseEntity<Map<String, Object>> approveUnknownQuestion(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM unknown_questions WHERE id = ?", id);
        if (rows.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Question not found"));

        String question = str(body.get("question"), str(rows.get(0).get("question"), ""));
        String answer = str(body.get("answer"), "");
        String category = str(body.get("category"), "General");

        jdbc.update("INSERT INTO faqs (question, answer, category) VALUES (?, ?, ?)", question, answer, category);
        jdbc.update("UPDATE unknown_questions SET status = 'approved' WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── DOCUMENTS ─────────────────────────────────────────────
    @GetMapping("/documents")
    public ResponseEntity<List<Map<String, Object>>> getDocuments() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM chatbot_documents ORDER BY uploaded_at DESC"));
    }

    @DeleteMapping("/documents/{id}")
    public ResponseEntity<Map<String, Object>> deleteDocument(@PathVariable int id) {
        jdbc.update("DELETE FROM chatbot_chunks WHERE document_id = ?", id);
        jdbc.update("DELETE FROM chatbot_documents WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── AI REPORTS ────────────────────────────────────────────
    @GetMapping("/ai-reports")
    public ResponseEntity<List<Map<String, Object>>> getAiReports() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM ai_reports ORDER BY timestamp DESC NULLS LAST, id DESC"));
    }

    @PutMapping("/ai-reports/{id}")
    public ResponseEntity<Map<String, Object>> updateAiReport(
            @PathVariable int id,
            @RequestBody Map<String, Object> body
    ) {
        List<Map<String, Object>> updated = jdbc.queryForList(
                "UPDATE ai_reports SET resolution_status = COALESCE(?, resolution_status), admin_notes = COALESCE(?, admin_notes) WHERE id = ? RETURNING *",
                str(body.get("resolution_status"), str(body.get("status"), null)),
                str(body.get("admin_notes"), null), id
        );
        if (updated.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "AI report not found"));
        return ResponseEntity.ok(updated.get(0));
    }

    // ── UPLOADS & MEDIA LIBRARY ───────────────────────────────
    @PostMapping("/upload-image")
    public ResponseEntity<Map<String, Object>> uploadImage(@RequestBody Map<String, Object> body) {
        String dataBase64 = str(body.get("data_base64"), str(body.get("image"), ""));
        if (dataBase64.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Base64 image data is required"));
        }
        String fileName = str(body.get("file_name"), str(body.get("name"), "image.png"));
        String mimeType = str(body.get("mime_type"), "image/png");
        Map<String, Object> saved = fileStorageService.saveBase64File("img", fileName, mimeType, dataBase64);
        return ResponseEntity.ok(Map.of("success", true, "url", saved.get("storage_url"), "file", saved));
    }

    @GetMapping("/media-library")
    public ResponseEntity<List<Map<String, Object>>> getMediaLibrary() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM media_library ORDER BY created_at DESC"));
    }

    @PostMapping("/media-library/upload")
    public ResponseEntity<Map<String, Object>> uploadToMediaLibrary(@RequestBody Map<String, Object> body) {
        String fileName = str(body.get("file_name"), str(body.get("name"), "media.png"));
        String mimeType = str(body.get("mime_type"), "image/png");
        String dataBase64 = str(body.get("data_base64"), "");
        String url = str(body.get("url"), "");
        int fileSize = 0;

        if (!dataBase64.isBlank()) {
            Map<String, Object> saved = fileStorageService.saveBase64File("media", fileName, mimeType, dataBase64);
            url = String.valueOf(saved.get("storage_url"));
            fileSize = saved.get("file_size") instanceof Number n ? n.intValue() : 0;
        }

        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO media_library (filename, original_name, file_type, mime_type, file_size, storage_url, folder_name) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING *",
                fileName, fileName, fileStorageService.detectFileType(mimeType, fileName),
                mimeType, fileSize, url, str(body.get("category"), "general")
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(inserted.get(0));
    }

    @DeleteMapping("/media-library/{id}")
    public ResponseEntity<Map<String, Object>> deleteMedia(@PathVariable int id) {
        jdbc.update("DELETE FROM media_library WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ── WEB SYNC ──────────────────────────────────────────────
    @GetMapping("/web-sync/logs")
    public ResponseEntity<List<Map<String, Object>>> getWebSyncLogs() {
        return ResponseEntity.ok(jdbc.queryForList("SELECT * FROM website_sync_logs ORDER BY created_at DESC LIMIT 50"));
    }

    @PostMapping("/web-sync/trigger")
    public ResponseEntity<Map<String, Object>> triggerWebSync(@RequestBody(required = false) Map<String, Object> body) {
        String url = body != null ? str(body.get("url"), "https://saranathan.ac.in/index.php") : "https://saranathan.ac.in/index.php";
        String text = scraperService.fetchWebsiteContent(url);
        List<Map<String, Object>> inserted = jdbc.queryForList(
                "INSERT INTO website_sync_logs (source_url, content_type, scraped_content, status) VALUES (?, 'webpage', ?, 'pending') RETURNING *",
                url, text.length() > 1200 ? text.substring(0, 1200) : text
        );
        return ResponseEntity.ok(Map.of("success", true, "log", inserted.get(0)));
    }

    @PostMapping("/web-sync/approve/{id}")
    public ResponseEntity<Map<String, Object>> approveWebSync(@PathVariable int id) {
        jdbc.update("UPDATE website_sync_logs SET status = 'approved' WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/web-sync/reject/{id}")
    public ResponseEntity<Map<String, Object>> rejectWebSync(@PathVariable int id) {
        jdbc.update("UPDATE website_sync_logs SET status = 'rejected' WHERE id = ?", id);
        return ResponseEntity.ok(Map.of("success", true));
    }

    private static String str(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }
}
