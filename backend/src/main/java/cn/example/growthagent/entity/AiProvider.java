package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record AiProvider(
        Long id,
        String name,
        String providerType,
        String baseUrl,
        String apiKey,
        String chatModel,
        String embeddingModel,
        int embeddingDimensions,
        double temperature,
        int timeoutSeconds,
        boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
