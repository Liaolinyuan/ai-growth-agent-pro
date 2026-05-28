package cn.example.growthagent.controller;

import cn.example.growthagent.dto.*;
import cn.example.growthagent.service.ChatService;
import cn.example.growthagent.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;
    private final CurrentUserService currentUserService;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public ChatController(ChatService chatService, CurrentUserService currentUserService) {
        this.chatService = chatService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ApiResponse<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        ChatResponse response = chatService.chat(
                currentUserService.currentUserId(),
                request.conversationId(),
                request.message(),
                request.useKnowledge()
        );
        return ApiResponse.success(response);
    }

    /**
     * SSE 流式聊天接口：逐 token 推送 AI 回复
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(120000L);
        Long userId = currentUserService.currentUserId();

        executor.submit(() -> {
            try {
                ChatResponse response = chatService.chatStream(
                        userId,
                        request.conversationId(),
                        request.message(),
                        request.useKnowledge(),
                        chunk -> {
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("message")
                                        .data(chunk));
                            } catch (Exception e) {
                                throw new RuntimeException(e);
                            }
                        }
                );

                emitter.send(SseEmitter.event()
                        .name("done")
                        .data("{\"conversationId\":%d}".formatted(response.conversationId())));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }

    @GetMapping("/conversations")
    public ApiResponse<List<ConversationResponse>> listConversations() {
        return ApiResponse.success(chatService.listConversations(currentUserService.currentUserId()));
    }

    @GetMapping("/conversations/{id}")
    public ApiResponse<ConversationDetailResponse> getConversation(@PathVariable Long id) {
        return ApiResponse.success(chatService.getConversation(id, currentUserService.currentUserId()));
    }

    @PutMapping("/conversations/{id}")
    public ApiResponse<Void> renameConversation(@PathVariable Long id, @RequestBody Map<String, String> body) {
        chatService.renameConversation(id, currentUserService.currentUserId(), body.get("title"));
        return ApiResponse.success();
    }

    @DeleteMapping("/conversations/{id}")
    public ApiResponse<Void> deleteConversation(@PathVariable Long id) {
        chatService.deleteConversation(id, currentUserService.currentUserId());
        return ApiResponse.success();
    }
}
