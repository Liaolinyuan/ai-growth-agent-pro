package cn.example.growthagent.dto;

import java.time.LocalDateTime;

public record AgentStepResponse(
        int stepNo,
        String thought,
        String action,
        String actionInput,
        String observation,
        LocalDateTime createdAt
) {}
