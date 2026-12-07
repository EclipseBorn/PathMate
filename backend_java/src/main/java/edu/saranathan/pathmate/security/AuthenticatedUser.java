package edu.saranathan.pathmate.security;

public record AuthenticatedUser(
        String id,
        String userId,
        String email,
        String username,
        String role,
        String status,
        String department,
        String fullName
) {
    public boolean isAdmin() {
        if (role == null) return false;
        String r = role.toLowerCase();
        return r.equals("admin") || r.equals("super_admin") || r.equals("moderator") || r.equals("staff");
    }
}
