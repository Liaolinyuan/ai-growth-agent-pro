package cn.example.growthagent.tool;

import cn.example.growthagent.gateway.AiGateway;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 任务规划工具：结合目标、背景、deadline 输出分阶段计划
 */
@Component
public class TaskPlannerTool implements AgentTool {

    private final AiGateway aiGateway;

    public TaskPlannerTool(AiGateway aiGateway) {
        this.aiGateway = aiGateway;
    }

    @Override
    public String name() {
        return "task_planner";
    }

    @Override
    public String description() {
        return "根据目标、背景和截止日期生成分阶段学习/求职计划";
    }

    @Override
    public Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "goal", Map.of("type", "string", "description", "用户的目标"),
                        "background", Map.of("type", "string", "description", "用户的背景信息"),
                        "deadline", Map.of("type", "string", "description", "截止日期")
                ),
                "required", new String[]{"goal"}
        );
    }

    @Override
    public ToolResult execute(String input) {
        try {
            String prompt = """
                    请根据以下信息，生成一个详细的分阶段执行计划：

                    %s

                    要求：
                    1. 分为明确的阶段（第1周、第2周、第1个月等）
                    2. 每个阶段有具体的目标和可执行的任务
                    3. 标注优先级（高/中/低）
                    4. 包含里程碑检查点
                    5. 使用 Markdown 格式输出
                    """.formatted(input);

            String plan = aiGateway.chat("你是一个专业的学习和求职规划师", prompt);
            return ToolResult.ok(plan);
        } catch (Exception e) {
            return ToolResult.fail("任务规划失败: " + e.getMessage());
        }
    }
}
