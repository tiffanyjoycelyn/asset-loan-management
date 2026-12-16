import { Button, Layout, Space, Tag, Typography } from 'antd';
import { LaptopOutlined, LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { useState } from 'react';
import { useAuth } from '../auth/AuthContext.jsx';
import { ROLE_LABELS } from '../utils/constants.js';

export default function AppLayout({ title, subtitle, children }) {
  const { user, logout } = useAuth();
  const [loggingOut, setLoggingOut] = useState(false);

  const handleLogout = async () => {
    setLoggingOut(true);
    await logout();
  };

  return (
    <Layout className="app-layout">
      <Layout.Header className="app-header">
        <div className="brand">
          <span className="brand-icon">
            <LaptopOutlined />
          </span>
          <span className="brand-text">Peminjaman Aset Kantor</span>
        </div>
        <Space size="middle">
          <Space size={6} className="current-user">
            <UserOutlined />
            <Typography.Text strong>{user?.fullName}</Typography.Text>
            <Tag color={user?.role === 'ADMIN' ? 'purple' : 'cyan'}>{ROLE_LABELS[user?.role]}</Tag>
          </Space>
          <Button icon={<LogoutOutlined />} onClick={handleLogout} loading={loggingOut}>
            Keluar
          </Button>
        </Space>
      </Layout.Header>
      <Layout.Content className="app-content">
        <div className="page-heading">
          <Typography.Title level={3} style={{ margin: 0 }}>
            {title}
          </Typography.Title>
          {subtitle && <Typography.Text type="secondary">{subtitle}</Typography.Text>}
        </div>
        {children}
      </Layout.Content>
    </Layout>
  );
}
