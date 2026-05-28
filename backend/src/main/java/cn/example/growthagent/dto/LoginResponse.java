package cn.example.growthagent.dto;

public record LoginResponse(
        Long userId,
        String username,
        String displayName,
        String role,
        String token
) {
    public LoginResponse(Long userId, String username, String displayName, String role, String token) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.role = role;
        this.token = token; // JWT token
    }
}
