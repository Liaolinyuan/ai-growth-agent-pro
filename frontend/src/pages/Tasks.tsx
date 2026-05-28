import { useEffect, useState } from 'react';
import { Card, Table, Tag, Button, Space, Select, Typography, Modal, Timeline, Divider } from 'antd';
import { ReloadOutlined, StopOutlined, EyeOutlined } from '@ant-design/icons';
import { agentApi } from '../api/client';
import MarkdownRenderer from '../components/MarkdownRenderer';

const { Title } = Typography;

const statusColors: Record<string, string> = {
  RUNNING: 'processing',
  COMPLETED: 'success',
  FAILED: 'error',
  CANCELLED: 'default',
};

export default function Tasks() {
  const [tasks, setTasks] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState<string | undefined>();
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [detailVisible, setDetailVisible] = useState(false);
  const [selectedTask, setSelectedTask] = useState<any>(null);

  const loadTasks = async () => {
    setLoading(true);
    try {
      const res = await agentApi.listTasks(page, 20, statusFilter);
      const data = res.data.data;
      setTasks(data?.items || []);
      setTotal(data?.total || 0);
    } catch {
      // ignore
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadTasks();
  }, [page, statusFilter]);

  // 自动刷新 RUNNING 任务
  useEffect(() => {
    const hasRunning = tasks.some((t) => t.status === 'RUNNING');
    if (!hasRunning) return;
    const timer = setInterval(loadTasks, 3000);
    return () => clearInterval(timer);
  }, [tasks]);

  const viewDetail = async (taskId: number) => {
    try {
      const res = await agentApi.getTask(taskId);
      setSelectedTask(res.data.data);
      setDetailVisible(true);
    } catch {
      // ignore
    }
  };

  const handleRetry = async (taskId: number) => {
    try {
      await agentApi.retryTask(taskId);
      loadTasks();
    } catch {
      // ignore
    }
  };

  const handleCancel = async (taskId: number) => {
    try {
      await agentApi.cancelTask(taskId);
      loadTasks();
    } catch {
      // ignore
    }
  };

  const columns = [
    { title: 'ID', dataIndex: 'taskId', key: 'taskId', width: 80 },
    { title: '摘要', dataIndex: 'summary', key: 'summary', ellipsis: true },
    {
      title: '状态', dataIndex: 'status', key: 'status', width: 100,
      render: (status: string) => <Tag color={statusColors[status]}>{status}</Tag>,
    },
    { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 180 },
    {
      title: '操作', key: 'action', width: 200,
      render: (_: any, record: any) => (
        <Space>
          <Button type="link" icon={<EyeOutlined />} onClick={() => viewDetail(record.taskId)}>详情</Button>
          <Button type="link" icon={<ReloadOutlined />} onClick={() => handleRetry(record.taskId)}>重试</Button>
          {record.status === 'RUNNING' && (
            <Button type="link" danger icon={<StopOutlined />} onClick={() => handleCancel(record.taskId)}>取消</Button>
          )}
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <Title level={4} style={{ margin: 0 }}>任务历史</Title>
        <Space>
          <Select
            placeholder="状态筛选"
            allowClear
            style={{ width: 140 }}
            value={statusFilter}
            onChange={setStatusFilter}
            options={[
              { label: 'RUNNING', value: 'RUNNING' },
              { label: 'COMPLETED', value: 'COMPLETED' },
              { label: 'FAILED', value: 'FAILED' },
              { label: 'CANCELLED', value: 'CANCELLED' },
            ]}
          />
          <Button icon={<ReloadOutlined />} onClick={loadTasks}>刷新</Button>
        </Space>
      </div>

      <Table
        columns={columns}
        dataSource={tasks}
        rowKey="taskId"
        loading={loading}
        pagination={{
          current: page + 1,
          pageSize: 20,
          total,
          onChange: (p) => setPage(p - 1),
        }}
        locale={{ emptyText: '暂无任务' }}
      />

      <Modal
        title={`任务详情 #${selectedTask?.taskId}`}
        open={detailVisible}
        onCancel={() => setDetailVisible(false)}
        footer={null}
        width={800}
      >
        {selectedTask && (
          <div>
            <p><strong>状态：</strong><Tag color={statusColors[selectedTask.status]}>{selectedTask.status}</Tag></p>
            {selectedTask.summary && <p><strong>摘要：</strong>{selectedTask.summary}</p>}
            {selectedTask.errorMessage && <p style={{ color: '#ff4d4f' }}><strong>错误：</strong>{selectedTask.errorMessage}</p>}

            {selectedTask.steps && selectedTask.steps.length > 0 && (
              <>
                <Divider>执行步骤</Divider>
                <Timeline
                  items={selectedTask.steps.map((step: any) => ({
                    children: (
                      <div>
                        <strong>步骤 {step.stepNo}: {step.thought}</strong>
                        <br />
                        <span style={{ color: '#888' }}>工具: {step.action}</span>
                        {step.observation && (
                          <div style={{ marginTop: 8, padding: 12, background: '#f5f5f5', borderRadius: 8, maxHeight: 200, overflow: 'auto' }}>
                            <MarkdownRenderer content={step.observation} />
                          </div>
                        )}
                      </div>
                    ),
                  }))}
                />
              </>
            )}

            {selectedTask.report && (
              <>
                <Divider>报告</Divider>
                <Card style={{ background: '#fafafa', maxHeight: 400, overflow: 'auto' }}>
                  <MarkdownRenderer content={selectedTask.report} />
                </Card>
              </>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
