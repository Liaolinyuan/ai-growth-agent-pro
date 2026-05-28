package cn.example.growthagent.controller;

import cn.example.growthagent.aspect.AuditLogAspect.Auditable;
import cn.example.growthagent.dto.AgentPlanRequest;
import cn.example.growthagent.dto.AgentTaskResponse;
import cn.example.growthagent.dto.ApiResponse;
import cn.example.growthagent.dto.PageResponse;
import cn.example.growthagent.service.AgentService;
import cn.example.growthagent.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final AgentService agentService;
    private final CurrentUserService currentUserService;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public AgentController(AgentService agentService, CurrentUserService currentUserService) {
        this.agentService = agentService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/plan")
    public ApiResponse<AgentTaskResponse> planSync(@Valid @RequestBody AgentPlanRequest request) {
        return ApiResponse.success(agentService.planSync(currentUserService.currentUserId(), request));
    }

    @PostMapping("/plan/async")
    public ApiResponse<AgentTaskResponse> planAsync(@Valid @RequestBody AgentPlanRequest request) {
        return ApiResponse.success(agentService.planAsync(currentUserService.currentUserId(), request));
    }

    @GetMapping("/tasks")
    public ApiResponse<PageResponse<AgentTaskResponse>> listTasks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        return ApiResponse.success(agentService.listTasksWithTotal(currentUserService.currentUserId(), currentUserService.isAdmin(), status, page, size));
    }

    @GetMapping("/tasks/{taskId}")
    public ApiResponse<AgentTaskResponse> getTask(@PathVariable Long taskId) {
        return ApiResponse.success(agentService.getTaskDetail(taskId, currentUserService.currentUserId(), currentUserService.isAdmin()));
    }

    @PostMapping("/tasks/{taskId}/retry")
    public ApiResponse<AgentTaskResponse> retryTask(@PathVariable Long taskId) {
        return ApiResponse.success(agentService.retryTask(taskId, currentUserService.currentUserId(), currentUserService.isAdmin()));
    }

    @PostMapping("/tasks/{taskId}/cancel")
    @Auditable(action = "CANCEL_TASK", targetType = "AGENT_TASK")
    public ApiResponse<Void> cancelTask(@PathVariable Long taskId) {
        agentService.cancelTask(taskId, currentUserService.currentUserId(), currentUserService.isAdmin());
        return ApiResponse.success();
    }

    /**
     * SSE 任务事件流：实时推送任务状态和步骤变化
     */
    @GetMapping(value = "/tasks/{taskId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter taskEvents(@PathVariable Long taskId) {
        SseEmitter emitter = new SseEmitter(300000L);
        Long userId = currentUserService.currentUserId();
        boolean isAdmin = currentUserService.isAdmin();

        executor.submit(() -> {
            try {
                // 轮询模式：定期检查任务状态
                AgentTaskResponse lastState = null;
                int lastStepCount = 0;

                for (int i = 0; i < 300; i++) { // 最多 5 分钟
                    AgentTaskResponse current = agentService.getTaskDetail(taskId, userId, isAdmin);

                    // 检测状态变化
                    if (lastState == null || !current.status().equals(lastState.status())) {
                        emitter.send(SseEmitter.event().name("status").data(current.status()));
                    }

                    // 检测步骤变化
                    if (current.steps() != null && current.steps().size() > lastStepCount) {
                        for (int j = lastStepCount; j < current.steps().size(); j++) {
                            emitter.send(SseEmitter.event().name("step").data(current.steps().get(j)));
                        }
                        lastStepCount = current.steps().size();
                    }

                    lastState = current;

                    // 任务完成/失败/取消则结束
                    if (!"RUNNING".equals(current.status())) {
                        emitter.send(SseEmitter.event().name("done").data(current.status()));
                        emitter.complete();
                        return;
                    }

                    Thread.sleep(1000);
                }

                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }
}
