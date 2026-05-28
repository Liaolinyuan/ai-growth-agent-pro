import { useState } from 'react';
import { Card, Form, Input, Button, Switch, Radio, Typography, Spin, Divider, Timeline, notification, Alert, Space } from 'antd';
import { RocketOutlined } from '@ant-design/icons';
import { useNavigate } from 'react-router-dom';
import { agentApi } from '../api/client';
import MarkdownRenderer from '../components/MarkdownRenderer';

const { Title, Text } = Typography;

export default function Planning() {
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<any>(null);
  const navigate = useNavigate();

  const onFinish = async (values: any) => {
    setLoading(true);
    setResult(null);
    try {
      const data = {
        goal: values.goal,
        background: values.background || '',
        deadline: values.deadline || '',
        useKnowledge: values.useKnowledge || false,
      };

      const res = values.mode === 'sync'
        ? await agentApi.planSync(data)
        : await agentApi.planAsync(data);

      setResult(res.data.data);

      // 异步模式：轮询任务状态，完成后通知
      if (values.mode === 'async' && res.data.data?.taskId) {
        const taskId = res.data.data.taskId;
        const pollInterval = setInterval(async () => {
          try {
            const taskRes = await agentApi.getTask(taskId);
            const task = taskRes.data.data;
            setResult(task);
            if (task && task.status !== 'RUNNING') {
              clearInterval(pollInterval);
              const success = task.status === 'COMPLETED';
              notification[success ? 'success' : 'error']({
                message: success ? '规划任务完成' : '规划任务失败',
                description: `任务 #${taskId} ${success ? '已完成' : (task.errorMessage || '执行失败')}`,
                btn: <Button type="primary" size="small" onClick={() => { navigate('/tasks'); notification.destroy(); }}>查看任务</Button>,
                duration: 10,
              });
            }
          } catch {
            // ignore polling errors
          }
        }, 3000);
      }
    } catch (err: unknown) {
      const axiosErr = err as { code?: string; message?: string; response?: { data?: { message?: string } } };
      const errorMessage = axiosErr.response?.data?.message
        || (axiosErr.code === 'ECONNABORTED' ? '同步规划耗时较长，请切换为后台生成后到任务历史查看结果。' : axiosErr.message)
        || '请求失败，请重试';
      setResult({ status: 'FAILED', errorMessage });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <Title level={4} style={{ marginBottom: 24 }}>
        <RocketOutlined style={{ marginRight: 8 }} />
        智能规划
      </Title>

      <Card style={{ marginBottom: 24 }}>
        <Form form={form} layout="vertical" onFinish={onFinish} initialValues={{ mode: 'async', useKnowledge: false }}>
          <Form.Item name="goal" label="目标" rules={[{ required: true, message: '请输入你的目标' }]}>
            <Input.TextArea placeholder="例如：3个月内转行做 Java 后端开发" autoSize={{ minRows: 2 }} />
          </Form.Item>
          <Form.Item name="background" label="背景">
            <Input.TextArea placeholder="例如：目前是前端开发者，有3年经验" autoSize={{ minRows: 2 }} />
          </Form.Item>
          <Form.Item name="deadline" label="截止日期">
            <Input placeholder="例如：2025-12-31 或 6个月" />
          </Form.Item>
          <Form.Item name="useKnowledge" label="知识库增强" valuePropName="checked">
            <Switch />
          </Form.Item>
          <Form.Item name="mode" label="执行模式">
            <Radio.Group>
              <Radio value="async">后台生成（推荐）</Radio>
              <Radio value="sync">同步生成（等待完成）</Radio>
            </Radio.Group>
          </Form.Item>
          <Alert
            type="info"
            showIcon
            style={{ marginBottom: 16 }}
            message="复杂规划会触发多轮模型调用，后台生成会立即返回任务号并自动刷新进度。"
          />
          <Form.Item>
            <Button type="primary" htmlType="submit" loading={loading} icon={<RocketOutlined />}>
              开始规划
            </Button>
          </Form.Item>
        </Form>
      </Card>

      {loading && <Spin tip="正在生成规划..." style={{ display: 'block', margin: '40px auto' }} />}

      {result && (
        <Card>
          <Space direction="vertical" style={{ width: '100%' }} size={16}>
            <Title level={5} style={{ margin: 0 }}>
              {result.taskId ? `任务 #${result.taskId}` : '规划请求'} - {result.status}
            </Title>
            {result.status === 'FAILED' && (
              <Alert
                type="error"
                showIcon
                message="规划失败"
                description={result.errorMessage || '请求失败，请重试'}
              />
            )}
          </Space>
          {result.summary && (
            <>
              <Text strong>摘要：</Text>
              <p>{result.summary}</p>
              <Divider />
            </>
          )}

          {result.steps && result.steps.length > 0 && (
            <>
              <Title level={5}>执行步骤</Title>
              <Timeline
                items={result.steps.map((step: any) => ({
                  children: (
                    <div>
                      <Text strong>步骤 {step.stepNo}: {step.thought}</Text>
                      <br />
                      <Text type="secondary">工具: {step.action}</Text>
                      {step.observation && (
                        <div style={{ marginTop: 8, padding: 12, background: '#f5f5f5', borderRadius: 8 }}>
                          <MarkdownRenderer content={step.observation} />
                        </div>
                      )}
                    </div>
                  ),
                }))}
              />
              <Divider />
            </>
          )}

          {result.report && (
            <>
              <Title level={5}>详细报告</Title>
              <Card style={{ background: '#fafafa' }}>
                <MarkdownRenderer content={result.report} />
              </Card>
            </>
          )}

          {result.errorMessage && result.status !== 'FAILED' && (
            <Text type="danger">{result.errorMessage}</Text>
          )}
        </Card>
      )}
    </div>
  );
}
