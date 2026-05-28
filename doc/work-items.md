# AI Growth Agent Pro — 待完成工作项清单

> 当前状态：全部 18 项工作已完成，系统已达到生产可用状态。

## 进度总览

| 编号 | 工作项 | 状态 |
|------|--------|------|
| 1 | AI 流式对话 | ✅ 已完成 |
| 2 | 会话历史持久化 | ✅ 已完成 |
| 3 | 密码认证 + JWT | ✅ 已完成 |
| 4 | Agent ReAct 循环改造 | ✅ 已完成 |
| 5 | @Transactional 事务管理 | ✅ 已完成 |
| 6 | XSS 防护 | ✅ 已完成 |
| 7 | Redis 缓存接入 | ✅ 已完成 |
| 8 | 前端 TypeScript 类型定义 | ✅ 已完成 |
| 9 | ErrorBoundary + 404 | ✅ 已完成 |
| 10 | MCP 结构化 schema | ✅ 已完成 |
| 11 | Dashboard 统计修正 | ✅ 已完成 |
| 12 | 用户信息实时刷新 | ✅ 已完成 |
| 13 | 前后端单元测试 | ✅ 已完成 |
| 14 | 异步任务完成通知 | ✅ 已完成 |
| 15 | 文件存储方案改造 | ✅ 已完成 |
| 16 | 审计日志 | ✅ 已完成 |
| 17 | 管理员路由守卫 | ✅ 已完成 |
| 18 | CI/CD + 生产 Docker | ✅ 已完成 |

---

## 一、核心功能修复（P0）

### 1. 实现真正的 AI 流式对话 ✅
- **现状**：后端 `/api/chat/stream` 只是同步调用后把结果切成 20 字符/30ms 的假流式；前端 Chat 页面完全没有接入 SSE，用的是同步请求
- **目标**：
  - 后端对接 OpenAI streaming API（`stream: true`），逐 token 通过 SSE 推送给前端
  - 前端使用 `EventSource` 或 `fetch + ReadableStream` 接收，实现逐字渲染效果
  - 保留同步 `/api/chat` 接口作为降级方案
- **涉及文件**：
  - 后端：`ChatController.java`、`ChatService.java`、`OpenAiGateway.java`、`AiGateway.java`
  - 前端：`pages/Chat.tsx`、`api/client.ts`

### 2. 会话历史持久化 ✅
- **现状**：后端 `conversations` / `conversation_messages` 表已建好，但前端没有会话列表，刷新页面或清空后对话永久丢失
- **目标**：
  - 后端补充 `GET /api/conversations`（会话列表）、`GET /api/conversations/{id}`（会话详情）、`DELETE /api/conversations/{id}`（删除会话）、`PUT /api/conversations/{id}`（重命名）
  - 前端新增会话历史侧边栏或独立页面，支持列表展示、切换、删除、重命名
  - Chat 页面支持从历史会话恢复上下文
- **涉及文件**：
  - 后端：`ChatController.java`、`ChatService.java`、`ConversationRepository.java`
  - 前端：`pages/Chat.tsx`（或新增 `components/ConversationList.tsx`）、`api/client.ts`

### 3. 密码认证 + JWT + 登录限流
- **现状**：纯 token 自动注册，无密码，任何人知道用户名就能登录；Token 明文存储
- **目标**：
  - 用户表增加 `password_hash` 列（Flyway migration V2）
  - 注册时设置密码，登录时校验密码（bcrypt）
  - 登录成功后签发 JWT，前端存储 JWT 并在请求头携带
  - 登录接口增加频率限制（Redis 实现，如 5 次/分钟）
- **涉及文件**：
  - 后端：`AuthController.java`、`AuthService.java`、`UserRepository.java`、新增 `JwtUtil.java`、新增 Flyway 迁移
  - 前端：`pages/Login.tsx`、`store/authStore.ts`、`api/client.ts`

