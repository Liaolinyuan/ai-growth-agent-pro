package cn.example.growthagent.controller;

import cn.example.growthagent.mcp.McpClient;
import cn.example.growthagent.mcp.McpServer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mcp")
public class McpController {

    private final McpServer mcpServer;
    private final McpClient mcpClient;

    public McpController(McpServer mcpServer, McpClient mcpClient) {
        this.mcpServer = mcpServer;
        this.mcpClient = mcpClient;
    }

    /**
     * 本地 MCP Server 端点
     */
    @PostMapping
    public ObjectNode handle(@RequestBody JsonNode request) {
        return mcpServer.handleRequest(request);
    }

    /**
     * 远程 MCP Client 调用
     */
    @PostMapping("/client/call")
    public JsonNode clientCall(@RequestBody McpClientCallRequest request) {
        return mcpClient.callRemoteTool(request.endpoint(), request.toolName(), request.input());
    }

    public record McpClientCallRequest(String endpoint, String toolName, String input) {}
}
