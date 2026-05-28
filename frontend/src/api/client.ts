import axios, { type AxiosResponse } from 'axios';
import type {
  ApiResponse,
  PageResponse,
  LoginResponse,
  User,
  Conversation,
  ConversationDetail,
  ChatResponse,
  KnowledgeDocument,
  KnowledgeSearchResult,
  AgentTask,
  AiProvider,
  AiProviderTestResult,
} from './types';

const client = axios.create({
  baseURL: '/api',
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' },
});

// 请求拦截：自动注入 JWT
client.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers['Authorization'] = `Bearer ${token}`;
  }
  return config;
});

// 响应拦截：401 自动跳转登录（避免在登录页重复跳转）
client.interceptors.response.use(
  (res) => res,
  (err) => {
    if (err.response?.status === 401 && !window.location.pathname.startsWith('/login')) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      window.location.href = '/login';
    }
    return Promise.reject(err);
  }
);

export default client;

const processSseEvent = (
  rawEvent: string,
  onChunk: (text: string) => void,
  onDone: (conversationId: number) => void,
) => {
  const lines = rawEvent.split(/\r?\n/);
  let eventType = 'message';
  const dataLines: string[] = [];

  for (const line of lines) {
    if (line.startsWith('event:')) {
      eventType = line.slice(6).trim();
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).replace(/^ /, ''));
    }
  }

  const data = dataLines.join('\n');
  if (!data) return false;
  if (eventType === 'done') {
    try {
      const parsed = JSON.parse(data);
      onDone(parsed.conversationId);
    } catch {
      onDone(0);
    }
    return true;
  }
  onChunk(data);
  return false;
};

// ===== Auth =====
export const authApi = {
  register: (username: string, displayName: string, password: string) =>
    client.post<ApiResponse<LoginResponse>>('/auth/register', { username, displayName, password }),
  login: (username: string, password: string) =>
    client.post<ApiResponse<LoginResponse>>('/auth/login', { username, password }),
  logout: () => client.post<ApiResponse<void>>('/auth/logout'),
  me: () => client.get<ApiResponse<User>>('/auth/me'),
  listUsers: () => client.get<ApiResponse<User[]>>('/auth/users'),
  updateRole: (userId: number, role: string) =>
    client.put<ApiResponse<void>>(`/auth/users/${userId}/role`, { role }),
};

// ===== Chat =====
export const chatApi = {
  send: (conversationId: number | null, message: string, useKnowledge: boolean) =>
    client.post<ApiResponse<ChatResponse>>('/chat', { conversationId, message, useKnowledge }),
  listConversations: () => client.get<ApiResponse<Conversation[]>>('/chat/conversations'),
  getConversation: (id: number) => client.get<ApiResponse<ConversationDetail>>(`/chat/conversations/${id}`),
  renameConversation: (id: number, title: string) =>
    client.put<ApiResponse<void>>(`/chat/conversations/${id}`, { title }),
  deleteConversation: (id: number) => client.delete<ApiResponse<void>>(`/chat/conversations/${id}`),
  /**
   * SSE 流式聊天：通过 EventSource 接收逐 token 推送
   * onChunk: 每收到一块文本时回调
   * onDone: 流结束时回调，携带 conversationId
   * onError: 错误回调
   * 返回 abort 函数
   */
  stream: (
    conversationId: number | null,
    message: string,
    useKnowledge: boolean,
    onChunk: (text: string) => void,
    onDone: (conversationId: number) => void,
    onError: (err: string) => void,
  ) => {
    const controller = new AbortController();
    const token = localStorage.getItem('token');

    fetch('/api/chat/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
      },
      body: JSON.stringify({ conversationId, message, useKnowledge }),
      signal: controller.signal,
    })
      .then(async (res) => {
        if (!res.ok) {
          onError(`请求失败: ${res.status}`);
          return;
        }
        const reader = res.body?.getReader();
        if (!reader) {
          onError('无法读取响应流');
          return;
        }
        const decoder = new TextDecoder();
        let buffer = '';
        let completed = false;

        while (true) {
          const { done, value } = await reader.read();
          if (done) {
            buffer += decoder.decode();
            break;
          }
          buffer += decoder.decode(value, { stream: true });

          const events = buffer.split(/\r?\n\r?\n/);
          buffer = events.pop() || '';
          for (const event of events) {
            completed = processSseEvent(event, onChunk, onDone);
            if (completed) return;
          }
        }

        if (buffer.trim()) {
          completed = processSseEvent(buffer, onChunk, onDone);
        }
        if (!completed) {
          onError('响应流已结束，但没有收到完成事件');
        }
      })
      .catch((err) => {
        if (err.name !== 'AbortError') {
          onError(err.message || '请求异常');
        }
      });

    return () => controller.abort();
  },
};

