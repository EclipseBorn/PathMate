package edu.saranathan.pathmate.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

public final class AuthUtils {

    private AuthUtils() {}

    public static AuthenticatedUser getCurrentUserOrNull(HttpServletRequest request) {
        if (request != null && request.getAttribute("authUser") instanceof AuthenticatedUser u) {
            return u;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser u) {
            return u;
        }
        return null;
    }

    public static AuthenticatedUser requireUser(HttpServletRequest request) {
        AuthenticatedUser user = getCurrentUserOrNull(request);
        if (user == null || user.id() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Authentication required. Please log in to access this resource.");
        }
        return user;
    }

    public static int parseUserIdInt(AuthenticatedUser user) {
        try {
            return Integer.parseInt(user.id());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid user ID in token");
        }
    }

    public static String extractIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return request.getRemoteAddr();
    }
}
