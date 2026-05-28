package cn.example.growthagent.dto;

import cn.example.growthagent.entity.AiProvider;

import java.time.LocalDateTime;

public record AiProviderResponse(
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
) {

    private static final String MASKED_API_KEY = "********";

    public static AiProviderResponse from(AiProvider provider) {
        return new AiProviderResponse(
                provider.id(),
                provider.name(),
                provider.providerType(),
                provider.baseUrl(),
                provider.apiKey() == null || provider.apiKey().isBlank() ? "" : MASKED_API_KEY,
                provider.chatModel(),
                provider.embeddingModel(),
                provider.embeddingDimensions(),
                provider.temperature(),
                provider.timeoutSeconds(),
                provider.isActive(),
                provider.createdAt(),
                provider.updatedAt()
        );
    }
}
