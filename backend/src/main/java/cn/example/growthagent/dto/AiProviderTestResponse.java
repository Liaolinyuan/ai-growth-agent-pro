package cn.example.growthagent.dto;

public record AiProviderTestResponse(
        boolean success,
        String message,
        String provider,
        String model,
        long elapsedMs
) {
}
