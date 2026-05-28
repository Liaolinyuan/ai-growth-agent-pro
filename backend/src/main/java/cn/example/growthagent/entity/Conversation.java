package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record Conversation(
        Long id,
        Long userId,
        String title,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
