package cn.example.growthagent.service;

import cn.example.growthagent.dto.AiProviderRequest;
import cn.example.growthagent.dto.AiProviderResponse;
import cn.example.growthagent.dto.AiProviderTestResponse;
import cn.example.growthagent.entity.AiProvider;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.repository.AiProviderRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

@Service
public class AiProviderService {

    private static final int VECTOR_COLUMN_DIMENSIONS = 1536;
    private static final String MASKED_API_KEY = "********";

    private final AiProviderRepository repository;
    private final ObjectMapper mapper;

    public AiProviderService(AiProviderRepository repository, ObjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public List<AiProviderResponse> listAll() {
        return repository.findAll().stream()
                .map(AiProviderResponse::from)
                .toList();
    }

    public AiProvider getActive() {
        return repository.findActive()
                .orElseThrow(() -> BusinessException.notFound("没有激活的 AI 提供商"));
    }

    public AiProvider create(String name, String providerType, String baseUrl, String apiKey,
                             String chatModel, String embeddingModel, int embeddingDimensions,
                             double temperature, int timeoutSeconds) {
        return repository.create(name, providerType, baseUrl, apiKey, chatModel,
                embeddingModel, embeddingDimensions, temperature, timeoutSeconds);
    }

    public AiProvider create(AiProviderRequest request) {
        ProviderValues values = toValues(request);
        return create(values.name(), values.providerType(), values.baseUrl(), values.apiKey(),
                values.chatModel(), values.embeddingModel(), values.embeddingDimensions(),
                values.temperature(), values.timeoutSeconds());
    }

    public AiProvider update(Long id, String name, String providerType, String baseUrl, String apiKey,
                             String chatModel, String embeddingModel, int embeddingDimensions,
                             double temperature, int timeoutSeconds) {
        AiProvider existing = repository.findById(id).orElseThrow(() -> BusinessException.notFound("提供商不存在"));
        String resolvedApiKey = shouldKeepExistingApiKey(apiKey) ? existing.apiKey() : apiKey;
        repository.update(id, name, providerType, baseUrl, resolvedApiKey, chatModel,
                embeddingModel, embeddingDimensions, temperature, timeoutSeconds);
        return repository.findById(id).orElseThrow();
    }

    public AiProvider update(Long id, AiProviderRequest request) {
        ProviderValues values = toValues(request);
        return update(id, values.name(), values.providerType(), values.baseUrl(), values.apiKey(),
                values.chatModel(), values.embeddingModel(), values.embeddingDimensions(),
                values.temperature(), values.timeoutSeconds());
    }

    public void delete(Long id) {
        AiProvider provider = repository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("提供商不存在"));
        if (provider.isActive()) {
            throw new BusinessException("不能删除当前激活的提供商");
        }
        repository.delete(id);
    }

    public void activate(Long id) {
        repository.findById(id).orElseThrow(() -> BusinessException.notFound("提供商不存在"));
        repository.activate(id);
    }

