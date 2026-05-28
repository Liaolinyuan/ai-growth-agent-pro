package cn.example.growthagent.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * 远程 MCP HTTP Client：调用外部 MCP endpoint
 */
@Component
public class McpClient {

    private static final Logger log = LoggerFactory.getLogger(McpClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper mapper;

    public McpClient(ObjectMapper mapper) {
        this.mapper = mapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    /**
     * 调用远程 MCP 工具
     */
    public JsonNode callRemoteTool(String endpoint, String toolName, String input) {
        try {
            ObjectNode request = mapper.createObjectNode();
            request.put("jsonrpc", "2.0");
            request.put("id", "1");
            request.put("method", "tools/call");
            ObjectNode params = request.putObject("params");
            params.put("name", toolName);
            ObjectNode arguments = params.putObject("arguments");
            arguments.put("input", input);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(request)))
                    .timeout(Duration.ofSeconds(30))
                    .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            return mapper.readTree(response.body());
        } catch (Exception e) {
            log.error("Remote MCP call failed: endpoint={}, tool={}", endpoint, toolName, e);
            ObjectNode error = mapper.createObjectNode();
            error.put("error", "远程 MCP 调用失败: " + e.getMessage());
            return error;
        }
    }
}