// ===== Knowledge =====
export const knowledgeApi = {
  list: () => client.get<ApiResponse<KnowledgeDocument[]>>('/knowledge/documents'),
  get: (id: number) => client.get<ApiResponse<KnowledgeDocument>>(`/knowledge/documents/${id}`),
  create: (title: string, content: string) =>
    client.post<ApiResponse<KnowledgeDocument>>('/knowledge/documents', { title, content }),
  upload: (title: string, file: File) => {
    const formData = new FormData();
    formData.append('title', title);
    formData.append('file', file);
    return client.post<ApiResponse<KnowledgeDocument>>('/knowledge/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  search: (query: string) => client.post<ApiResponse<KnowledgeSearchResult[]>>('/knowledge/search', { query }),
  delete: (id: number) => client.delete<ApiResponse<void>>(`/knowledge/documents/${id}`),
};

// ===== Agent =====
export const agentApi = {
  planSync: (data: { goal: string; background?: string; deadline?: string; useKnowledge: boolean }) =>
    client.post<ApiResponse<AgentTask>>('/agent/plan', data, { timeout: 180000 }),
  planAsync: (data: { goal: string; background?: string; deadline?: string; useKnowledge: boolean }) =>
    client.post<ApiResponse<AgentTask>>('/agent/plan/async', data),
  listTasks: (page = 0, size = 20, status?: string) =>
    client.get<ApiResponse<PageResponse<AgentTask>>>('/agent/tasks', { params: { page, size, status } }),
  getTask: (taskId: number) => client.get<ApiResponse<AgentTask>>(`/agent/tasks/${taskId}`),
  retryTask: (taskId: number) => client.post<ApiResponse<AgentTask>>(`/agent/tasks/${taskId}/retry`),
  cancelTask: (taskId: number) => client.post<ApiResponse<void>>(`/agent/tasks/${taskId}/cancel`),
};

// ===== Health =====
export const healthApi = {
  check: () => client.get<ApiResponse<{ status: string }>>('/health'),
};

// ===== AI Providers (Admin) =====
export const aiProviderApi = {
  list: () => client.get<ApiResponse<AiProvider[]>>('/admin/ai-providers'),
  getActive: () => client.get<ApiResponse<AiProvider>>('/admin/ai-providers/active'),
  create: (data: Omit<AiProvider, 'id' | 'isActive' | 'createdAt' | 'updatedAt'>) =>
    client.post<ApiResponse<AiProvider>>('/admin/ai-providers', data),
  update: (id: number, data: Omit<AiProvider, 'id' | 'isActive' | 'createdAt' | 'updatedAt'>) =>
    client.put<ApiResponse<AiProvider>>(`/admin/ai-providers/${id}`, data),
  delete: (id: number) => client.delete<ApiResponse<void>>(`/admin/ai-providers/${id}`),
  activate: (id: number) => client.post<ApiResponse<void>>(`/admin/ai-providers/${id}/activate`),
  test: (id: number) => client.post<ApiResponse<AiProviderTestResult>>(`/admin/ai-providers/${id}/test`),
};
