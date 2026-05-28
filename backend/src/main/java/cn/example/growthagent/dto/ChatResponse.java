package cn.example.growthagent.dto;

import java.time.LocalDateTime;

public record ChatResponse(
        Long conversationId,
        String answer,
        LocalDateTime createdAt
) {}
