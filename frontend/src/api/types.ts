/** 统一 API 响应 */
export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
}

/** 分页响应 */
export interface PageResponse<T> {
  items: T[];
  total: number;
}

/** 用户 */
export interface User {
  id: number;
  username: string;
  displayName: string;
  role: string;
  createdAt?: string;
}

/** 登录响应 */
export interface LoginResponse {
  token: string;
  userId: number;
  username: string;
  displayName: string;
  role: string;
}

/** 会话 */
export interface Conversation {
  id: number;
  title: string;
  createdAt: string;
  updatedAt: string;
}

/** 会话消息 */
export interface ConversationMessage {
  id: number;
  role: 'user' | 'assistant';
  content: string;
  createdAt: string;
}

/** 会话详情 */
export interface ConversationDetail {
  id: number;
  title: string;
  messages: ConversationMessage[];
  createdAt: string;
  updatedAt: string;
}

/** 聊天响应 */
export interface ChatResponse {
  conversationId: number;
  answer: string;
  createdAt: string;
}

/** 知识库文档 */
export interface KnowledgeDocument {
  id: number;
  userId: number;
  title: string;
  sourceType: string;
  fileName: string | null;
  chunkCount: number;
  createdAt: string;
}

/** 知识库搜索结果 */
export interface KnowledgeSearchResult {
  documentId: number;
  title: string;
  chunkNo: number;
  content: string;
  score: number;
}

/** Agent 执行步骤 */
export interface AgentStep {
  stepNo: number;
  thought: string;
  action: string;
  actionInput: string;
  observation: string;
  createdAt: string;
}

/** Agent 任务 */
export interface AgentTask {
  taskId: number;
  status: 'RUNNING' | 'COMPLETED' | 'FAILED' | 'CANCELLED';
  summary: string | null;
  report: string | null;
  errorMessage: string | null;
  steps: AgentStep[];
  createdAt: string;
  updatedAt: string;
}

/** AI 提供商 */
export interface AiProvider {
  id: number;
  name: string;
  providerType: string;
  baseUrl: string;
  apiKey: string;
  chatModel: string;
  embeddingModel: string | null;
  embeddingDimensions: number;
  temperature: number;
  timeoutSeconds: number;
  isActive: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface AiProviderTestResult {
  success: boolean;
  message: string;
  provider: string;
  model: string;
  elapsedMs: number;
}
