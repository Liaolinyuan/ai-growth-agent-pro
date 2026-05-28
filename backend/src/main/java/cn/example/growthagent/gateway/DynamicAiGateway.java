package cn.example.growthagent.gateway;

import cn.example.growthagent.entity.AiProvider;
import cn.example.growthagent.service.AiProviderService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 动态 AI 聊天网关：运行时从数据库读取当前激活的提供商配置
 */
@Component
public class DynamicAiGateway implements AiGateway {

    private static final Logger log = LoggerFactory.getLogger(DynamicAiGateway.class);

    private final AiProviderService providerService;
    private final ObjectMapper mapper;
    private final Map<String, HttpClient> clientCache = new ConcurrentHashMap<>();

    public DynamicAiGateway(AiProviderService providerService, ObjectMapper mapper) {
        this.providerService = providerService;
        this.mapper = mapper;
    }

    @Override
    public String chat(String systemPrompt, String userMessage) {
        return chat(systemPrompt, List.of(new ChatMessage("user", userMessage)));
    }

    @Override
    public String chat(String systemPrompt, List<ChatMessage> messages) {
        AiProvider provider = providerService.getActive();

        if ("mock".equals(provider.providerType())) {
            return mockChat(messages);
        }

        if (isAnthropicCompatible(provider)) {
            return anthropicChat(provider, systemPrompt, messages);
        }

        try {
            ObjectNode body = buildRequestBody(provider, systemPrompt, messages, false);
            String url = provider.baseUrl().replaceAll("/$", "") + "/chat/completions";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + provider.apiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .timeout(Duration.ofSeconds(provider.timeoutSeconds()))
                    .build();

            HttpResponse<String> response = getClient(provider).send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.error("AI API error [{}]: status={}, body={}", provider.name(), response.statusCode(), response.body());
                return "AI 服务调用失败，状态码: " + response.statusCode();
            }

            JsonNode root = mapper.readTree(response.body());
            return root.path("choices").path(0).path("message").path("content").asText("无回复");
        } catch (Exception e) {
            log.error("AI API call failed [{}]", provider.name(), e);
            return "AI 服务调用异常: " + e.getMessage();
        }
    }

    @Override
    public String chatStream(String systemPrompt, List<ChatMessage> messages, Consumer<String> onChunk) {
        AiProvider provider = providerService.getActive();

        if ("mock".equals(provider.providerType())) {
            String result = mockChat(messages);
            onChunk.accept(result);
            return result;
        }

        if (isAnthropicCompatible(provider)) {
            return anthropicChatStream(provider, systemPrompt, messages, onChunk);
        }

        try {
            ObjectNode body = buildRequestBody(provider, systemPrompt, messages, true);
            String url = provider.baseUrl().replaceAll("/$", "") + "/chat/completions";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + provider.apiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .timeout(Duration.ofSeconds(provider.timeoutSeconds() * 2L))
                    .build();

            StringBuilder fullResponse = new StringBuilder();
            HttpResponse<java.io.InputStream> response = getClient(provider).send(request, HttpResponse.BodyHandlers.ofInputStream());

            if (response.statusCode() != 200) {
                String errorBody = new String(response.body().readAllBytes());
                log.error("AI streaming API error [{}]: status={}, body={}", provider.name(), response.statusCode(), errorBody);
                return "AI 服务调用失败，状态码: " + response.statusCode();
            }

            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(response.body()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ") && !line.contains("[DONE]")) {
                        String json = line.substring(6);
                        try {
                            JsonNode node = mapper.readTree(json);
                            String delta = node.path("choices").path(0).path("delta").path("content").asText("");
                            if (!delta.isEmpty()) {
                                fullResponse.append(delta);
                                onChunk.accept(delta);
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }
            }

            return fullResponse.isEmpty() ? "无回复" : fullResponse.toString();
        } catch (Exception e) {
            log.error("AI streaming API call failed [{}]", provider.name(), e);
            return "AI 服务调用异常: " + e.getMessage();
        }
    }

    private String anthropicChat(AiProvider provider, String systemPrompt, List<ChatMessage> messages) {
        try {
            ObjectNode body = buildAnthropicRequestBody(provider, systemPrompt, messages, false);
            HttpRequest request = buildAnthropicRequest(provider, body, Duration.ofSeconds(provider.timeoutSeconds()));

            HttpResponse<String> response = getClient(provider).send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.error("Anthropic API error [{}]: status={}, body={}", provider.name(), response.statusCode(), response.body());
                return "AI 服务调用失败，状态码: " + response.statusCode();
            }

            JsonNode root = mapper.readTree(response.body());
            StringBuilder result = new StringBuilder();
            for (JsonNode content : root.path("content")) {
                if ("text".equals(content.path("type").asText())) {
                    result.append(content.path("text").asText());
                }
            }
            return result.isEmpty() ? "无回复" : result.toString();
        } catch (Exception e) {
            log.error("Anthropic API call failed [{}]", provider.name(), e);
            return "AI 服务调用异常: " + e.getMessage();
        }
    }

    private String anthropicChatStream(String systemPrompt, List<ChatMessage> messages,
                                       Consumer<String> onChunk) {
        AiProvider provider = providerService.getActive();
        return anthropicChatStream(provider, systemPrompt, messages, onChunk);
    }

    private String anthropicChatStream(AiProvider provider, String systemPrompt, List<ChatMessage> messages,
                                       Consumer<String> onChunk) {
        try {
            ObjectNode body = buildAnthropicRequestBody(provider, systemPrompt, messages, true);
            HttpRequest request = buildAnthropicRequest(provider, body, Duration.ofSeconds(provider.timeoutSeconds() * 2L));

            StringBuilder fullResponse = new StringBuilder();
            HttpResponse<java.io.InputStream> response = getClient(provider).send(request, HttpResponse.BodyHandlers.ofInputStream());

            if (response.statusCode() != 200) {
                String errorBody = new String(response.body().readAllBytes());
                log.error("Anthropic streaming API error [{}]: status={}, body={}", provider.name(), response.statusCode(), errorBody);
                return "AI 服务调用失败，状态码: " + response.statusCode();
            }

            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(response.body()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        String json = line.substring(6);
                        try {
                            JsonNode node = mapper.readTree(json);
                            String delta = node.path("delta").path("text").asText("");
                            if (!delta.isEmpty()) {
                                fullResponse.append(delta);
                                onChunk.accept(delta);
                            }
                        } catch (Exception ignored) {
                        }
                    }
                }
            }

            return fullResponse.isEmpty() ? "无回复" : fullResponse.toString();
        } catch (Exception e) {
            log.error("Anthropic streaming API call failed [{}]", provider.name(), e);
            return "AI 服务调用异常: " + e.getMessage();
        }
    }

    private HttpRequest buildAnthropicRequest(AiProvider provider, ObjectNode body, Duration timeout) throws Exception {
        String url = provider.baseUrl().replaceAll("/$", "") + "/v1/messages";
        return HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("x-api-key", provider.apiKey())
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .timeout(timeout)
                .build();
    }

    private ObjectNode buildRequestBody(AiProvider provider, String systemPrompt,
                                          List<ChatMessage> messages, boolean stream) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", provider.chatModel());
        body.put("temperature", provider.temperature());
        if (stream) body.put("stream", true);

        ArrayNode msgArray = body.putArray("messages");
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            ObjectNode sys = msgArray.addObject();
            sys.put("role", "system");
            sys.put("content", systemPrompt);
        }
        for (ChatMessage msg : messages) {
            ObjectNode m = msgArray.addObject();
            m.put("role", msg.role());
            m.put("content", msg.content());
        }
        return body;
    }

    private ObjectNode buildAnthropicRequestBody(AiProvider provider, String systemPrompt,
                                                 List<ChatMessage> messages, boolean stream) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", provider.chatModel());
        body.put("max_tokens", 4096);
        body.put("temperature", provider.temperature());
        if (stream) body.put("stream", true);
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            body.put("system", systemPrompt);
        }

        ArrayNode msgArray = body.putArray("messages");
        for (ChatMessage msg : messages) {
            if (!"user".equals(msg.role()) && !"assistant".equals(msg.role())) {
                continue;
            }
            ObjectNode m = msgArray.addObject();
            m.put("role", msg.role());
            m.put("content", msg.content());
        }
        return body;
    }

    private boolean isAnthropicCompatible(AiProvider provider) {
        String providerType = provider.providerType() == null ? "" : provider.providerType().toLowerCase();
        String baseUrl = provider.baseUrl() == null ? "" : provider.baseUrl().toLowerCase();
        return "anthropic".equals(providerType)
                || "xiaomi".equals(providerType)
                || baseUrl.contains("/anthropic")
                || baseUrl.contains("api.anthropic.com");
    }

    private HttpClient getClient(AiProvider provider) {
        return clientCache.computeIfAbsent(provider.baseUrl(), k ->
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(provider.timeoutSeconds()))
                        .build()
        );
    }

    private String mockChat(List<ChatMessage> messages) {
        String lastMsg = messages.isEmpty() ? "" : messages.getLast().content();
        String preview = lastMsg.length() > 100 ? lastMsg.substring(0, 100) + "..." : lastMsg;
        return """
                > 你发送了: %s

                当前使用 **Mock 模式**，未连接真实 AI 模型。

                请在 **系统设置** 页面配置并激活一个 AI 提供商（如 DeepSeek、GPT、MiniMax 等），
                然后即可正常使用 AI 对话功能。

                支持所有兼容 OpenAI API 格式的大模型服务。
                """.formatted(preview);
    }
}
