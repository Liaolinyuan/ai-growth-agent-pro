package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record KnowledgeChunk(
        Long id,
        Long documentId,
        Long userId,
        int chunkNo,
        String content,
        float[] embedding,
        LocalDateTime createdAt
) {}
