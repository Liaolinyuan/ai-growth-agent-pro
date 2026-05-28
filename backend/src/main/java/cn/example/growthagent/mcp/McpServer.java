package cn.example.growthagent.mcp;

import cn.example.growthagent.tool.AgentTool;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 本地 MCP Server：简化 HTTP JSON-RPC 风格实现
 * 支持 tools/list 和 tools/call
 */
@Component
public class McpServer {

    private final Map<String, AgentTool> tools;
    private final ObjectMapper mapper;

    public McpServer(List<AgentTool> toolList, ObjectMapper mapper) {
        this.tools = toolList.stream().collect(Collectors.toMap(AgentTool::name, t -> t));
        this.mapper = mapper;
    }

    /**
     * 处理 JSON-RPC 请求
     */
    public ObjectNode handleRequest(JsonNode request) {
        ObjectNode response = mapper.createObjectNode();
        String id = request.has("id") ? request.get("id").asText() : null;
        String method = request.path("method").asText("");
        JsonNode params = request.path("params");

        response.put("jsonrpc", "2.0");
        if (id != null) response.put("id", id);

        try {
            switch (method) {
                case "tools/list" -> response.set("result", handleToolsList());
                case "tools/call" -> response.set("result", handleToolsCall(params));
                default -> response.set("error", errorNode(-32601, "Method not found: " + method));
            }
        } catch (Exception e) {
            response.set("error", errorNode(-32000, e.getMessage()));
        }

        return response;
    }

    private ObjectNode handleToolsList() {
        ObjectNode result = mapper.createObjectNode();
        ArrayNode toolsArray = result.putArray("tools");
        for (AgentTool tool : tools.values()) {
            ObjectNode toolNode = toolsArray.addObject();
            toolNode.put("name", tool.name());
            toolNode.put("description", tool.description());
            toolNode.set("inputSchema", mapper.valueToTree(tool.inputSchema()));
        }
        return result;
    }

    private ObjectNode handleToolsCall(JsonNode params) {
        String toolName = params.path("name").asText("");
        JsonNode argumentsNode = params.path("arguments");

        AgentTool tool = tools.get(toolName);
        if (tool == null) {
            throw new RuntimeException("Tool not found: " + toolName);
        }

        Map<String, Object> arguments = mapper.convertValue(argumentsNode, new TypeReference<>() {});
        var result = tool.execute(arguments);
        ObjectNode response = mapper.createObjectNode();
        ArrayNode content = response.putArray("content");
        ObjectNode textContent = content.addObject();
        textContent.put("type", "text");
        textContent.put("text", result.success() ? result.output() : "Error: " + result.error());
        response.put("isError", !result.success());
        return response;
    }

    private ObjectNode errorNode(int code, String message) {
        ObjectNode error = mapper.createObjectNode();
        error.put("code", code);
        error.put("message", message);
        return error;
    }
}
