import { useState } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { Alert, Button, Card, Form, Input, Typography } from 'antd';
import { LaptopOutlined, LockOutlined, UserOutlined } from '@ant-design/icons';
import { useAuth } from '../auth/AuthContext.jsx';
import FullPageSpinner from '../components/FullPageSpinner.jsx';
import { HOME_PATH } from '../utils/constants.js';

export default function LoginPage() {
  const { user, initializing, login } = useAuth();
  const navigate = useNavigate();
  const [form] = Form.useForm();
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);

  if (initializing) return <FullPageSpinner />;
  if (user) return <Navigate to={HOME_PATH[user.role]} replace />;

  const handleSubmit = async ({ username, password }) => {
    setSubmitting(true);
    setError(null);
    try {
      const loggedIn = await login(username.trim(), password);
      navigate(HOME_PATH[loggedIn.role], { replace: true });
    } catch (err) {
      setError(err.message);
      form.setFieldValue('password', '');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="login-page">
      <Card className="login-card" variant="borderless">
        <div className="login-header">
          <span className="brand-icon brand-icon-lg">
            <LaptopOutlined />
          </span>
          <Typography.Title level={3} style={{ margin: '12px 0 4px' }}>
            Peminjaman Aset Kantor
          </Typography.Title>
          <Typography.Text type="secondary">Masuk untuk melanjutkan</Typography.Text>
        </div>

        {error && <Alert type="error" message={error} showIcon style={{ marginBottom: 16 }} />}

        <Form form={form} layout="vertical" onFinish={handleSubmit} requiredMark={false} disabled={submitting}>
          <Form.Item
            label="Username"
            name="username"
            rules={[
              { required: true, whitespace: true, message: 'Username wajib diisi' },
              { max: 50, message: 'Username maksimal 50 karakter' },
            ]}
          >
            <Input prefix={<UserOutlined />} autoComplete="username" autoFocus size="large" maxLength={50} />
          </Form.Item>
          <Form.Item
            label="Password"
            name="password"
            rules={[
              { required: true, message: 'Password wajib diisi' },
              { max: 128, message: 'Password maksimal 128 karakter' },
            ]}
          >
            <Input.Password prefix={<LockOutlined />} autoComplete="current-password" size="large" maxLength={128} />
          </Form.Item>
          <Button type="primary" htmlType="submit" block size="large" loading={submitting}>
            Masuk
          </Button>
        </Form>
      </Card>
    </div>
  );
}