    public AiProviderTestResponse testConnection(Long id) {
        AiProvider provider = repository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("提供商不存在"));
        long start = System.currentTimeMillis();
        if ("mock".equals(provider.providerType())) {
            return new AiProviderTestResponse(true, "Mock provider 可用", provider.name(), provider.chatModel(), 0);
        }
        if (provider.apiKey() == null || provider.apiKey().isBlank()) {
            throw BusinessException.badRequest("请先配置 API Key");
        }
        try {
            String reply = isAnthropicCompatible(provider)
                    ? testAnthropic(provider)
                    : testOpenAiCompatible(provider);
            long elapsedMs = System.currentTimeMillis() - start;
            return new AiProviderTestResponse(true, "连接成功，模型回复：" + reply, provider.name(), provider.chatModel(), elapsedMs);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            long elapsedMs = System.currentTimeMillis() - start;
            return new AiProviderTestResponse(false, "连接失败：" + e.getMessage(), provider.name(), provider.chatModel(), elapsedMs);
        }
    }

    private ProviderValues toValues(AiProviderRequest request) {
        int embeddingDimensions = request.embeddingDimensions() != null
                ? request.embeddingDimensions()
                : VECTOR_COLUMN_DIMENSIONS;
        if (embeddingDimensions != VECTOR_COLUMN_DIMENSIONS) {
            throw BusinessException.badRequest("当前知识库向量列固定为 1536 维，请使用 1536 维 embedding 模型");
        }
        double temperature = request.temperature() != null ? request.temperature() : 0.4;
        if (temperature < 0 || temperature > 2) {
            throw BusinessException.badRequest("temperature 必须在 0 到 2 之间");
        }
        int timeoutSeconds = request.timeoutSeconds() != null ? request.timeoutSeconds() : 60;
        if (timeoutSeconds < 1 || timeoutSeconds > 300) {
            throw BusinessException.badRequest("timeoutSeconds 必须在 1 到 300 之间");
        }
        return new ProviderValues(
                request.name(),
                request.providerType(),
                request.baseUrl(),
                request.apiKey() != null ? request.apiKey().trim() : "",
                request.chatModel(),
                request.embeddingModel(),
                embeddingDimensions,
                temperature,
                timeoutSeconds
        );
    }

    private record ProviderValues(String name, String providerType, String baseUrl, String apiKey,
                                  String chatModel, String embeddingModel, int embeddingDimensions,
                                  double temperature, int timeoutSeconds) {
    }

    private boolean shouldKeepExistingApiKey(String apiKey) {
        return apiKey == null || apiKey.isBlank() || MASKED_API_KEY.equals(apiKey);
    }

    private String testOpenAiCompatible(AiProvider provider) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", provider.chatModel());
        body.put("temperature", provider.temperature());
        body.put("stream", false);
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "user").put("content", "只回复 OK");

        String url = provider.baseUrl().replaceAll("/$", "") + "/chat/completions";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + provider.apiKey())
                .header("User-Agent", "AI-Growth-Agent-Pro/1.0")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .timeout(Duration.ofSeconds(provider.timeoutSeconds()))
                .build();
        HttpResponse<String> response = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(provider.timeoutSeconds()))
                .build()
                .send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw BusinessException.badRequest("模型服务返回状态码 " + response.statusCode());
        }
        JsonNode root = mapper.readTree(response.body());
        return root.path("choices").path(0).path("message").path("content").asText("OK");
    }

    private String testAnthropic(AiProvider provider) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", provider.chatModel());
        body.put("max_tokens", 16);
        body.put("temperature", provider.temperature());
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "user").put("content", "只回复 OK");

        String url = provider.baseUrl().replaceAll("/$", "") + "/v1/messages";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Content-Type", "application/json")
                .header("x-api-key", provider.apiKey())
                .header("anthropic-version", "2023-06-01")
                .header("User-Agent", "AI-Growth-Agent-Pro/1.0")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .timeout(Duration.ofSeconds(provider.timeoutSeconds()))
                .build();
        HttpResponse<String> response = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(provider.timeoutSeconds()))
                .build()
                .send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw BusinessException.badRequest("模型服务返回状态码 " + response.statusCode());
        }
        JsonNode root = mapper.readTree(response.body());
        StringBuilder result = new StringBuilder();
        for (JsonNode content : root.path("content")) {
            if ("text".equals(content.path("type").asText())) {
                result.append(content.path("text").asText());
            }
        }
        return result.isEmpty() ? "OK" : result.toString();
    }

    private boolean isAnthropicCompatible(AiProvider provider) {
        String providerType = provider.providerType() == null ? "" : provider.providerType().toLowerCase();
        String baseUrl = provider.baseUrl() == null ? "" : provider.baseUrl().toLowerCase();
        return "anthropic".equals(providerType)
                || "xiaomi".equals(providerType)
                || baseUrl.contains("/anthropic")
                || baseUrl.contains("api.anthropic.com");
    }
}
