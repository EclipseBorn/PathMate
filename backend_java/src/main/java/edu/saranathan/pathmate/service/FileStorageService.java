package edu.saranathan.pathmate.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

@Service
public class FileStorageService {

    @Value("${pathmate.uploads.dir:uploads}")
    private String uploadsDir;

    public String detectFileType(String mimeType, String filename) {
        String ext = filename != null && filename.contains(".")
                ? filename.substring(filename.lastIndexOf('.') + 1).toLowerCase()
                : "";
        String mime = mimeType != null ? mimeType.toLowerCase() : "";

        if (mime.startsWith("image/") || ext.matches("png|jpg|jpeg|webp|gif|svg")) return "image";
        if ("application/pdf".equals(mime) || "pdf".equals(ext)) return "pdf";
        if (ext.matches("doc|docx|ppt|pptx|xls|xlsx|txt") || mime.contains("word") || mime.contains("presentation")) {
            return "document";
        }
        return "generic";
    }

    public Map<String, Object> saveBase64File(String prefix, String originalName, String mimeType, String dataBase64) {
        try {
            Path dir = Path.of(uploadsDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);

            String safeOriginal = (originalName == null || originalName.isBlank()) ? "upload.bin" : originalName;
            String ext = safeOriginal.contains(".")
                    ? safeOriginal.substring(safeOriginal.lastIndexOf('.') + 1).replaceAll("[^a-zA-Z0-9]", "")
                    : "bin";
            String fileName = prefix + "_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6) + "." + ext;

            String cleanB64 = dataBase64.replaceFirst("^data:[^;]+;base64,", "");
            byte[] bytes = Base64.getDecoder().decode(cleanB64);
            Files.write(dir.resolve(fileName), bytes);

            String resolvedMime = (mimeType != null && !mimeType.isBlank()) ? mimeType : "application/octet-stream";
            return Map.of(
                    "file_name", fileName,
                    "original_name", safeOriginal,
                    "file_type", detectFileType(resolvedMime, safeOriginal),
                    "mime_type", resolvedMime,
                    "file_size", bytes.length,
                    "storage_url", "/uploads/" + fileName
            );
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store uploaded file: " + e.getMessage(), e);
        }
    }
}
