package cn.example.growthagent.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Redis 缓存服务：对话上下文缓存、Embedding 缓存、Token 黑名单
 */
@Service
public class RedisCacheService {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheService.class);

    private static final String CONVERSATION_CACHE_PREFIX = "chat:ctx:";
    private static final String EMBEDDING_CACHE_PREFIX = "emb:";
    private static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";

    private static final long CONVERSATION_CACHE_TTL_MINUTES = 30;
    private static final long EMBEDDING_CACHE_TTL_HOURS = 24;
    private static final long TOKEN_BLACKLIST_TTL_HOURS = 72;

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RedisCacheService(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    // ===== Conversation Context Cache =====

    /**
     * 缓存对话最近消息列表
     */
    public void cacheConversationMessages(Long conversationId, List<String[]> messages) {
        try {
            String key = CONVERSATION_CACHE_PREFIX + conversationId;
            String json = objectMapper.writeValueAsString(messages);
            redis.opsForValue().set(key, json, CONVERSATION_CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("Failed to cache conversation messages: {}", e.getMessage());
        }
    }

    /**
     * 获取缓存的对话消息
     */
    public List<String[]> getCachedConversationMessages(Long conversationId) {
        try {
            String key = CONVERSATION_CACHE_PREFIX + conversationId;
            String json = redis.opsForValue().get(key);
            if (json == null) return null;
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Failed to read conversation cache: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 使对话缓存失效
     */
    public void invalidateConversationCache(Long conversationId) {
        try {
            redis.delete(CONVERSATION_CACHE_PREFIX + conversationId);
        } catch (Exception e) {
            log.warn("Failed to invalidate conversation cache: {}", e.getMessage());
        }
    }

    // ===== Embedding Cache =====

    /**
     * 缓存文本的 embedding 向量
     */
    public void cacheEmbedding(String text, float[] embedding) {
        try {
            String key = EMBEDDING_CACHE_PREFIX + hashText(text);
            String json = objectMapper.writeValueAsString(embedding);
            redis.opsForValue().set(key, json, EMBEDDING_CACHE_TTL_HOURS, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Failed to cache embedding: {}", e.getMessage());
        }
    }

    /**
     * 获取缓存的 embedding
     */
    public float[] getCachedEmbedding(String text) {
        try {
            String key = EMBEDDING_CACHE_PREFIX + hashText(text);
            String json = redis.opsForValue().get(key);
            if (json == null) return null;
            return objectMapper.readValue(json, float[].class);
        } catch (Exception e) {
            log.warn("Failed to read embedding cache: {}", e.getMessage());
            return null;
        }
    }

    // ===== Token Blacklist =====

    /**
     * 将 JWT 加入黑名单（用于登出）
     */
    public void blacklistToken(String token) {
        try {
            redis.opsForValue().set(TOKEN_BLACKLIST_PREFIX + token, "1", TOKEN_BLACKLIST_TTL_HOURS, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Failed to blacklist token: {}", e.getMessage());
        }
    }

    /**
     * 检查 JWT 是否在黑名单中
     */
    public boolean isTokenBlacklisted(String token) {
        try {
            return Boolean.TRUE.equals(redis.hasKey(TOKEN_BLACKLIST_PREFIX + token));
        } catch (Exception e) {
            log.warn("Failed to check token blacklist: {}", e.getMessage());
            return false;
        }
    }

    public Integer getInt(String key) {
        try {
            String value = redis.opsForValue().get(key);
            return value != null ? Integer.parseInt(value) : null;
        } catch (Exception e) {
            log.warn("Failed to read integer cache key {}: {}", key, e.getMessage());
            return null;
        }
    }

    public void setString(String key, String value, long timeout, TimeUnit unit) {
        try {
            redis.opsForValue().set(key, value, timeout, unit);
        } catch (Exception e) {
            log.warn("Failed to write cache key {}: {}", key, e.getMessage());
        }
    }

    public void delete(String key) {
        try {
            redis.delete(key);
        } catch (Exception e) {
            log.warn("Failed to delete cache key {}: {}", key, e.getMessage());
        }
    }

    private String hashText(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(text.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(text.hashCode());
        }
    }
}
