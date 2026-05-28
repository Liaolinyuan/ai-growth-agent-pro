import { useEffect, useState } from 'react';
import { Card, Table, Button, Space, Modal, Form, Input, Upload, Typography, Tag, message, Popconfirm } from 'antd';
import { UploadOutlined, PlusOutlined, SearchOutlined, DeleteOutlined, EyeOutlined } from '@ant-design/icons';
import { knowledgeApi } from '../api/client';

const { Title, Text } = Typography;

export default function Knowledge() {
  const [docs, setDocs] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [createVisible, setCreateVisible] = useState(false);
  const [uploadVisible, setUploadVisible] = useState(false);
  const [searchVisible, setSearchVisible] = useState(false);
  const [detailVisible, setDetailVisible] = useState(false);
  const [selectedDoc, setSelectedDoc] = useState<any>(null);
  const [searchResults, setSearchResults] = useState<any[]>([]);
  const [form] = Form.useForm();
  const [uploadForm] = Form.useForm();
  const [searchForm] = Form.useForm();

  const loadDocs = async () => {
    setLoading(true);
    try {
      const res = await knowledgeApi.list();
      setDocs(res.data.data || []);
    } catch {
      // ignore
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { loadDocs(); }, []);

  const handleCreate = async (values: { title: string; content: string }) => {
    try {
      await knowledgeApi.create(values.title, values.content);
      message.success('文档创建成功');
      setCreateVisible(false);
      form.resetFields();
      loadDocs();
    } catch {
      message.error('创建失败');
    }
  };

  const handleUpload = async (values: { title: string; file: any }) => {
    const file = values.file?.fileList?.[0]?.originFileObj;
    if (!file) { message.error('请选择文件'); return; }
    try {
      await knowledgeApi.upload(values.title, file);
      message.success('上传成功');
      setUploadVisible(false);
      uploadForm.resetFields();
      loadDocs();
    } catch {
      message.error('上传失败');
    }
  };

  const handleSearch = async (values: { query: string }) => {
    try {
      const res = await knowledgeApi.search(values.query);
      setSearchResults(res.data.data || []);
    } catch {
      message.error('搜索失败');
    }
  };

  const handleDelete = async (id: number) => {
    try {
      await knowledgeApi.delete(id);
      message.success('删除成功');
      loadDocs();
    } catch {
      message.error('删除失败');
    }
  };

  const viewDetail = async (id: number) => {
    try {
      const res = await knowledgeApi.get(id);
      setSelectedDoc(res.data.data);
      setDetailVisible(true);
    } catch {
      // ignore
    }
  };

  const columns = [
    { title: 'ID', dataIndex: 'id', key: 'id', width: 80 },
    { title: '标题', dataIndex: 'title', key: 'title', ellipsis: true },
    { title: '来源', dataIndex: 'sourceType', key: 'sourceType', width: 100, render: (t: string) => <Tag>{t}</Tag> },
    { title: '文件名', dataIndex: 'fileName', key: 'fileName', width: 150, ellipsis: true },
    { title: '分块数', dataIndex: 'chunkCount', key: 'chunkCount', width: 80 },
    { title: '创建时间', dataIndex: 'createdAt', key: 'createdAt', width: 180 },
    {
      title: '操作', key: 'action', width: 160,
      render: (_: any, record: any) => (
        <Space>
          <Button type="link" icon={<EyeOutlined />} onClick={() => viewDetail(record.id)}>详情</Button>
          <Popconfirm title="确认删除？" onConfirm={() => handleDelete(record.id)}>
            <Button type="link" danger icon={<DeleteOutlined />}>删除</Button>
          </Popconfirm>
        </Space>
      ),
    },
  ];

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
        <Title level={4} style={{ margin: 0 }}>知识库</Title>
        <Space>
          <Button icon={<SearchOutlined />} onClick={() => setSearchVisible(true)}>搜索</Button>
          <Button icon={<PlusOutlined />} onClick={() => setCreateVisible(true)}>新建文档</Button>
          <Button icon={<UploadOutlined />} onClick={() => setUploadVisible(true)}>上传文件</Button>
        </Space>
      </div>

      <Table columns={columns} dataSource={docs} rowKey="id" loading={loading} locale={{ emptyText: '暂无文档' }} />

      {/* 新建文档 */}
      <Modal title="新建文档" open={createVisible} onCancel={() => setCreateVisible(false)} onOk={() => form.submit()}>
        <Form form={form} layout="vertical" onFinish={handleCreate}>
          <Form.Item name="title" label="标题" rules={[{ required: true }]}><Input /></Form.Item>
          <Form.Item name="content" label="内容" rules={[{ required: true }]}><Input.TextArea rows={10} /></Form.Item>
        </Form>
      </Modal>

      {/* 上传文件 */}
      <Modal title="上传文件" open={uploadVisible} onCancel={() => setUploadVisible(false)} onOk={() => uploadForm.submit()}>
        <Form form={uploadForm} layout="vertical" onFinish={handleUpload}>
          <Form.Item name="title" label="标题" rules={[{ required: true }]}><Input /></Form.Item>
          <Form.Item name="file" label="文件" rules={[{ required: true }]}>
            <Upload beforeUpload={() => false} maxCount={1}>
              <Button icon={<UploadOutlined />}>选择文件 (txt/md/pdf/docx)</Button>
            </Upload>
          </Form.Item>
        </Form>
      </Modal>

      {/* 搜索 */}
      <Modal title="知识库搜索" open={searchVisible} onCancel={() => { setSearchVisible(false); setSearchResults([]); }} footer={null}>
        <Form form={searchForm} layout="inline" onFinish={handleSearch} style={{ marginBottom: 16 }}>
          <Form.Item name="query" rules={[{ required: true }]}><Input placeholder="输入搜索关键词" style={{ width: 300 }} /></Form.Item>
          <Form.Item><Button type="primary" htmlType="submit" icon={<SearchOutlined />}>搜索</Button></Form.Item>
        </Form>
        {searchResults.map((r, i) => (
          <Card key={i} size="small" style={{ marginBottom: 8 }}>
            <Text strong>{r.title}</Text> <Tag>片段 #{r.chunkNo}</Tag> <Tag color="blue">相关度: {r.score?.toFixed(2)}</Tag>
            <div style={{ marginTop: 8, color: '#666', maxHeight: 100, overflow: 'hidden' }}>{r.content}</div>
          </Card>
        ))}
      </Modal>

      {/* 文档详情 */}
      <Modal title="文档详情" open={detailVisible} onCancel={() => setDetailVisible(false)} footer={null} width={700}>
        {selectedDoc && (
          <div>
            <p><strong>标题：</strong>{selectedDoc.title}</p>
            <p><strong>来源：</strong><Tag>{selectedDoc.sourceType}</Tag></p>
            {selectedDoc.fileName && <p><strong>文件名：</strong>{selectedDoc.fileName}</p>}
            <p><strong>分块数：</strong>{selectedDoc.chunkCount}</p>
            <Card style={{ marginTop: 16, maxHeight: 400, overflow: 'auto', background: '#fafafa' }}>
              <pre style={{ whiteSpace: 'pre-wrap', fontSize: 13 }}>{selectedDoc.content}</pre>
            </Card>
          </div>
        )}
      </Modal>
    </div>
  );
}
