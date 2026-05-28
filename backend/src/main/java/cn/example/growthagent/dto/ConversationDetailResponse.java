package cn.example.growthagent.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ConversationDetailResponse(Long id, String title, List<MessageResponse> messages, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public record MessageResponse(Long id, String role, String content, LocalDateTime createdAt) {
    }
}
