package cn.example.growthagent.entity;

import java.time.LocalDateTime;

public record AuditLog(
        Long id,
        Long userId,
        String username,
        String action,
        String targetType,
        Long targetId,
        String detail,
        String ipAddress,
        LocalDateTime createdAt
) {
}
