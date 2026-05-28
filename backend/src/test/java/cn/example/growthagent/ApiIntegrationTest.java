package cn.example.growthagent;

import cn.example.growthagent.dto.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 核心 API 集成测试
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper mapper;

    private static String adminToken;
    private static Long adminUserId;
    private static Long documentId;
    private static Long taskId;

    // ========== 用户与权限 ==========

    @Test
    @Order(1)
    void register_firstUser_becomesAdmin() {
        var req = new RegisterRequest("admin", "管理员", "password123");
        var resp = rest.postForEntity("/api/auth/register", req, JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        JsonNode data = resp.getBody().path("data");
        assertEquals("ADMIN", data.path("role").asText());
        adminToken = data.path("token").asText();
        adminUserId = data.path("userId").asLong();
        assertNotNull(adminToken);
    }

    @Test
    @Order(2)
    void register_secondUser_becomesUser() {
        var req = new RegisterRequest("testuser", "测试用户", "password123");
        var resp = rest.postForEntity("/api/auth/register", req, JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals("USER", resp.getBody().path("data").path("role").asText());
    }

    @Test
    @Order(3)
    void me_returnsCurrentUser() {
        HttpHeaders headers = authHeaders();
        var resp = rest.exchange("/api/auth/me", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals("admin", resp.getBody().path("data").path("username").asText());
    }

    @Test
    @Order(4)
    void me_withoutToken_returns401() {
        var resp = rest.getForEntity("/api/auth/me", JsonNode.class);
        assertEquals(401, resp.getStatusCode().value());
    }

    @Test
    @Order(5)
    void admin_canListUsers() {
        HttpHeaders headers = authHeaders();
        var resp = rest.exchange("/api/auth/users", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().path("data").isArray());
        assertTrue(resp.getBody().path("data").size() >= 1);
    }

    // ========== 知识库 ==========

    @Test
    @Order(10)
    void knowledge_createDocument() {
        HttpHeaders headers = authHeaders();
        var req = new KnowledgeDocRequest("Java 面试指南", "这是一份 Java 面试的核心知识点，包含 JVM、并发、Spring 等内容。");
        var resp = rest.exchange("/api/knowledge/documents", HttpMethod.POST, new HttpEntity<>(req, headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        documentId = resp.getBody().path("data").path("id").asLong();
        assertTrue(documentId > 0);
    }

    @Test
    @Order(11)
    void knowledge_listDocuments() {
        HttpHeaders headers = authHeaders();
        var resp = rest.exchange("/api/knowledge/documents", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().path("data").isArray());
    }

    @Test
    @Order(12)
    void knowledge_getDocument() {
        HttpHeaders headers = authHeaders();
        var resp = rest.exchange("/api/knowledge/documents/" + documentId, HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals("Java 面试指南", resp.getBody().path("data").path("title").asText());
    }

    @Test
    @Order(13)
    void knowledge_search() {
        HttpHeaders headers = authHeaders();
        var req = Map.of("query", "JVM 面试");
        var resp = rest.exchange("/api/knowledge/search", HttpMethod.POST, new HttpEntity<>(req, headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
    }

    // ========== MCP ==========

    @Test
    @Order(20)
    void mcp_toolsList() {
        var req = Map.of("jsonrpc", "2.0", "id", "1", "method", "tools/list", "params", Map.of());
        var resp = rest.exchange("/api/mcp", HttpMethod.POST, new HttpEntity<>(req, authHeaders()), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().path("result").path("tools").isArray());
    }

    @Test
    @Order(21)
    void mcp_toolsCall() {
        var req = Map.of(
                "jsonrpc", "2.0",
                "id", "2",
                "method", "tools/call",
                "params", Map.of(
                        "name", "task_planner",
                        "arguments", Map.of("input", "目标：学习 Java 后端开发\n背景：零基础\n截止日期：3个月")
                )
        );
        var resp = rest.exchange("/api/mcp", HttpMethod.POST, new HttpEntity<>(req, authHeaders()), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
    }

    // ========== Agent 规划 ==========

    @Test
    @Order(30)
    void agent_planSync() {
        HttpHeaders headers = authHeaders();
        var req = new AgentPlanRequest("转行做 Java 后端开发", "目前是前端开发者，有3年经验", "6个月", false, "zh-CN");
        var resp = rest.exchange("/api/agent/plan", HttpMethod.POST, new HttpEntity<>(req, headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        JsonNode data = resp.getBody().path("data");
        assertEquals("COMPLETED", data.path("status").asText());
        taskId = data.path("taskId").asLong();
        assertNotNull(data.path("report").asText());
    }

    @Test
    @Order(31)
    void agent_planAsync() {
        HttpHeaders headers = authHeaders();
        var req = new AgentPlanRequest("学习机器学习", "有 Python 基础", "12个月", false, "zh-CN");
        var resp = rest.exchange("/api/agent/plan/async", HttpMethod.POST, new HttpEntity<>(req, headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        String status = resp.getBody().path("data").path("status").asText();
        assertTrue("RUNNING".equals(status) || "COMPLETED".equals(status));
    }

    @Test
    @Order(32)
    void agent_listTasks() {
        HttpHeaders headers = authHeaders();
        var resp = rest.exchange("/api/agent/tasks?page=0&size=10", HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().path("data").path("items").isArray());
    }

    @Test
    @Order(33)
    void agent_getTaskDetail() {
        HttpHeaders headers = authHeaders();
        var resp = rest.exchange("/api/agent/tasks/" + taskId, HttpMethod.GET, new HttpEntity<>(headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals(taskId.longValue(), resp.getBody().path("data").path("taskId").asLong());
    }

    @Test
    @Order(34)
    void agent_cancelCompletedTask_shouldFail() {
        HttpHeaders headers = authHeaders();
        var resp = rest.exchange("/api/agent/tasks/" + taskId + "/cancel", HttpMethod.POST, new HttpEntity<>(headers), JsonNode.class);
        // COMPLETED 任务不能取消，应返回 400
        assertTrue(resp.getStatusCode().value() >= 400);
    }

    // ========== 对话 ==========

    @Test
    @Order(40)
    void chat_sendMessage() {
        HttpHeaders headers = authHeaders();
        var req = new ChatRequest(null, "我想转行做后端开发，有什么建议？", false);
        var resp = rest.exchange("/api/chat", HttpMethod.POST, new HttpEntity<>(req, headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(resp.getBody().path("data").path("answer").asText());
        assertTrue(resp.getBody().path("data").path("conversationId").asLong() > 0);
    }

    @Test
    @Order(41)
    void chat_withKnowledge() {
        HttpHeaders headers = authHeaders();
        var req = new ChatRequest(null, "Java 面试需要准备什么？", true);
        var resp = rest.exchange("/api/chat", HttpMethod.POST, new HttpEntity<>(req, headers), JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
    }

    // ========== Health ==========

    @Test
    @Order(99)
    void health_check() {
        var resp = rest.getForEntity("/api/health", JsonNode.class);
        assertEquals(200, resp.getStatusCode().value());
        assertEquals("UP", resp.getBody().path("data").path("status").asText());
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(adminToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
