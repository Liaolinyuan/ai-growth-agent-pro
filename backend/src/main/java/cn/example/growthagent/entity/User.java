package cn.example.growthagent.entity;

import java.time.LocalDateTime;

/**
 * 用户实体
 */
public record User(
        Long id,
        String username,
        String displayName,
        String role,
        String token,
        String passwordHash,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
