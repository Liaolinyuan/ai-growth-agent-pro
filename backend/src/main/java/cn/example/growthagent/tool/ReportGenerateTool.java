package cn.example.growthagent.tool;

import cn.example.growthagent.gateway.AiGateway;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 报告生成工具：输出结构化 Markdown 报告
 */
@Component
public class ReportGenerateTool implements AgentTool {

    private final AiGateway aiGateway;

    public ReportGenerateTool(AiGateway aiGateway) {
        this.aiGateway = aiGateway;
    }

    @Override
    public String name() {
        return "report_generate";
    }

    @Override
    public String description() {
        return "根据分析结果和计划生成结构化的 Markdown 报告";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "analysis", Map.of("type", "string", "description", "目标分析结果"),
                        "plan", Map.of("type", "string", "description", "执行计划内容"),
                        "goal", Map.of("type", "string", "description", "用户目标")
                ),
                "required", new String[]{"analysis", "plan"}
        );
    }

    @Override
    public ToolResult execute(String input) {
        try {
            String prompt = """
                    请根据以下分析和计划内容，生成一份完整的 Markdown 报告：

                    %s

                    报告结构要求：
                    1. 概述（目标和背景）
                    2. 现状分析
                    3. 分阶段执行计划
                    4. 学习资源推荐
                    5. 风险与注意事项
                    6. 总结与下一步行动

                    使用中文，Markdown 格式。
                    """.formatted(input);

            String report = aiGateway.chat("你是一个专业的报告撰写专家", prompt);
            return ToolResult.ok(report);
        } catch (Exception e) {
            return ToolResult.fail("报告生成失败: " + e.getMessage());
        }
    }
}
