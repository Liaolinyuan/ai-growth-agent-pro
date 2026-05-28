import { useEffect, useState } from 'react';
import { Table, Button, Modal, Form, Input, Select, InputNumber, Typography, Tag, Space, Popconfirm, message } from 'antd';
import { PlusOutlined, SettingOutlined, DeleteOutlined, ApiOutlined, CheckCircleOutlined } from '@ant-design/icons';
import { aiProviderApi } from '../api/client';
import { useAuthStore } from '../store/authStore';
import type { AiProvider } from '../api/types';

const { Title } = Typography;

const PROVIDER_TYPES = [
  { label: 'OpenAI', value: 'openai' },
  { label: 'DeepSeek', value: 'deepseek' },
  { label: '小米 MiMo', value: 'xiaomi' },
  { label: 'Anthropic 兼容', value: 'anthropic' },
  { label: 'MiniMax', value: 'minimax' },
  { label: '通义千问', value: 'qwen' },
  { label: '智谱 GLM', value: 'zhipu' },
  { label: 'Ollama (本地)', value: 'ollama' },
  { label: 'Mock (测试)', value: 'mock' },
  { label: '自定义', value: 'custom' },
];

const PROVIDER_PRESETS: Record<string, { baseUrl: string; chatModel: string; embeddingModel: string }> = {
  openai: { baseUrl: 'https://api.openai.com/v1', chatModel: 'gpt-4o-mini', embeddingModel: 'text-embedding-3-small' },
  deepseek: { baseUrl: 'https://api.deepseek.com/v1', chatModel: 'deepseek-chat', embeddingModel: '' },
  xiaomi: { baseUrl: 'https://token-plan-sgp.xiaomimimo.com/anthropic', chatModel: 'mimo-v2.5-pro', embeddingModel: '' },
  anthropic: { baseUrl: 'https://api.anthropic.com', chatModel: 'claude-3-5-haiku-latest', embeddingModel: '' },
  minimax: { baseUrl: 'https://api.minimax.chat/v1', chatModel: 'MiniMax-Text-01', embeddingModel: '' },
  qwen: { baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1', chatModel: 'qwen-plus', embeddingModel: 'text-embedding-v3' },
  zhipu: { baseUrl: 'https://open.bigmodel.cn/api/paas/v4', chatModel: 'glm-4-flash', embeddingModel: 'embedding-3' },
  ollama: { baseUrl: 'http://localhost:11434/v1', chatModel: 'qwen2.5:7b', embeddingModel: 'nomic-embed-text' },
  mock: { baseUrl: 'http://localhost', chatModel: 'mock', embeddingModel: '' },
};

export default function Settings() {
  const user = useAuthStore((s) => s.user);
  const [providers, setProviders] = useState<AiProvider[]>([]);
  const [loading, setLoading] = useState(false);
  const [testingId, setTestingId] = useState<number | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [form] = Form.useForm();

  const fetchProviders = async () => {
    setLoading(true);
    try {
      const res = await aiProviderApi.list();
      setProviders(res.data.data);
    } catch {
      message.error('获取提供商列表失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { fetchProviders(); }, []);

  if (user?.role !== 'ADMIN') return <div>无权访问此页面</div>;

  const handleAdd = () => {
    setEditingId(null);
    form.resetFields();
    form.setFieldsValue({
      providerType: 'deepseek',
      temperature: 0.4,
      embeddingDimensions: 1536,
      timeoutSeconds: 60,
    });
    setModalOpen(true);
  };

  const handleEdit = (record: AiProvider) => {
    setEditingId(record.id);
    form.setFieldsValue(record);
    setModalOpen(true);
  };

  const handleSave = async () => {
    try {
      const values = await form.validateFields();
      const data = {
        name: values.name,
        providerType: values.providerType,
        baseUrl: values.baseUrl,
        apiKey: values.apiKey || '',
        chatModel: values.chatModel,
        embeddingModel: values.embeddingModel || '',
        embeddingDimensions: values.embeddingDimensions || 1536,
        temperature: values.temperature ?? 0.4,
        timeoutSeconds: values.timeoutSeconds || 60,
      };
      if (editingId) {
        await aiProviderApi.update(editingId, data);
        message.success('更新成功');
      } else {
        await aiProviderApi.create(data);
        message.success('添加成功');
      }
      setModalOpen(false);
      fetchProviders();
    } catch {
      // validation error
    }
  };

  const handleDelete = async (id: number) => {
    try {
      await aiProviderApi.delete(id);
      message.success('删除成功');
      fetchProviders();
    } catch (err: unknown) {
      const axiosErr = err as { response?: { data?: { message?: string } } };
      message.error(axiosErr.response?.data?.message || '删除失败');
    }
  };

  const handleActivate = async (id: number) => {
    try {
      await aiProviderApi.activate(id);
      message.success('已切换当前模型');
      fetchProviders();
    } catch {
      message.error('切换失败');
    }
  };

  const handleTest = async (record: AiProvider) => {
    setTestingId(record.id);
    try {
      const res = await aiProviderApi.test(record.id);
      const result = res.data.data;
      if (result.success) {
        message.success(`${result.message}（${result.elapsedMs}ms）`);
      } else {
        message.error(result.message);
      }
    } catch (err: unknown) {
      const axiosErr = err as { response?: { data?: { message?: string } } };
      message.error(axiosErr.response?.data?.message || '连接测试失败');
    } finally {
      setTestingId(null);
    }
  };

  const handleProviderTypeChange = (type: string) => {
    const preset = PROVIDER_PRESETS[type];
    if (preset) {
      form.setFieldsValue({
        baseUrl: preset.baseUrl,
        chatModel: preset.chatModel,
        embeddingModel: preset.embeddingModel,
      });
    }
  };

  const columns = [
    { title: '名称', dataIndex: 'name', key: 'name' },
    {
      title: '类型', dataIndex: 'providerType', key: 'providerType',
      render: (t: string) => PROVIDER_TYPES.find(p => p.value === t)?.label || t,
    },
    { title: '聊天模型', dataIndex: 'chatModel', key: 'chatModel' },
    {
      title: 'API Key', dataIndex: 'apiKey', key: 'apiKey',
      render: (key: string) => key ? <Tag color="blue">已配置</Tag> : <Tag>未配置</Tag>,
    },
    { title: '向量模型', dataIndex: 'embeddingModel', key: 'embeddingModel', render: (t: string) => t || '-' },
    {
      title: '状态', dataIndex: 'isActive', key: 'isActive',
      render: (active: boolean) => active ? <Tag color="green">当前使用</Tag> : <Tag>未激活</Tag>,
    },
    {
      title: '操作', key: 'actions',
      render: (_: unknown, record: AiProvider) => (
        <Space>
          {!record.isActive && (
            <Button type="primary" size="small" onClick={() => handleActivate(record.id)}>
              <SettingOutlined /> 激活
            </Button>
          )}
          <Button size="small" onClick={() => handleEdit(record)}>编辑</Button>
          <Button
            size="small"
            icon={<ApiOutlined />}
            loading={testingId === record.id}
            onClick={() => handleTest(record)}
          >
            测试连接
          </Button>
          {!record.isActive && (
            <Popconfirm title="确认删除？" onConfirm={() => handleDelete(record.id)}>
              <Button size="small" danger><DeleteOutlined /></Button>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <div>
          <Title level={4} style={{ margin: 0 }}>AI 模型设置</Title>
          <div style={{ color: '#666', marginTop: 4 }}>
            支持 OpenAI 兼容协议和 Anthropic 兼容协议，适合学习多模型接入、SSE 流式响应和 RAG 工程化配置。
          </div>
        </div>
        <Button type="primary" icon={<PlusOutlined />} onClick={handleAdd}>添加提供商</Button>
      </div>

      <Table
        columns={columns}
        dataSource={providers}
        rowKey="id"
        loading={loading}
        pagination={false}
      />

      <Modal
        title={editingId ? '编辑提供商' : '添加提供商'}
        open={modalOpen}
        onOk={handleSave}
        onCancel={() => setModalOpen(false)}
        width={600}
      >
        <Form form={form} layout="vertical">
          <Form.Item name="name" label="名称" rules={[{ required: true, message: '请输入名称' }]}>
            <Input placeholder="如：DeepSeek" />
          </Form.Item>
          <Form.Item name="providerType" label="类型" rules={[{ required: true }]}>
            <Select options={PROVIDER_TYPES} onChange={handleProviderTypeChange} />
          </Form.Item>
          <Form.Item name="baseUrl" label="API 地址" rules={[{ required: true, message: '请输入 API 地址' }]}>
            <Input placeholder="https://api.deepseek.com/v1" />
          </Form.Item>
          <Form.Item name="apiKey" label="API Key">
            <Input.Password placeholder="留空表示保持原 Key 不变" />
          </Form.Item>
          <Form.Item name="chatModel" label="聊天模型" rules={[{ required: true, message: '请输入模型名' }]}>
            <Input placeholder="deepseek-chat" />
          </Form.Item>
          <Form.Item name="embeddingModel" label="向量模型（可选）">
            <Input placeholder="用于知识库向量检索" />
          </Form.Item>
          <div style={{ display: 'flex', gap: 16 }}>
            <Form.Item name="embeddingDimensions" label="向量维度">
              <InputNumber min={1} max={10000} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="temperature" label="温度">
              <InputNumber min={0} max={2} step={0.1} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="timeoutSeconds" label="超时(秒)">
              <InputNumber min={5} max={300} style={{ width: '100%' }} />
            </Form.Item>
          </div>
          <div style={{ color: '#666', display: 'flex', gap: 8, alignItems: 'center' }}>
            <CheckCircleOutlined />
            API Key 在列表中会自动脱敏；编辑时留空或保留星号不会覆盖原密钥。
          </div>
        </Form>
      </Modal>
    </div>
  );
}
