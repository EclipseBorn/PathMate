package edu.saranathan.pathmate.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    @Value("${pathmate.gemini.api-key:}")
    private String apiKey;

    @Value("${pathmate.gemini.model:gemini-2.0-flash}")
    private String modelName;

    public GeminiService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().build();
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String generateContent(String prompt) {
        if (!isConfigured()) {
            return null;
        }
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                    + modelName + ":generateContent?key=" + apiKey;

            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of(
                            "parts", List.of(Map.of("text", prompt))
                    ))
            );

            String raw = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(raw);
            return root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText(null);
        } catch (Exception e) {
            log.warn("[GeminiService] API call failed: {}", e.getMessage());
            return null;
        }
    }

    public List<String> mapTextToInterests(String text, List<String> availableInterests) {
        if (text == null || text.isBlank()) return List.of();
        if (isConfigured()) {
            String prompt = "You are a student interest mapper. Given student text: \"" + text
                    + "\" and available interests: " + availableInterests
                    + ". Return ONLY a JSON array of matching interest strings.";
            String res = generateContent(prompt);
            if (res != null) {
                try {
                    String clean = stripMarkdownJson(res);
                    return objectMapper.readValue(clean, new TypeReference<>() {});
                } catch (Exception ignored) {
                }
            }
        }
        String lower = text.toLowerCase();
        return availableInterests.stream()
                .filter(i -> lower.contains(i.toLowerCase()))
                .limit(5)
                .toList();
    }

    public String answerGroundedQuestion(String userQuery, String sqlContext) {
        String prompt = """
                You are PathMate AI, the official helpful assistant for Saranathan College of Engineering (SCE), Trichy.
                Answer the student's question accurately using ONLY the verified campus context below.
                If the context doesn't cover it, say so politely and suggest checking with the SCE Admin Office.
                
                VERIFIED CAMPUS CONTEXT:
                %s
                
                STUDENT QUESTION:
                %s
                """.formatted(sqlContext == null ? "" : sqlContext, userQuery);

        String ans = generateContent(prompt);
        if (ans != null && !ans.isBlank()) return ans;

        if (sqlContext != null && !sqlContext.isBlank()) {
            return "Based on verified Saranathan College of Engineering records:\n\n"
                    + (sqlContext.length() > 800 ? sqlContext.substring(0, 800) + "..." : sqlContext);
        }
        return "I'm currently operating in offline knowledge mode. Please check the Campus Notices, Study Hub, or Contact Admin sections for the latest verified information.";
    }

    public String generateWebsiteSummary(String userQuery, String websiteText) {
        String prompt = """
                You are PathMate AI for Saranathan College of Engineering (SCE).
                Using the official college webpage text below, give a concise, accurate answer to the student's question.
                
                WEBPAGE CONTENT:
                %s
                
                QUESTION: %s
                """.formatted(websiteText, userQuery);

        String ans = generateContent(prompt);
        if (ans != null && !ans.isBlank()) return ans;
        return websiteText;
    }

    public String translateText(String text, String targetLanguage) {
        if (text == null || text.isBlank()) return "";
        if (!isConfigured()) return text;
        String prompt = "Translate the following text accurately into " + targetLanguage
                + ". Return ONLY the translated text without explanations:\n\n" + text;
        String res = generateContent(prompt);
        return (res != null && !res.isBlank()) ? res.trim() : text;
    }

    public Map<String, Object> parseNavigationQuery(String query, List<String> availableNames) {
        if (isConfigured()) {
            String prompt = """
                    Extract origin and destination campus locations from: "%s"
                    Available campus locations: %s
                    Return ONLY JSON: {"origin": "...", "destination": "...", "intent": "navigate"}
                    """.formatted(query, availableNames);
            String res = generateContent(prompt);
            if (res != null) {
                try {
                    return objectMapper.readValue(stripMarkdownJson(res), new TypeReference<>() {});
                } catch (Exception ignored) {
                }
            }
        }
        String qLower = query == null ? "" : query.toLowerCase();
        String matchedDest = availableNames.stream()
                .filter(n -> qLower.contains(n.toLowerCase()))
                .findFirst()
                .orElse(availableNames.isEmpty() ? "Main Gate" : availableNames.get(0));
        return Map.of(
                "origin", "Main Gate",
                "destination", matchedDest,
                "intent", "navigate"
        );
    }

    public String generateDigest(List<Map<String, Object>> events, List<Map<String, Object>> clubs) {
        String prompt = "Create a short, upbeat weekly campus digest for SCE freshers summarizing these events ("
                + events.size() + ") and active clubs (" + clubs.size() + ").";
        String res = generateContent(prompt);
        if (res != null && !res.isBlank()) return res;
        return "This week at SCE: " + events.size() + " upcoming campus events and " + clubs.size()
                + " active student clubs are ready for you to explore!";
    }

    public Map<String, Object> extractEventPosterDetails(String imageUrl) {
        if (isConfigured() && imageUrl != null && !imageUrl.isBlank()) {
            String prompt = "Given an event poster image URL: " + imageUrl
                    + ". Return JSON with keys title, description, date_text, venue, organizer.";
            String res = generateContent(prompt);
            if (res != null) {
                try {
                    return objectMapper.readValue(stripMarkdownJson(res), new TypeReference<>() {});
                } catch (Exception ignored) {
                }
            }
        }
        return Map.of(
                "title", "",
                "description", "",
                "venue", "SCE Auditorium",
                "organizer", "SCE Student Council"
        );
    }

    private String stripMarkdownJson(String text) {
        String s = text.trim();
        if (s.startsWith("```")) {
            s = s.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```$", "");
        }
        return s.trim();
    }
}
