import { useEffect, useState } from 'react';
import { Card, Col, Row, Statistic, List, Tag, Typography, Button, Space, Steps } from 'antd';
import { useNavigate } from 'react-router-dom';
import {
  MessageOutlined,
  RocketOutlined,
  BookOutlined,
  UnorderedListOutlined,
  CodeOutlined,
  DatabaseOutlined,
  CloudServerOutlined,
} from '@ant-design/icons';
import { useAuthStore } from '../store/authStore';
import { agentApi, knowledgeApi } from '../api/client';

const { Title, Paragraph, Text } = Typography;

const statusColors: Record<string, string> = {
  RUNNING: 'processing',
  COMPLETED: 'success',
  FAILED: 'error',
  CANCELLED: 'default',
};

export default function Dashboard() {
  const user = useAuthStore((s) => s.user);
  const navigate = useNavigate();
  const [taskCount, setTaskCount] = useState(0);
  const [docCount, setDocCount] = useState(0);
  const [recentTasks, setRecentTasks] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const load = async () => {
      try {
        const [tasksRes, docsRes] = await Promise.all([
          agentApi.listTasks(0, 5),
          knowledgeApi.list(),
        ]);
        const tasksData = tasksRes.data.data;
        setRecentTasks(tasksData?.items || []);
        setTaskCount(tasksData?.total ?? tasksData?.items?.length ?? 0);
        setDocCount(docsRes.data.data?.length || 0);
      } catch {
        // ignore
      } finally {
        setLoading(false);
      }
    };
    load();
  }, []);

  return (
    <div>
      <div style={{ marginBottom: 24 }}>
        <Title level={3} style={{ marginBottom: 8 }}>AI Growth Agent Pro</Title>
        <Paragraph style={{ marginBottom: 0, color: '#555', maxWidth: 960 }}>
          面向 Java 全栈学习的开源 AI Agent 项目：用 Spring Boot、PostgreSQL/pgvector、Redis、React 和 Docker 串起登录认证、RAG 知识库、多模型接入、SSE 流式对话和 Agent 任务编排。
        </Paragraph>
      </div>

      <Row gutter={[16, 16]}>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic title="当前用户" value={user?.displayName || '-'} prefix={<MessageOutlined />} />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic title="角色" value={user?.role || '-'} />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic title="任务数量" value={taskCount} prefix={<UnorderedListOutlined />} />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card>
            <Statistic title="知识库文档" value={docCount} prefix={<BookOutlined />} />
          </Card>
        </Col>
      </Row>

      <Card title="Java 全栈学习路线" style={{ marginTop: 24 }}>
        <Steps
          current={4}
          items={[
            { title: '后端基础', description: 'Spring Boot / REST / Validation' },
            { title: '数据层', description: 'PostgreSQL / Flyway / pgvector' },
            { title: '认证缓存', description: 'JWT / BCrypt / Redis' },
            { title: 'AI 工程', description: '多模型接入 / RAG / SSE' },
            { title: '部署发布', description: 'Docker / Nginx / CI' },
          ]}
        />
      </Card>

      <Row gutter={[16, 16]} style={{ marginTop: 24 }}>
        <Col xs={24} md={8}>
          <Card title={<Space><CodeOutlined /> 后端技术栈</Space>}>
            <Space wrap>
              {['Java 21', 'Spring Boot 3.5', 'JWT', 'JUnit 5', 'Testcontainers'].map((item) => <Tag key={item}>{item}</Tag>)}
            </Space>
          </Card>
        </Col>
        <Col xs={24} md={8}>
          <Card title={<Space><DatabaseOutlined /> 数据与 AI</Space>}>
            <Space wrap>
              {['PostgreSQL', 'pgvector', 'Redis', 'RAG', 'OpenAI/Anthropic'].map((item) => <Tag key={item}>{item}</Tag>)}
            </Space>
          </Card>
        </Col>
        <Col xs={24} md={8}>
          <Card title={<Space><CloudServerOutlined /> 前端与部署</Space>}>
            <Space wrap>
              {['React 18', 'TypeScript', 'Ant Design', 'Vite', 'Docker'].map((item) => <Tag key={item}>{item}</Tag>)}
            </Space>
          </Card>
        </Col>
      </Row>

      <Card title="快捷入口" style={{ marginTop: 24 }}>
        <Space wrap>
          <Button type="primary" icon={<MessageOutlined />} onClick={() => navigate('/chat')}>开始对话</Button>
          <Button icon={<RocketOutlined />} onClick={() => navigate('/planning')}>智能规划</Button>
          <Button icon={<BookOutlined />} onClick={() => navigate('/knowledge')}>管理知识库</Button>
          <Button icon={<UnorderedListOutlined />} onClick={() => navigate('/tasks')}>查看任务</Button>
        </Space>
      </Card>

      <Card title="最近任务" style={{ marginTop: 24 }} loading={loading}>
        <List
          dataSource={recentTasks}
          locale={{ emptyText: '暂无任务' }}
          renderItem={(item: any) => (
            <List.Item
              actions={[<Button type="link" onClick={() => navigate('/tasks')}>查看</Button>]}
            >
              <List.Item.Meta
                title={item.summary || item.report?.substring(0, 50) || '未命名任务'}
                description={<Text type="secondary">状态: {item.status} | {item.createdAt}</Text>}
              />
              <Tag color={statusColors[item.status] || 'default'}>{item.status}</Tag>
            </List.Item>
          )}
        />
      </Card>
    </div>
  );
}
