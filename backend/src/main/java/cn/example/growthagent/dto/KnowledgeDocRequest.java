package cn.example.growthagent.dto;

import jakarta.validation.constraints.NotBlank;

public record KnowledgeDocRequest(
        @NotBlank(message = "标题不能为空") String title,
        @NotBlank(message = "内容不能为空") String content
) {}
