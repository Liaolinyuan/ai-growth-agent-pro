package cn.example.growthagent.service;

import cn.example.growthagent.dto.*;
import cn.example.growthagent.entity.Conversation;
import cn.example.growthagent.entity.ConversationMessage;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.gateway.AiGateway;
import cn.example.growthagent.repository.ConversationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Service
public class ChatService {

    private static final String SYSTEM_PROMPT = """
            你是一个严谨的求职与学习规划智能体。你的职责是：
            1. 帮助用户制定学习计划、求职准备方案、职业转型路线
            2. 回答必须具体、可执行、分阶段
            3. 当信息不足时，先向用户询问关键的澄清问题
            4. 如果引用了知识库中的资料，请明确说明"基于知识库资料"
            5. 输出使用中文
            """;

    private final ConversationRepository conversationRepository;
    private final AiGateway aiGateway;
    private final KnowledgeService knowledgeService;
    private final RedisCacheService redisCacheService;

    public ChatService(ConversationRepository conversationRepository, AiGateway aiGateway,
                       KnowledgeService knowledgeService, RedisCacheService redisCacheService) {
        this.conversationRepository = conversationRepository;
        this.aiGateway = aiGateway;
        this.knowledgeService = knowledgeService;
        this.redisCacheService = redisCacheService;
    }

    @Transactional
    public ChatResponse chat(Long userId, Long conversationId, String message, boolean useKnowledge) {
        // 创建或复用会话
        Conversation conv;
        if (conversationId != null) {
            conv = conversationRepository.findById(conversationId).orElse(null);
            validateConversationOwner(conv, userId);
        } else {
            conv = null;
        }
        if (conv == null) {
            String title = message.length() > 50 ? message.substring(0, 50) + "..." : message;
            conv = conversationRepository.createConversation(userId, title);
        }

        // 保存用户消息
        conversationRepository.addMessage(conv.id(), "user", message);
        redisCacheService.invalidateConversationCache(conv.id());

        // 构建上下文（优先从缓存读取）
        List<AiGateway.ChatMessage> messages = buildMessages(conv.id());

        // 知识库增强
        String systemPrompt = SYSTEM_PROMPT;
        if (useKnowledge) {
            String knowledgeContext = knowledgeService.buildKnowledgeContext(userId, message);
            if (!knowledgeContext.isEmpty()) {
                systemPrompt += "\n\n" + knowledgeContext;
            }
        }

        // 调用 AI
        String answer = aiGateway.chat(systemPrompt, messages);

        // 保存 AI 回复并更新缓存
        conversationRepository.addMessage(conv.id(), "assistant", answer);
        updateConversationCache(conv.id());

        return new ChatResponse(conv.id(), answer, LocalDateTime.now());
    }

    /**
     * 流式聊天：逐 token 回调，返回最终 ChatResponse
     */
    @Transactional
    public ChatResponse chatStream(Long userId, Long conversationId, String message, boolean useKnowledge, Consumer<String> onChunk) {
        // 创建或复用会话
        Conversation conv;
        if (conversationId != null) {
            conv = conversationRepository.findById(conversationId).orElse(null);
            validateConversationOwner(conv, userId);
        } else {
            conv = null;
        }
        if (conv == null) {
            String title = message.length() > 50 ? message.substring(0, 50) + "..." : message;
            conv = conversationRepository.createConversation(userId, title);
        }

        // 保存用户消息
        conversationRepository.addMessage(conv.id(), "user", message);
        redisCacheService.invalidateConversationCache(conv.id());

        // 构建上下文（优先从缓存读取）
        List<AiGateway.ChatMessage> messages = buildMessages(conv.id());

        // 知识库增强
        String systemPrompt = SYSTEM_PROMPT;
        if (useKnowledge) {
            String knowledgeContext = knowledgeService.buildKnowledgeContext(userId, message);
            if (!knowledgeContext.isEmpty()) {
                systemPrompt += "\n\n" + knowledgeContext;
            }
        }

        // 流式调用 AI
        String answer = aiGateway.chatStream(systemPrompt, messages, onChunk);

        // 保存 AI 回复并更新缓存
        conversationRepository.addMessage(conv.id(), "assistant", answer);
        updateConversationCache(conv.id());

        return new ChatResponse(conv.id(), answer, LocalDateTime.now());
    }

    /**
     * 构建对话消息列表（优先从 Redis 缓存读取）
     */
    private List<AiGateway.ChatMessage> buildMessages(Long conversationId) {
        List<String[]> cached = redisCacheService.getCachedConversationMessages(conversationId);
        if (cached != null) {
            return cached.stream()
                    .map(pair -> new AiGateway.ChatMessage(pair[0], pair[1]))
                    .toList();
        }
        List<ConversationMessage> history = conversationRepository.findRecentMessages(conversationId, 8);
        // 更新缓存
        List<String[]> pairs = history.stream()
                .map(m -> new String[]{m.role(), m.content()})
                .toList();
        redisCacheService.cacheConversationMessages(conversationId, pairs);
        return history.stream()
                .map(m -> new AiGateway.ChatMessage(m.role(), m.content()))
                .toList();
    }

    /**
     * 新消息保存后更新缓存
     */
    private void updateConversationCache(Long conversationId) {
        List<ConversationMessage> history = conversationRepository.findRecentMessages(conversationId, 8);
        List<String[]> pairs = history.stream()
                .map(m -> new String[]{m.role(), m.content()})
                .toList();
        redisCacheService.cacheConversationMessages(conversationId, pairs);
    }

    public List<ConversationResponse> listConversations(Long userId) {
        return conversationRepository.findByUser(userId).stream()
                .map(c -> new ConversationResponse(c.id(), c.title(), c.createdAt(), c.updatedAt()))
                .toList();
    }

    public ConversationDetailResponse getConversation(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> BusinessException.notFound("会话不存在"));
        if (!conv.userId().equals(userId)) {
            throw BusinessException.forbidden("无权访问该会话");
        }
        List<ConversationMessage> messages = conversationRepository.findMessages(conversationId);
        List<ConversationDetailResponse.MessageResponse> msgResponses = messages.stream()
                .map(m -> new ConversationDetailResponse.MessageResponse(m.id(), m.role(), m.content(), m.createdAt()))
                .toList();
        return new ConversationDetailResponse(conv.id(), conv.title(), msgResponses, conv.createdAt(), conv.updatedAt());
    }

    public void renameConversation(Long conversationId, Long userId, String title) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> BusinessException.notFound("会话不存在"));
        if (!conv.userId().equals(userId)) {
            throw BusinessException.forbidden("无权操作该会话");
        }
        if (title == null || title.isBlank()) {
            throw BusinessException.badRequest("会话标题不能为空");
        }
        conversationRepository.updateTitle(conversationId, title);
    }

    public void deleteConversation(Long conversationId, Long userId) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> BusinessException.notFound("会话不存在"));
        if (!conv.userId().equals(userId)) {
            throw BusinessException.forbidden("无权删除该会话");
        }
        conversationRepository.deleteConversation(conversationId);
        redisCacheService.invalidateConversationCache(conversationId);
    }

    private void validateConversationOwner(Conversation conversation, Long userId) {
        if (conversation != null && !conversation.userId().equals(userId)) {
            throw BusinessException.forbidden("无权访问该会话");
        }
    }
}
