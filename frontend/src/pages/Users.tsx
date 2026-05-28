import { useEffect, useState } from 'react';
import { Card, Table, Tag, Select, Typography, message } from 'antd';
import { authApi } from '../api/client';
import { useAuthStore } from '../store/authStore';

const { Title } = Typography;

export default function Users() {
  const user = useAuthStore((s) => s.user);
  const [users, setUsers] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);

  const loadUsers = async () => {
    setLoading(true);
    try {
      const res = await authApi.listUsers();
      setUsers(res.data.data || []);
    } catch {
      // ignore
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { loadUsers(); }, []);

  const handleRoleChange = async (userId: number, role: string) => {
    try {
      await authApi.updateRole(userId, role);
      message.success('角色更新成功');
      loadUsers();
    } catch {
      message.error('更新失败');
    }
  };

  if (user?.role !== 'ADMIN') {
    return <div>无权访问此页面</div>;
  }

  const columns = [
    { title: 'ID', dataIndex: 'id', key: 'id', width: 80 },
    { title: '用户名', dataIndex: 'username', key: 'username' },
    { title: '显示名', dataIndex: 'displayName', key: 'displayName' },
    {
      title: '角色', dataIndex: 'role', key: 'role', width: 120,
      render: (role: string) => <Tag color={role === 'ADMIN' ? 'red' : 'blue'}>{role}</Tag>,
    },
    { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 180 },
    {
      title: '操作', key: 'action', width: 160,
      render: (_: any, record: any) => (
        <Select
          value={record.role}
          style={{ width: 120 }}
          onChange={(role) => handleRoleChange(record.id, role)}
          options={[
            { label: 'ADMIN', value: 'ADMIN' },
            { label: 'USER', value: 'USER' },
          ]}
        />
      ),
    },
  ];

  return (
    <div>
      <Title level={4} style={{ marginBottom: 16 }}>用户管理</Title>
      <Table columns={columns} dataSource={users} rowKey="id" loading={loading} />
    </div>
  );
}
