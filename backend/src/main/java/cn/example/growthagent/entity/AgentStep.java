package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record AgentStep(
        Long id,
        Long taskId,
        int stepNo,
        String thought,
        String action,
        String actionInput,
        String observation,
        LocalDateTime createdAt
) {}
