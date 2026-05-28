package cn.example.growthagent.dto;

import java.time.LocalDateTime;

public record KnowledgeDocResponse(
        Long id,
        Long userId,
        String title,
        String sourceType,
        String fileName,
        int chunkCount,
        LocalDateTime createdAt
) {}
