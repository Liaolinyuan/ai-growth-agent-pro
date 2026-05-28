package cn.example.growthagent.gateway;

import java.util.List;
import java.util.function.Consumer;

/**
 * AI 聊天网关统一接口
 */
public interface AiGateway {

    /**
     * 普通聊天完成
     */
    String chat(String systemPrompt, String userMessage);

    /**
     * 带上下文的聊天完成
     */
    String chat(String systemPrompt, List<ChatMessage> messages);

    /**
     * 流式聊天：逐 token 回调 onChunk，返回完整结果
     */
    default String chatStream(String systemPrompt, List<ChatMessage> messages, Consumer<String> onChunk) {
        String result = chat(systemPrompt, messages);
        onChunk.accept(result);
        return result;
    }

    record ChatMessage(String role, String content) {}
}
