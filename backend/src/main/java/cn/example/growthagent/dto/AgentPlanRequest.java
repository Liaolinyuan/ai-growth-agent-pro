package cn.example.growthagent.dto;

import jakarta.validation.constraints.NotBlank;

public record AgentPlanRequest(
        @NotBlank(message = "目标不能为空") String goal,
        String background,
        String deadline,
        boolean useKnowledge,
        String outputLanguage
) {}
