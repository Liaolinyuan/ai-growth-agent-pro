package cn.example.growthagent.dto;

import jakarta.validation.constraints.NotBlank;

public record ChatRequest(
        Long conversationId,
        @NotBlank(message = "消息不能为空") String message,
        boolean useKnowledge
) {}
