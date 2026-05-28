package cn.example.growthagent.tool;

import java.util.Map;

/**
 * Agent 工具接口
 */
public interface AgentTool {

    String name();

    String description();

    ToolResult execute(String input);

    default ToolResult execute(Map<String, Object> arguments) {
        Object input = arguments.get("input");
        if (input != null) {
            return execute(String.valueOf(input));
        }
        return execute(arguments.toString());
    }

    /**
     * 返回工具的 JSON Schema 描述，默认为单个 input 字符串参数
     */
    default Map<String, Object> inputSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "input", Map.of("type", "string", "description", "工具输入参数")
                ),
                "required", new String[]{"input"}
        );
    }
}
