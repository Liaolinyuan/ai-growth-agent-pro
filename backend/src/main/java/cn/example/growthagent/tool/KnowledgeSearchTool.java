package cn.example.growthagent.tool;

import cn.example.growthagent.dto.KnowledgeSearchResult;
import cn.example.growthagent.service.KnowledgeService;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 知识库搜索工具
 */
@Component
public class KnowledgeSearchTool implements AgentTool {

    private final KnowledgeService knowledgeService;

    public KnowledgeSearchTool(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @Override
    public String name() {
        return "knowledge_search";
    }

    @Override
    public String description() {
        return "搜索知识库中与查询相关的文档内容";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "userId", Map.of("type", "integer", "description", "用户ID"),
                        "query", Map.of("type", "string", "description", "搜索关键词")
                ),
                "required", new String[]{"userId", "query"}
        );
    }

    @Override
    public ToolResult execute(String input) {
        try {
            // input 格式: "userId:query"
            String[] parts = input.split(":", 2);
            Long userId = Long.parseLong(parts[0]);
            String query = parts.length > 1 ? parts[1] : input;

            List<KnowledgeSearchResult> results = knowledgeService.search(userId, query, false);
            if (results.isEmpty()) {
                return ToolResult.ok("未找到相关知识库内容");
            }

            StringBuilder sb = new StringBuilder();
            for (KnowledgeSearchResult r : results) {
                sb.append("【%s - 片段 #%d, 相关度: %.2f】\n%s\n\n".formatted(r.title(), r.chunkNo(), r.score(), r.content()));
            }
            return ToolResult.ok(sb.toString());
        } catch (Exception e) {
            return ToolResult.fail("知识库搜索失败: " + e.getMessage());
        }
    }

    @Override
    public ToolResult execute(Map<String, Object> arguments) {
        try {
            Object userIdValue = arguments.get("userId");
            Object queryValue = arguments.get("query");
            if (userIdValue == null || queryValue == null) {
                return ToolResult.fail("知识库搜索需要 userId 和 query 参数");
            }

            Long userId = userIdValue instanceof Number number
                    ? number.longValue()
                    : Long.parseLong(String.valueOf(userIdValue));
            String query = String.valueOf(queryValue);

            List<KnowledgeSearchResult> results = knowledgeService.search(userId, query, false);
            if (results.isEmpty()) {
                return ToolResult.ok("未找到相关知识库内容");
            }

            StringBuilder sb = new StringBuilder();
            for (KnowledgeSearchResult r : results) {
                sb.append("【%s - 片段 #%d, 相关度: %.2f】\n%s\n\n".formatted(r.title(), r.chunkNo(), r.score(), r.content()));
            }
            return ToolResult.ok(sb.toString());
        } catch (Exception e) {
            return ToolResult.fail("知识库搜索失败: " + e.getMessage());
        }
    }
}
