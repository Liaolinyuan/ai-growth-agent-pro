import { useState, useRef, useEffect } from 'react';
import { Input, Button, Switch, Typography, Card, Space, Spin, List, Popconfirm, message } from 'antd';
import { SendOutlined, PlusOutlined, DeleteOutlined, EditOutlined } from '@ant-design/icons';
import { chatApi } from '../api/client';
import MarkdownRenderer from '../components/MarkdownRenderer';

const { Text } = Typography;

interface Message {
  role: 'user' | 'assistant';
  content: string;
  time?: string;
}

interface Conversation {
  id: number;
  title: string;
  createdAt: string;
  updatedAt: string;
}

export default function Chat() {
  const [messages, setMessages] = useState<Message[]>([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [useKnowledge, setUseKnowledge] = useState(false);
  const [conversationId, setConversationId] = useState<number | null>(null);
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [editTitle, setEditTitle] = useState('');
  const messagesEndRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  useEffect(() => {
    loadConversations();
  }, []);

  const loadConversations = async () => {
    try {
      const res = await chatApi.listConversations();
      setConversations(res.data.data || []);
    } catch {
      // ignore
    }
  };

  const loadConversation = async (id: number) => {
    try {
      const res = await chatApi.getConversation(id);
      const data = res.data.data;
      setConversationId(id);
      setMessages(data.messages.map((m: any) => ({ role: m.role, content: m.content, time: m.createdAt })));
    } catch {
      message.error('加载会话失败');
    }
  };

  const sendMessage = () => {
    const text = input.trim();
    if (!text || loading) return;

    const userMsg: Message = { role: 'user', content: text };
    setMessages((prev) => [...prev, userMsg]);
    setInput('');
    setLoading(true);

    let assistantContent = '';
    setMessages((prev) => [...prev, { role: 'assistant', content: '' }]);

    chatApi.stream(
      conversationId,
      text,
      useKnowledge,
      (chunk) => {
        assistantContent += chunk;
        const content = assistantContent;
        setMessages((prev) => {
          const updated = [...prev];
          updated[updated.length - 1] = { role: 'assistant', content };
          return updated;
        });
      },
      (convId) => {
        setConversationId(convId);
        setLoading(false);
        loadConversations();
      },
      (err) => {
        assistantContent += err || '\n请求失败，请重试。';
        setMessages((prev) => {
          const updated = [...prev];
          updated[updated.length - 1] = { role: 'assistant', content: assistantContent };
          return updated;
        });
        setLoading(false);
      },
    );
  };

  const newChat = () => {
    setMessages([]);
    setConversationId(null);
  };

  const deleteConv = async (id: number) => {
    try {
      await chatApi.deleteConversation(id);
      if (conversationId === id) newChat();
      loadConversations();
    } catch {
      message.error('删除失败');
    }
  };

  const renameConv = async (id: number) => {
    if (!editTitle.trim()) return;
    try {
      await chatApi.renameConversation(id, editTitle.trim());
      setEditingId(null);
      loadConversations();
    } catch {
      message.error('重命名失败');
    }
  };

  return (
    <div style={{ display: 'flex', height: 'calc(100vh - 160px)' }}>
      {/* 会话列表侧边栏 */}
      <div style={{ width: 240, marginRight: 16, display: 'flex', flexDirection: 'column' }}>
        <Button type="primary" icon={<PlusOutlined />} block onClick={newChat} style={{ marginBottom: 8 }}>
          新建对话
        </Button>
        <Card bodyStyle={{ padding: 8, overflow: 'auto', flex: 1 }} style={{ flex: 1 }}>
          <List
            size="small"
            dataSource={conversations}
            locale={{ emptyText: '暂无会话' }}
            renderItem={(item) => (
              <List.Item
                style={{
                  cursor: 'pointer',
                  background: conversationId === item.id ? '#e6f4ff' : undefined,
                  borderRadius: 6,
                  padding: '6px 8px',
                  marginBottom: 4,
                }}
                onClick={() => loadConversation(item.id)}
                actions={
                  editingId === item.id
                    ? []
                    : [
                        <EditOutlined
                          key="edit"
                          onClick={(e) => {
                            e.stopPropagation();
                            setEditingId(item.id);
                            setEditTitle(item.title);
                          }}
                        />,
                        <Popconfirm
                          key="del"
                          title="确定删除此会话？"
                          onConfirm={(e) => {
                            e?.stopPropagation();
                            deleteConv(item.id);
                          }}
                          onCancel={(e) => e?.stopPropagation()}
                        >
                          <DeleteOutlined
                            onClick={(e) => e.stopPropagation()}
                            style={{ color: '#ff4d4f' }}
                          />
                        </Popconfirm>,
                      ]
                }
              >
                {editingId === item.id ? (
                  <Input
                    size="small"
                    value={editTitle}
                    onChange={(e) => setEditTitle(e.target.value)}
                    onPressEnter={() => renameConv(item.id)}
                    onBlur={() => renameConv(item.id)}
                    autoFocus
                    onClick={(e) => e.stopPropagation()}
                  />
                ) : (
                  <Text ellipsis style={{ maxWidth: 140 }}>
                    {item.title}
                  </Text>
                )}
              </List.Item>
            )}
          />
        </Card>
      </div>

      {/* 聊天主区域 */}
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <Typography.Title level={4} style={{ margin: 0 }}>AI 对话</Typography.Title>
          <Space>
            <Text>知识库增强</Text>
            <Switch checked={useKnowledge} onChange={setUseKnowledge} />
          </Space>
        </div>

        <Card style={{ flex: 1, overflow: 'auto', marginBottom: 16 }} bodyStyle={{ padding: 16 }}>
          {messages.length === 0 && (
            <div style={{ textAlign: 'center', padding: 60, color: '#999' }}>
              <Text type="secondary">输入你的问题，AI 将为你提供求职和学习规划建议</Text>
            </div>
          )}
          {messages.map((msg, i) => (
            <div key={i} style={{ marginBottom: 16, display: 'flex', justifyContent: msg.role === 'user' ? 'flex-end' : 'flex-start' }}>
              <div style={{
                maxWidth: '80%',
                padding: '12px 16px',
                borderRadius: 12,
                background: msg.role === 'user' ? '#1677ff' : '#f5f5f5',
                color: msg.role === 'user' ? '#fff' : '#333',
              }}>
                {msg.role === 'assistant' ? (
                  <MarkdownRenderer content={msg.content} />
                ) : (
                  <div>{msg.content}</div>
                )}
              </div>
            </div>
          ))}
          {loading && (
            <div style={{ textAlign: 'center', padding: 16 }}>
              <Spin tip="思考中..." />
            </div>
          )}
          <div ref={messagesEndRef} />
        </Card>

        <div style={{ display: 'flex', gap: 8 }}>
          <Input.TextArea
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="输入消息... (Enter 发送，Shift+Enter 换行)"
            autoSize={{ minRows: 1, maxRows: 4 }}
            onPressEnter={(e) => {
              if (!e.shiftKey) {
                e.preventDefault();
                sendMessage();
              }
            }}
          />
          <Button type="primary" icon={<SendOutlined />} onClick={sendMessage} loading={loading}>
            发送
          </Button>
        </div>
      </div>
    </div>
  );
}
