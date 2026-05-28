package cn.example.growthagent.service;

import cn.example.growthagent.dto.AgentPlanRequest;
import cn.example.growthagent.dto.AgentStepResponse;
import cn.example.growthagent.dto.AgentTaskResponse;
import cn.example.growthagent.dto.PageResponse;
import cn.example.growthagent.entity.AgentStep;
import cn.example.growthagent.entity.AgentTask;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.gateway.AiGateway;
import cn.example.growthagent.repository.AgentRepository;
import cn.example.growthagent.tool.AgentTool;
import cn.example.growthagent.tool.ToolResult;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);
    private static final int MAX_REACT_STEPS = 10;

    private static final Pattern ACTION_PATTERN = Pattern.compile("ACTION:\\s*(\\S+)\\s*\\nINPUT:\\s*(.+)", Pattern.DOTALL);
    private static final Pattern DONE_PATTERN = Pattern.compile("DONE:\\s*(.+)", Pattern.DOTALL);

    private final AgentRepository agentRepository;
    private final Map<String, AgentTool> tools;
    private final KnowledgeService knowledgeService;
    private final AiGateway aiGateway;
    private final ExecutorService planExecutor = Executors.newFixedThreadPool(4);

    public AgentService(AgentRepository agentRepository, List<AgentTool> toolList,
                        KnowledgeService knowledgeService, AiGateway aiGateway) {
        this.agentRepository = agentRepository;
        this.tools = toolList.stream().collect(Collectors.toMap(AgentTool::name, t -> t));
        this.knowledgeService = knowledgeService;
        this.aiGateway = aiGateway;
    }

    @PreDestroy
    public void shutdownPlanExecutor() {
        planExecutor.shutdown();
    }

    @Transactional
    public AgentTaskResponse planSync(Long userId, AgentPlanRequest request) {
        Long taskId = createTask(userId, request);
        executePlanInternal(taskId, userId, request);
        return getTaskDetail(taskId, userId, true);
    }

    public AgentTaskResponse planAsync(Long userId, AgentPlanRequest request) {
        Long taskId = createTask(userId, request);
        planExecutor.submit(() -> executePlanAsync(taskId, userId, request));
        return getTaskDetail(taskId, userId, true);
    }

    private void executePlanAsync(Long taskId, Long userId, AgentPlanRequest request) {
        try {
            executePlanInternal(taskId, userId, request);
        } catch (Exception e) {
            log.error("Async agent task failed: taskId={}", taskId, e);
            agentRepository.updateTaskError(taskId, "FAILED", e.getMessage());
        }
    }

    @Transactional
    public void executePlanInternal(Long taskId, Long userId, AgentPlanRequest request) {
        // Step 1: AI-powered goal analysis
        String goalAnalysis = analyzeGoal(request);
        agentRepository.addStep(taskId, 1, "分析用户目标和背景", "analyze_goal",
                request.goal(), goalAnalysis);

        // Step 2: Knowledge retrieval (optional)
        String knowledgeContext = "";
        if (request.useKnowledge()) {
            knowledgeContext = knowledgeService.buildKnowledgeContext(userId, request.goal());
            agentRepository.addStep(taskId, 2, "检索知识库获取相关资料", "knowledge_search",
                    request.goal(), knowledgeContext.isEmpty() ? "未找到相关知识库内容" : knowledgeContext);
        }

        // Step 3+: True ReAct loop — AI autonomously decides actions
        int stepNo = request.useKnowledge() ? 3 : 2;
        List<ReActStep> history = new ArrayList<>();
        String toolDescriptions = buildToolDescriptions();

        for (int i = 0; i < MAX_REACT_STEPS; i++) {
            String reactPrompt = buildReActPrompt(request, goalAnalysis, knowledgeContext, toolDescriptions, history);
            String systemPrompt = REACT_SYSTEM_PROMPT.formatted(toolDescriptions);
            String aiResponse = aiGateway.chat(systemPrompt, reactPrompt);
            log.debug("ReAct step {} AI response: {}", stepNo, aiResponse);

            // Parse DONE
            Matcher doneMatcher = DONE_PATTERN.matcher(aiResponse);
            if (doneMatcher.find()) {
                String summary = doneMatcher.group(1).trim();
                stepNo++;
                agentRepository.addStep(taskId, stepNo, "任务完成", "complete", "", summary);
                history.add(new ReActStep("complete", "", summary));
                break;
            }

            // Parse ACTION
            Matcher actionMatcher = ACTION_PATTERN.matcher(aiResponse);
            if (actionMatcher.find()) {
                String toolName = actionMatcher.group(1).trim();
                String toolInput = actionMatcher.group(2).trim();

                AgentTool tool = tools.get(toolName);
                String observation;
                if (tool == null) {
                    observation = "错误：工具 '" + toolName + "' 不存在。可用工具：" + tools.keySet();
                } else {
                    ToolResult result = executeTool(tool, toolName, userId, toolInput);
                    observation = result.success() ? result.output() : "工具执行失败：" + result.error();
                }

                stepNo++;
                String thought = extractThought(aiResponse);
                agentRepository.addStep(taskId, stepNo, thought, toolName,
                        toolInput.substring(0, Math.min(200, toolInput.length())), observation);
                history.add(new ReActStep(toolName, toolInput, observation));
            } else {
                // AI didn't respond in expected format — treat as done
                stepNo++;
                agentRepository.addStep(taskId, stepNo, "AI 生成最终结论", "complete", "", aiResponse);
                history.add(new ReActStep("complete", "", aiResponse));
                break;
            }
        }

        // Generate final report
        String report = generateReport(request, goalAnalysis, knowledgeContext, history);
        String summary = "已完成对目标「%s」的分析和规划，共 %d 个执行步骤。".formatted(request.goal(), stepNo);
        agentRepository.updateTaskResult(taskId, "COMPLETED", summary, report);
    }

    private Long createTask(Long userId, AgentPlanRequest request) {
        return agentRepository.createTask(userId, request.goal(), request.background(),
                request.deadline(), request.useKnowledge(),
                request.outputLanguage() != null ? request.outputLanguage() : "zh-CN");
    }

    private String analyzeGoal(AgentPlanRequest request) {
        String prompt = """
                请分析以下用户目标，输出结构化分析：

                目标：%s
                %s%s

                请从以下维度分析：
                1. 目标的核心诉求
                2. 所需的关键能力和资源
                3. 可能的挑战和风险
                4. 建议的行动方向
                """.formatted(
                request.goal(),
                request.background() != null ? "背景：" + request.background() + "\n" : "",
                request.deadline() != null ? "截止日期：" + request.deadline() + "\n" : "");

        return aiGateway.chat("你是一个目标分析专家，擅长拆解和分析用户的学习与求职目标。请用中文回复。", prompt);
    }

    private ToolResult executeTool(AgentTool tool, String toolName, Long userId, String toolInput) {
        if ("knowledge_search".equals(toolName)) {
            return tool.execute(Map.of("userId", userId, "query", toolInput));
        }
        return tool.execute(toolInput);
    }

    private String buildToolDescriptions() {
        StringBuilder sb = new StringBuilder();
        for (AgentTool tool : tools.values()) {
            sb.append("- ").append(tool.name()).append(": ").append(tool.description()).append("\n");
        }
        return sb.toString();
    }

    private String buildReActPrompt(AgentPlanRequest request, String goalAnalysis,
                                     String knowledgeContext, String toolDescriptions,
                                     List<ReActStep> history) {
        StringBuilder sb = new StringBuilder();
        sb.append("目标：").append(request.goal()).append("\n");
        if (request.background() != null) sb.append("背景：").append(request.background()).append("\n");
        if (request.deadline() != null) sb.append("截止日期：").append(request.deadline()).append("\n");
        sb.append("\n目标分析：\n").append(goalAnalysis).append("\n");

        if (!knowledgeContext.isEmpty()) {
            sb.append("\n知识库参考资料：\n").append(knowledgeContext).append("\n");
        }

        if (!history.isEmpty()) {
            sb.append("\n已执行步骤：\n");
            for (int i = 0; i < history.size(); i++) {
                ReActStep step = history.get(i);
                sb.append(String.format("步骤 %d: 调用工具 [%s]，输入: %s\n  结果: %s\n",
                        i + 1, step.toolName(), step.input(),
                        step.observation().substring(0, Math.min(500, step.observation().length()))));
            }
        }

        return sb.toString();
    }

    private String generateReport(AgentPlanRequest request, String goalAnalysis,
                                   String knowledgeContext, List<ReActStep> history) {
        StringBuilder context = new StringBuilder();
        context.append("目标：").append(request.goal()).append("\n");
        if (request.background() != null) context.append("背景：").append(request.background()).append("\n");
        if (request.deadline() != null) context.append("截止日期：").append(request.deadline()).append("\n");
        context.append("\n目标分析：\n").append(goalAnalysis).append("\n");
        if (!knowledgeContext.isEmpty()) context.append("\n知识库参考资料：\n").append(knowledgeContext).append("\n");

        if (!history.isEmpty()) {
            context.append("\nAgent 执行记录：\n");
            for (ReActStep step : history) {
                context.append("- [").append(step.toolName()).append("] ").append(step.observation()).append("\n");
            }
        }

        return aiGateway.chat(REPORT_SYSTEM_PROMPT, context.toString());
    }

    private String extractThought(String aiResponse) {
        int idx = aiResponse.indexOf("ACTION:");
        if (idx > 0) {
            return aiResponse.substring(0, idx).trim();
        }
        return aiResponse.substring(0, Math.min(200, aiResponse.length())).trim();
    }

    public AgentTaskResponse getTaskDetail(Long taskId, Long userId, boolean isAdmin) {
        AgentTask task = agentRepository.findTaskById(taskId)
                .orElseThrow(() -> BusinessException.notFound("任务不存在"));
        if (!isAdmin && !task.userId().equals(userId)) {
            throw BusinessException.forbidden("无权访问该任务");
        }

        List<AgentStep> steps = agentRepository.findStepsByTask(taskId);
        List<AgentStepResponse> stepResponses = steps.stream()
                .map(s -> new AgentStepResponse(s.stepNo(), s.thought(), s.action(), s.actionInput(), s.observation(), s.createdAt()))
                .toList();

        return new AgentTaskResponse(task.id(), task.status(), task.summary(), task.report(),
                task.errorMessage(), stepResponses, task.createdAt(), task.updatedAt());
    }

    public List<AgentTaskResponse> listTasks(Long userId, boolean isAdmin, String status, int page, int size) {
        int offset = page * size;
        List<AgentTask> tasks = isAdmin
                ? agentRepository.findAllTasks(status, offset, size)
                : agentRepository.findTasksByUser(userId, status, offset, size);

        return tasks.stream().map(t -> {
            List<AgentStep> steps = agentRepository.findStepsByTask(t.id());
            List<AgentStepResponse> stepResponses = steps.stream()
                    .map(s -> new AgentStepResponse(s.stepNo(), s.thought(), s.action(), s.actionInput(), s.observation(), s.createdAt()))
                    .toList();
            return new AgentTaskResponse(t.id(), t.status(), t.summary(), t.report(),
                    t.errorMessage(), stepResponses, t.createdAt(), t.updatedAt());
        }).toList();
    }

    public PageResponse<AgentTaskResponse> listTasksWithTotal(Long userId, boolean isAdmin, String status, int page, int size) {
        long total = isAdmin
                ? (status != null && !status.isBlank() ? agentRepository.countAllTasksByStatus(status) : agentRepository.countAllTasks())
                : (status != null && !status.isBlank() ? agentRepository.countTasksByUserAndStatus(userId, status) : agentRepository.countTasks(userId));
        List<AgentTaskResponse> items = listTasks(userId, isAdmin, status, page, size);
        return new PageResponse<>(items, total);
    }

    @Transactional
    public AgentTaskResponse retryTask(Long taskId, Long userId, boolean isAdmin) {
        AgentTask task = agentRepository.findTaskById(taskId)
                .orElseThrow(() -> BusinessException.notFound("任务不存在"));
        if (!isAdmin && !task.userId().equals(userId)) {
            throw BusinessException.forbidden("无权操作该任务");
        }

        AgentPlanRequest request = new AgentPlanRequest(
                task.goal(), task.background(), task.deadline(), task.useKnowledge(), task.outputLanguage());
        return planAsync(userId, request);
    }

    public void cancelTask(Long taskId, Long userId, boolean isAdmin) {
        AgentTask task = agentRepository.findTaskById(taskId)
                .orElseThrow(() -> BusinessException.notFound("任务不存在"));
        if (!isAdmin && !task.userId().equals(userId)) {
            throw BusinessException.forbidden("无权操作该任务");
        }
        if (!"RUNNING".equals(task.status())) {
            throw new BusinessException("只能取消 RUNNING 状态的任务");
        }
        agentRepository.updateTaskStatus(taskId, "CANCELLED");
    }

    private record ReActStep(String toolName, String input, String observation) {}

    private static final String REACT_SYSTEM_PROMPT = """
            你是一个智能任务规划 Agent。你的职责是分析用户目标，并通过调用工具来完成任务规划。

            可用工具：
            %s

            每次回复必须选择以下两种格式之一：

            1. 调用工具：
            THOUGHT: <你的思考过程>
            ACTION: <工具名称>
            INPUT: <工具输入>

            2. 任务完成：
            DONE: <最终总结和建议>

            规则：
            - 每次只调用一个工具
            - 根据上一步的观察结果决定下一步行动
            - 如果已有足够信息来完成规划，直接输出 DONE
            - 使用中文回复
            """;

    private static final String REPORT_SYSTEM_PROMPT = """
            你是一个专业的规划报告生成专家。请根据用户的目标、分析结果和 Agent 执行记录，
            生成一份结构清晰、可执行的规划报告。

            报告应包含：
            1. 目标概述
            2. 当前现状分析
            3. 分阶段执行计划（含时间节点）
            4. 关键行动项清单
            5. 风险提示和应对建议

            使用 Markdown 格式，用中文回复。
            """;
}
