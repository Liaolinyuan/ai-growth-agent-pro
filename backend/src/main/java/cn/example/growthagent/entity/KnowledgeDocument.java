package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record KnowledgeDocument(
        Long id,
        Long userId,
        String title,
        String sourceType,
        String fileName,
        String content,
        int chunkCount,
        String filePath,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
