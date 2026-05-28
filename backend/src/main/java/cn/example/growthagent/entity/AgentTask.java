package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record AgentTask(
        Long id,
        Long userId,
        String goal,
        String background,
        String deadline,
        boolean useKnowledge,
        String outputLanguage,
        String status,
        String summary,
        String report,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