### 4. Agent ReAct 循环改造为真正的自主决策
- **现状**：`AgentService` 的"目标分析"步骤只是字符串拼接；ReAct 循环是固定的 3-4 步流水线，不根据 observation 动态调整 action
- **目标**：
  - `analyzeGoal()` 改为调用 AI 进行真实的目标分析与拆解
  - ReAct 循环改为真正的 while 循环：AI 根据当前 observation 自主选择下一步 action（调用哪个 tool），直到判定任务完成或达到最大步数
  - 增加最大步数限制（防止无限循环）
  - 每一步的 thought/action/observation 实时写入数据库
- **涉及文件**：
  - 后端：`AgentService.java`、`AiGateway.java`（需要支持 function calling / tool choice）

### 5. 后端事务管理 ✅
- **现状**：`@Transactional` 零使用，多步操作（如创建知识文档 + 插入分块、创建任务 + 添加步骤）不在事务中，中途失败会导致数据不一致
- **目标**：
  - 所有多步写操作的方法添加 `@Transactional`
  - 重点：`KnowledgeService.createDocument()`、`KnowledgeService.uploadFile()`、`AgentService` 的任务创建与步骤写入
- **涉及文件**：
  - 后端：`KnowledgeService.java`、`AgentService.java`、`ChatService.java`

### 6. Markdown 渲染 XSS 防护 ✅
- **现状**：前端多处使用 `dangerouslySetInnerHTML` 直接渲染 AI 返回的 markdown，无 sanitize，存在 XSS 风险
- **目标**：
  - 引入 `dompurify` 库，所有 markdown 渲染前先做 sanitize
  - 统一封装 `MarkdownRenderer` 组件
- **涉及文件**：
  - 前端：`pages/Chat.tsx`、`pages/Planning.tsx`、`pages/Tasks.tsx`，新增 `components/MarkdownRenderer.tsx`

---

## 二、重要功能补全（P1）

### 7. Redis 缓存接入
- **现状**：配置了 Redis 但代码中零使用
- **目标**：
  - 对话上下文缓存（减少频繁 DB 查询最近 N 条消息）
  - Embedding 缓存（相同文本不重复调用 embedding API）
  - API 限流（登录接口防刷）
  - 用户 session / token 黑名单（登出时失效 token）
- **涉及文件**：
  - 后端：`ChatService.java`、`KnowledgeService.java`、`AuthController.java`，新增 `RedisService.java`

### 8. 前端 TypeScript API 类型定义
- **现状**：所有 API 返回值都是 `any`，无类型安全
- **目标**：
  - 定义所有 API 响应的 TypeScript interface/type
  - API service 函数返回值使用泛型约束
- **涉及文件**：
  - 前端：`api/client.ts`，新增 `api/types.ts`

### 9. 前端 ErrorBoundary + 404 页面 ✅
- **现状**：组件崩溃导致白屏，未知路由显示空白
- **目标**：
  - 根级 `ErrorBoundary` 包裹，崩溃时显示友好错误页
  - 添加 `*` 通配路由，渲染 404 页面
- **涉及文件**：
  - 前端：`App.tsx`，新增 `pages/NotFound.tsx`、`components/ErrorBoundary.tsx`

### 10. MCP 结构化工具 schema + SSE 传输
- **现状**：所有工具 schema 都是通用的 `{input: string}`；McpClient 只支持 HTTP POST
- **目标**：
  - `AgentTool` 接口增加 `inputSchema()` 方法，每个 tool 返回结构化 JSON Schema
  - `McpServer` 的 `tools/list` 返回真实的参数描述
  - `McpClient` 增加 SSE 和 stdio 传输支持
- **涉及文件**：
  - 后端：`AgentTool.java`、`McpServer.java`、`McpClient.java`、所有 Tool 实现类

### 11. Dashboard 统计数据修正 ✅
- **现状**：任务数只取第一页数组长度（最多5），知识文档数也是取列表长度
- **目标**：
  - 后端 `GET /api/agent/tasks` 响应中返回 `total` 总数
  - 前端 Dashboard 使用 `total` 字段展示，而非 `.length`
- **涉及文件**：
  - 后端：`AgentController.java`、`AgentRepository.java`
  - 前端：`pages/Dashboard.tsx`

