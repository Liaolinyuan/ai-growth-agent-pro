package cn.example.growthagent.service;

import cn.example.growthagent.dto.ChatResponse;
import cn.example.growthagent.dto.ConversationResponse;
import cn.example.growthagent.entity.Conversation;
import cn.example.growthagent.entity.ConversationMessage;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.gateway.AiGateway;
import cn.example.growthagent.repository.ConversationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ConversationRepository conversationRepository;
    @Mock
    private AiGateway aiGateway;
    @Mock
    private KnowledgeService knowledgeService;
    @Mock
    private RedisCacheService redisCacheService;

    @InjectMocks
    private ChatService chatService;

    private LocalDateTime now = LocalDateTime.now();
    private Conversation testConv;

    @BeforeEach
    void setUp() {
        testConv = new Conversation(1L, 1L, "Test Chat", now, now);
    }

    @Test
    void chat_newConversation_createsAndResponds() {
        when(conversationRepository.createConversation(eq(1L), anyString())).thenReturn(testConv);
        when(conversationRepository.findRecentMessages(1L, 8)).thenReturn(List.of());
        when(redisCacheService.getCachedConversationMessages(1L)).thenReturn(null);
        when(aiGateway.chat(anyString(), anyList())).thenReturn("AI response");

        ChatResponse response = chatService.chat(1L, null, "Hello", false);

        assertEquals(1L, response.conversationId());
        assertEquals("AI response", response.answer());
        verify(conversationRepository).addMessage(1L, "user", "Hello");
        verify(conversationRepository).addMessage(1L, "assistant", "AI response");
        verify(redisCacheService).invalidateConversationCache(1L);
    }

    @Test
    void chat_existingConversation_wrongUser_throws() {
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(testConv));

        assertThrows(BusinessException.class, () -> chatService.chat(999L, 1L, "Follow up", false));
    }

    @Test
    void chat_existingConversation_usesContext() {
        ConversationMessage userMsg = new ConversationMessage(1L, 1L, "user", "Hi", now);
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(testConv));
        when(conversationRepository.findRecentMessages(1L, 8)).thenReturn(List.of(userMsg));
        when(aiGateway.chat(anyString(), anyList())).thenReturn("Reply");
        when(redisCacheService.getCachedConversationMessages(1L)).thenReturn(null);

        ChatResponse response = chatService.chat(1L, 1L, "Follow up", false);

        assertEquals("Reply", response.answer());
    }

    @Test
    void chat_withKnowledge_includesContext() {
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(testConv));
        when(conversationRepository.findRecentMessages(1L, 8)).thenReturn(List.of());
        when(knowledgeService.buildKnowledgeContext(1L, "question")).thenReturn("Knowledge context");
        when(aiGateway.chat(anyString(), anyList())).thenReturn("Answer");
        when(redisCacheService.getCachedConversationMessages(1L)).thenReturn(null);

        chatService.chat(1L, 1L, "question", true);

        verify(knowledgeService).buildKnowledgeContext(1L, "question");
    }

    @Test
    void listConversations_returnsUserConversations() {
        when(conversationRepository.findByUser(1L)).thenReturn(List.of(testConv));

        List<ConversationResponse> result = chatService.listConversations(1L);

        assertEquals(1, result.size());
        assertEquals("Test Chat", result.get(0).title());
    }

    @Test
    void deleteConversation_wrongUser_throws() {
        when(conversationRepository.findById(1L)).thenReturn(Optional.of(testConv));

        assertThrows(BusinessException.class, () -> chatService.deleteConversation(1L, 999L));
    }
}
