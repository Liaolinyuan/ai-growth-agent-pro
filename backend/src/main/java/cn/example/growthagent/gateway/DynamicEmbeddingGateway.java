package cn.example.growthagent.gateway;

import cn.example.growthagent.entity.AiProvider;
import cn.example.growthagent.service.AiProviderService;
import cn.example.growthagent.service.RedisCacheService;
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
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 动态向量嵌入网关：运行时从数据库读取当前激活的提供商配置
 */
@Component
public class DynamicEmbeddingGateway implements EmbeddingGateway {

    private static final Logger log = LoggerFactory.getLogger(DynamicEmbeddingGateway.class);

    private final AiProviderService providerService;
    private final ObjectMapper mapper;
    private final RedisCacheService cacheService;
    private HttpClient httpClient;

    public DynamicEmbeddingGateway(AiProviderService providerService, ObjectMapper mapper, RedisCacheService cacheService) {
        this.providerService = providerService;
        this.mapper = mapper;
        this.cacheService = cacheService;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        AiProvider provider = providerService.getActive();

        if ("mock".equals(provider.providerType()) || provider.embeddingModel() == null || provider.embeddingModel().isBlank()) {
            if (!"mock".equals(provider.providerType())) {
                log.warn("Provider [{}] has no embedding model configured, using deterministic local vectors", provider.name());
            }
            return texts.stream().map(t -> mockVector(t, provider.embeddingDimensions())).toList();
        }

        // Check cache
        List<float[]> results = new ArrayList<>();
        List<Integer> uncachedIndices = new ArrayList<>();
        List<String> uncachedTexts = new ArrayList<>();

        for (int i = 0; i < texts.size(); i++) {
            float[] cached = cacheService.getCachedEmbedding(texts.get(i));
            if (cached != null) {
                results.add(cached);
            } else {
                results.add(null);
                uncachedIndices.add(i);
                uncachedTexts.add(texts.get(i));
            }
        }

        if (!uncachedTexts.isEmpty()) {
            List<float[]> fetched = fetchFromApiOrFallback(provider, uncachedTexts);
            for (int i = 0; i < fetched.size(); i++) {
                int originalIndex = uncachedIndices.get(i);
                float[] embedding = fetched.get(i);
                results.set(originalIndex, embedding);
                cacheService.cacheEmbedding(uncachedTexts.get(i), embedding);
            }
        }

        return results;
    }

    @Override
    public int dimensions() {
        AiProvider provider = providerService.getActive();
        return provider.embeddingDimensions();
    }

    private List<float[]> fetchFromApi(AiProvider provider, List<String> texts) {
        try {
            ObjectNode body = mapper.createObjectNode();
            body.put("model", provider.embeddingModel());
            ArrayNode input = body.putArray("input");
            texts.forEach(input::add);

            String url = provider.baseUrl().replaceAll("/$", "") + "/embeddings";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + provider.apiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .timeout(Duration.ofSeconds(provider.timeoutSeconds()))
                    .build();

            if (httpClient == null) {
                httpClient = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(provider.timeoutSeconds()))
                        .build();
            }

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.error("Embedding API error [{}]: status={}, body={}", provider.name(), response.statusCode(), response.body());
                throw new RuntimeException("Embedding API error: " + response.statusCode());
            }

            JsonNode root = mapper.readTree(response.body());
            JsonNode data = root.path("data");
            List<float[]> result = new ArrayList<>();
            for (JsonNode item : data) {
                JsonNode vec = item.path("embedding");
                float[] arr = new float[vec.size()];
                for (int i = 0; i < vec.size(); i++) arr[i] = (float) vec.get(i).asDouble();
                result.add(arr);
            }
            return result;
        } catch (Exception e) {
            log.error("Embedding API call failed [{}]", provider.name(), e);
            throw new RuntimeException("Embedding 调用失败: " + e.getMessage(), e);
        }
    }

    private List<float[]> fetchFromApiOrFallback(AiProvider provider, List<String> texts) {
        try {
            return fetchFromApi(provider, texts);
        } catch (RuntimeException e) {
            log.warn("Embedding provider [{}] unavailable, falling back to deterministic local vectors: {}",
                    provider.name(), e.getMessage());
            return texts.stream().map(t -> mockVector(t, provider.embeddingDimensions())).toList();
        }
    }

    private float[] mockVector(String text, int dimensions) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        Random rng = new Random(hash(bytes));
        float[] vec = new float[dimensions];
        for (int i = 0; i < dimensions; i++) {
            vec[i] = (float) (rng.nextGaussian() * 0.1);
        }
        double norm = 0;
        for (float v : vec) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < vec.length; i++) vec[i] /= (float) norm;
        }
        return vec;
    }

    private int hash(byte[] bytes) {
        int h = 0;
        for (byte b : bytes) h = 31 * h + (b & 0xff);
        return h;
    }
}
