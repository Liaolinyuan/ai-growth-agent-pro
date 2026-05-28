package cn.example.growthagent.dto;

import java.time.LocalDateTime;

public record UserInfo(
        Long id,
        String username,
        String displayName,
        String role,
        LocalDateTime createdAt
) {}
