package cn.example.growthagent.service;

import cn.example.growthagent.dto.AgentPlanRequest;
import cn.example.growthagent.dto.AgentTaskResponse;
import cn.example.growthagent.entity.AgentTask;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.gateway.AiGateway;
import cn.example.growthagent.repository.AgentRepository;
import cn.example.growthagent.tool.AgentTool;
import cn.example.growthagent.tool.ToolResult;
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
class AgentServiceTest {

    @Mock
    private AgentRepository agentRepository;
    @Mock
    private KnowledgeService knowledgeService;
    @Mock
    private AiGateway aiGateway;
    @Mock
    private AgentTool taskPlannerTool;
    @Mock
    private AgentTool knowledgeSearchTool;
    @Mock
    private AgentTool reportGenerateTool;

    private AgentService agentService;

    private LocalDateTime now = LocalDateTime.now();
    private AgentTask runningTask;

    @BeforeEach
    void setUp() {
        when(taskPlannerTool.name()).thenReturn("task_planner");
        when(knowledgeSearchTool.name()).thenReturn("knowledge_search");
        when(reportGenerateTool.name()).thenReturn("report_generate");

        agentService = new AgentService(
                agentRepository,
                List.of(taskPlannerTool, knowledgeSearchTool, reportGenerateTool),
                knowledgeService,
                aiGateway);

        runningTask = new AgentTask(1L, 1L, "Learn Java", "Background", "2025-12-31",
                false, "zh-CN", "RUNNING", null, null, null, now, now);
    }

    @Test
    void planSync_completesTask() {
        when(agentRepository.createTask(eq(1L), anyString(), any(), any(), eq(false), eq("zh-CN")))
                .thenReturn(1L);
        when(aiGateway.chat(anyString(), anyString()))
                .thenReturn("Goal analysis done")
                .thenReturn("ACTION: task_planner\nINPUT: plan this")
                .thenReturn("DONE: Task complete");
        when(taskPlannerTool.execute("plan this")).thenReturn(ToolOk("Plan result"));
        when(agentRepository.findTaskById(1L)).thenReturn(Optional.of(runningTask));

        AgentTaskResponse response = agentService.planSync(1L,
                new AgentPlanRequest("Learn Java", null, null, false, null));

        assertEquals(1L, response.taskId());
        verify(agentRepository).updateTaskResult(eq(1L), eq("COMPLETED"), anyString(), anyString());
    }

    @Test
    void cancelTask_runningTask_success() {
        when(agentRepository.findTaskById(1L)).thenReturn(Optional.of(runningTask));

        agentService.cancelTask(1L, 1L, false);

        verify(agentRepository).updateTaskStatus(1L, "CANCELLED");
    }

    @Test
    void cancelTask_completedTask_throws() {
        AgentTask completed = new AgentTask(1L, 1L, "goal", null, null,
                false, "zh-CN", "COMPLETED", "summary", "report", null, now, now);
        when(agentRepository.findTaskById(1L)).thenReturn(Optional.of(completed));

        assertThrows(BusinessException.class, () -> agentService.cancelTask(1L, 1L, false));
    }

    @Test
    void cancelTask_wrongUser_throws() {
        when(agentRepository.findTaskById(1L)).thenReturn(Optional.of(runningTask));

        assertThrows(BusinessException.class, () -> agentService.cancelTask(1L, 999L, false));
    }

    @Test
    void cancelTask_adminCanCancel() {
        when(agentRepository.findTaskById(1L)).thenReturn(Optional.of(runningTask));

        agentService.cancelTask(1L, 999L, true);

        verify(agentRepository).updateTaskStatus(1L, "CANCELLED");
    }

    private static ToolResult ToolOk(String output) {
        return new ToolResult(true, output, null);
    }
}
