package cn.example.growthagent.dto;

public record KnowledgeSearchResult(
        Long documentId,
        String title,
        int chunkNo,
        String content,
        double score
) {}
