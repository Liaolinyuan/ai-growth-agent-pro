package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record ConversationMessage(
        Long id,
        Long conversationId,
        String role,
        String content,
        LocalDateTime createdAt
) {}
