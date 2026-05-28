package cn.example.growthagent.dto;

import jakarta.validation.constraints.NotBlank;

public record AiProviderRequest(
        @NotBlank(message = "提供商名称不能为空") String name,
        @NotBlank(message = "提供商类型不能为空") String providerType,
        @NotBlank(message = "Base URL 不能为空") String baseUrl,
        String apiKey,
        @NotBlank(message = "聊天模型不能为空") String chatModel,
        String embeddingModel,
        Integer embeddingDimensions,
        Double temperature,
        Integer timeoutSeconds
) {
}
