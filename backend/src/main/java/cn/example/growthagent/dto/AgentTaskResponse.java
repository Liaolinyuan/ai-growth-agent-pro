package cn.example.growthagent.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AgentTaskResponse(
        Long taskId,
        String status,
        String summary,
        String report,
        String errorMessage,
        List<AgentStepResponse> steps,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
