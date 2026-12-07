package edu.saranathan.pathmate.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Component
public class RateLimitingFilter extends OncePerRequestFilter {

    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Deque<Long>> buckets = new ConcurrentHashMap<>();

    public RateLimitingFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (!"POST".equalsIgnoreCase(method)) {
            filterChain.doFilter(request, response);
            return;
        }

        Rule rule = matchRule(path);
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = extractClientIp(request);
        String key = rule.bucketName + ":" + clientIp;
        long now = System.currentTimeMillis();

        Deque<Long> timestamps = buckets.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > rule.windowMs) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= rule.maxRequests) {
                response.setStatus(429);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getWriter(), Map.of(
                        "success", false,
                        "error", rule.errorMessage
                ));
                return;
            }
            timestamps.addLast(now);
        }

        filterChain.doFilter(request, response);
    }

    private Rule matchRule(String path) {
        if ("/auth/login".equals(path) || "/api/admin/auth/login".equals(path)) {
            return new Rule("login", 5, 15 * 60_000L,
                    "Too many login attempts from this IP. Please try again after 15 minutes.");
        }
        if (path.startsWith("/auth/register")) {
            return new Rule("register", 5, 60 * 60_000L,
                    "Too many registration attempts. Please try again after 1 hour.");
        }
        if ("/api/chat".equals(path)) {
            return new Rule("chat", 30, 60_000L,
                    "Too many queries. Please wait a moment before sending more messages.");
        }
        return null;
    }

    private String extractClientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private record Rule(String bucketName, int maxRequests, long windowMs, String errorMessage) {}
}
