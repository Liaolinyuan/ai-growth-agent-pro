# AI Growth Agent Pro

面向 Java 全栈学习的开源 AI Agent + RAG 系统。项目用一套完整业务场景串联 Spring Boot、PostgreSQL/pgvector、Redis、React、TypeScript、Docker、CI 和大模型接入，适合作为 Java 全栈进阶、AI 应用工程化和作品集项目参考。

## 项目定位

AI Growth Agent Pro 聚焦学习规划、求职准备和职业成长场景。用户可以通过多轮对话、知识库检索和 Agent 任务编排生成学习路线、求职方案、阶段计划和 Markdown 报告。

这个项目不是一个只展示页面的 Demo，而是一个可运行、可测试、可 Docker 部署的全栈系统：

- 登录注册、JWT 鉴权、管理员角色。
- 多模型配置，支持 OpenAI 兼容协议和 Anthropic 兼容协议。
- SSE 流式 AI 对话。
- 知识库上传、切分、向量化、pgvector 检索。
- Agent 规划任务、异步执行、任务历史和重试。
- React 管理后台、Ant Design 组件、Zustand 状态管理。
- Flyway 数据库迁移、Testcontainers 集成测试、GitHub Actions CI。

## 技术栈

| 层级 | 技术 |
| --- | --- |
| 后端 | Java 21, Spring Boot 3.5, Spring MVC, Validation, AOP |
| 数据库 | PostgreSQL 16, pgvector, Flyway |
| 缓存 | Redis |
| AI 接入 | OpenAI Compatible API, Anthropic Compatible API, Mock Provider |
| 知识库 | PDFBox, Apache POI, RAG, 向量检索 |
| 安全 | JWT, BCrypt, 角色权限, 登录失败限流 |
| 前端 | React 18, TypeScript, Vite, Ant Design, Zustand |
| 部署 | Docker, Docker Compose, Nginx |
| 测试 | JUnit 5, Testcontainers, Vitest |
| CI | GitHub Actions |

## 架构概览

```text
React/Vite/Ant Design
        |
        | HTTP + SSE
        v
Spring Boot API
  |      |       |
  |      |       +-- AI Provider Gateway
  |      |             |-- OpenAI Compatible
  |      |             |-- Anthropic Compatible
  |      |             +-- Mock
  |      |
  |      +-- Redis Cache / Token Blacklist
  |
  +-- PostgreSQL + pgvector
        |-- Users / Conversations
        |-- Knowledge Documents / Chunks
        +-- Agent Tasks / Steps
```

## 功能模块

| 模块 | 路由 | 说明 |
| --- | --- | --- |
| 工作台 | `/` | 项目概览、技术栈、学习路线、快捷入口 |
| AI 对话 | `/chat` | 多轮对话、SSE 流式响应、知识库增强 |
| 智能规划 | `/planning` | 生成学习/求职/成长计划，支持同步和异步任务 |
| 任务历史 | `/tasks` | 任务列表、状态筛选、详情、重试和取消 |
| 知识库 | `/knowledge` | 文档创建、文件上传、搜索和删除 |
| 用户管理 | `/users` | 管理员查看用户、调整角色 |
| 模型设置 | `/settings` | 管理模型提供商、激活模型、测试连接 |

## 本地开发

### 前置条件

- JDK 21+
- Node.js 20+
- Docker Desktop

### 1. 启动数据库和 Redis

```bash
docker compose up -d postgres redis
```

### 2. 启动后端

```bash
cd backend
./mvnw spring-boot:run
```

后端默认地址：`http://localhost:8080`

### 3. 启动前端

```bash
cd frontend
npm ci
npm run dev
```

前端默认地址：`http://localhost:5173`

### 4. 创建管理员

系统第一个注册用户会自动成为管理员。

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","displayName":"管理员","password":"admin123456"}'
```

## Docker 一键启动

```bash
cp .env.example .env
# 修改 .env 中的数据库密码、Redis 密码、JWT Secret 和可选 AI Key
docker compose up --build
```

- 前端：`http://localhost:3000`
- 后端：`http://localhost:8080`
- API 文档：`http://localhost:8080/doc.html`

## 模型配置

管理员登录后进入“模型设置”页面添加模型提供商。支持：

- Mock：无需 API Key，适合本地开发。
- OpenAI Compatible：OpenAI、DeepSeek、通义千问兼容模式、Ollama 等。
- Anthropic Compatible：Anthropic、小米 MiMo 等。

页面支持：

- 添加/编辑模型。
- 激活当前模型。
- 测试连接。
- API Key 列表脱敏展示。

## 环境变量

| 变量 | 说明 |
| --- | --- |
| `POSTGRES_DB` | PostgreSQL 数据库名 |
| `POSTGRES_USER` | PostgreSQL 用户 |
| `POSTGRES_PASSWORD` | PostgreSQL 密码 |
| `REDIS_PASSWORD` | Redis 密码，生产环境必填 |
| `AGENT_JWT_SECRET` | JWT 签名密钥，生产环境必须替换 |
| `AGENT_JWT_EXPIRATION_HOURS` | JWT 过期小时数 |
| `CORS_ALLOWED_ORIGINS` | 允许访问 API 的前端源，逗号分隔 |
| `AI_PROVIDER` | 默认模型提供商，首次启动可用 `mock` |
| `AI_BASE_URL` | 默认模型 API 地址 |
| `AI_API_KEY` | 默认模型 API Key |
| `AI_MODEL` | 默认聊天模型 |
| `AI_EMBEDDING_MODEL` | 默认向量模型 |
| `STORAGE_UPLOAD_DIR` | 上传文件目录 |

## 测试

后端：

```bash
cd backend
./mvnw test
```

前端：

```bash
cd frontend
npm run test -- --run
npm run build
```

## 适合学习的工程点

- Spring Boot 分层架构：Controller / Service / Repository / DTO。
- JWT 鉴权和角色权限控制。
- Flyway 管理数据库迁移。
- PostgreSQL + pgvector 构建 RAG 检索。
- Redis 缓存、登录限流和 token 黑名单。
- 大模型网关设计：OpenAI 和 Anthropic 协议适配。
- SSE 流式响应和前端增量渲染。
- React + Ant Design 管理后台设计。
- Docker Compose 本地和生产部署。
- Testcontainers 做真实数据库集成测试。

## 生产化注意事项

当前项目是 production-oriented 的学习型开源项目。正式生产使用前建议继续增强：

- 使用更完整的 Spring Security 安全链路。
- 将 JWT 从 localStorage 迁移到 HttpOnly Cookie 或引入更严格的 XSS 防护。
- 对 `ai_providers.api_key` 做数据库加密，而不仅是接口脱敏。
- 增加安装向导、邀请码或关闭公开注册。
- 完善审计日志、指标监控、异常告警和限流。
- 为 Agent 工具调用引入 JSON Schema 和更严格的执行沙箱。

## 开源协议

MIT License. See [LICENSE](LICENSE).