### 12. 用户信息实时刷新
- **现状**：`authApi.me()` 已定义但从未调用，角色变更后需重新登录才能生效
- **目标**：
  - App 初始化时调用 `authApi.me()` 刷新用户信息
  - 管理员修改角色后，目标用户下次请求时自动刷新
- **涉及文件**：
  - 前端：`App.tsx`、`store/authStore.ts`

### 13. 异步规划任务完成通知
- **现状**：异步规划返回 task ID 后无任何通知，用户必须手动去任务历史查看
- **目标**：
  - 前端在异步任务提交后开始轮询或建立 SSE 连接
  - 任务完成时弹出通知（Ant Design Notification）或状态徽标更新
- **涉及文件**：
  - 前端：`pages/Planning.tsx`、`pages/Tasks.tsx`

---

## 三、质量与安全加固（P2）

### 14. 管理员路由守卫
- **现状**：前端 `/users` 路由无保护，任何已认证用户可访问，仅客户端视觉拦截
- **目标**：
  - 前端路由层增加 admin 守卫，非 admin 直接 redirect
  - 后端 admin 接口统一鉴权（已有部分，需确认一致性）
- **涉及文件**：
  - 前端：`App.tsx`
  - 后端：`WebConfig.java`、各 Controller

### 15. 前后端单元测试
- **现状**：后端只有集成测试，无 Service/Repository 单元测试；前端零测试
- **目标**：
  - 后端：每个 Service 编写单元测试（mock Repository），每个 Repository 编写数据层测试
  - 前端：关键页面编写组件测试（React Testing Library）
  - 补充文件上传的集成测试
- **涉及文件**：
  - 后端：`src/test/` 下新增多个测试类
  - 前端：新增 `__tests__/` 目录

### 16. 文件存储方案改造
- **现状**：上传的文件内容直接存数据库 TEXT 字段，大文件会撑爆数据库
- **目标**：
  - 文件存储到磁盘或 OSS（如 MinIO / 阿里云 OSS）
  - 数据库只存文件路径/URL
  - 支持文件下载接口
- **涉及文件**：
  - 后端：`KnowledgeService.java`、`KnowledgeController.java`、新增 `FileStorageService.java`

### 17. 操作审计日志
- **现状**：无任何操作日志记录
- **目标**：
  - 新增 `audit_logs` 表（操作人、操作类型、目标资源、IP、时间）
  - 通过 AOP 拦截关键操作（登录、角色变更、文档删除、任务取消等）
- **涉及文件**：
  - 后端：新增 `AuditLogAspect.java`、`AuditLogService.java`、Flyway 迁移

---

## 四、运维与工程化（P3）

### 18. CI/CD 配置 + 生产环境 Docker 优化
- **现状**：无 CI/CD 配置；docker-compose 只有开发配置
- **目标**：
  - GitHub Actions：代码检查 → 测试 → 构建镜像 → 推送仓库
  - 生产 docker-compose：环境变量分离、健康检查、资源限制、日志收集
  - 前端 Nginx 配置优化（gzip、缓存、SPA fallback）

---

## 五、工作项依赖关系

```
密码认证(3) ──→ Redis缓存(7) ──→ API限流
     │
     └──→ 管理员路由守卫(14)

流式对话(1) ──→ 前端SSE接入 ──→ 会话历史(2)

Agent改造(4) ──→ 需要 function calling 支持
     │
     └──→ MCP schema(10)

事务管理(5) ──→ 无依赖，可立即开始
XSS防护(6) ──→ 无依赖，可立即开始
Dashboard(11) ──→ 无依赖，可立即开始
```

## 六、建议执行顺序

1. **第一批**（可并行）：事务管理(5)、XSS防护(6)、Dashboard修正(11)、ErrorBoundary+404(9)
2. **第二批**：流式对话(1)、会话历史(2)
3. **第三批**：密码认证(3) + Redis(7)
4. **第四批**：Agent ReAct 改造(4) + MCP schema(10)
5. **第五批**：前端类型(8)、用户信息刷新(12)、异步通知(13)、管理员守卫(14)
6. **第六批**：单元测试(15)、文件存储(16)、审计日志(17)、CI/CD(18)
