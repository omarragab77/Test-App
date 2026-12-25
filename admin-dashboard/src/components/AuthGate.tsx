import React, { useEffect, useState } from 'react';
import { Alert, Button, Card, Form, Input, Space, Spin, Typography } from 'antd';
import {
  CheckCircleOutlined,
  LockOutlined,
  PhoneOutlined,
  SafetyCertificateOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { adminApi, AdminAuthStatus, AdminUser, getApiBaseUrl, setAccessToken } from '../api/client';

const { Title, Text, Paragraph } = Typography;

interface AuthGateProps {
  onAuthenticated: (user: AdminUser) => void;
}

export const AuthGate: React.FC<AuthGateProps> = ({ onAuthenticated }) => {
  const [checking, setChecking] = useState(true);
  const [authStatus, setAuthStatus] = useState<AdminAuthStatus | null>(null);
  const [statusError, setStatusError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const checkStatus = async () => {
    setChecking(true);
    setStatusError(null);
    try {
      const result = await adminApi.getAuthStatus();
      setAuthStatus(result);
    } catch (err) {
      setStatusError(err instanceof Error ? err.message : 'تعذر التحقق من حالة الخادم.');
    } finally {
      setChecking(false);
    }
  };

  useEffect(() => {
    void checkStatus();
  }, []);

  const handleLogin = async (values: { phone: string; password: string }) => {
    setSubmitting(true);
    setFormError(null);
    try {
      const res = await adminApi.login(values);
      setAccessToken(res.accessToken);
      onAuthenticated(res.user);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'فشل تسجيل الدخول.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleInitialSetup = async (values: {
    fullName: string;
    phone: string;
    password: string;
    confirmPassword: string;
    bootstrapPasscode?: string;
  }) => {
    setSubmitting(true);
    setFormError(null);
    try {
      const res = await adminApi.setupInitialTeacher({
        fullName: values.fullName,
        phone: values.phone,
        password: values.password,
        bootstrapPasscode: values.bootstrapPasscode,
      });
      setAccessToken(res.accessToken);
      onAuthenticated(res.user);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'تعذر إنشاء حساب المدرس.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="sanad-auth-shell">
      <section className="sanad-auth-hero">
        <div>
          <Space size={12} align="center">
            <span className="sanad-brand-mark">س</span>
            <div>
              <Title level={3} style={{ color: '#ffffff', margin: 0, fontWeight: 800 }}>
                سَنَد | SANAD
              </Title>
              <Text style={{ color: 'rgba(255,255,255,0.75)', fontSize: 13 }}>
                لوحة إدارة المدرس والمساعدين
              </Text>
            </div>
          </Space>

          <div style={{ marginTop: 48, maxWidth: 440 }}>
            <Title level={2} style={{ color: '#ffffff', lineHeight: 1.45, marginBottom: 16 }}>
              إدارة منظمة للمحتوى والاشتراكات والطلاب في مكان واحد
            </Title>
            <Paragraph style={{ color: 'rgba(248,250,252,0.82)', fontSize: 15, lineHeight: 1.8 }}>
              سندك في طريقك للجامعة. تحكم كامل بالكورسات والدروس والرفع المباشر إلى Bunny Stream،
              ومتابعة الأجهزة وطلبات التغيير، وتوليد دفعات أكواد التفعيل المشفّرة، ومراجعة الدروس
              الصعبة وسجل التعديلات الإدارية.
            </Paragraph>
          </div>
        </div>

        <Space direction="vertical" size={10} style={{ marginTop: 32 }}>
          <Space style={{ color: 'rgba(255,255,255,0.88)' }}>
            <SafetyCertificateOutlined style={{ color: '#4ade80' }} />
            <span>جلسة الإدارة تُحفظ في الذاكرة فقط دون تخزين دائم في المتصفح.</span>
          </Space>
          <Space style={{ color: 'rgba(255,255,255,0.88)' }}>
            <CheckCircleOutlined style={{ color: '#4ade80' }} />
            <span>مفاتيح البث وقاعدة البيانات تبقى محمية على خادم NestJS فقط.</span>
          </Space>
          <Text style={{ color: 'rgba(255,255,255,0.58)', fontSize: 12, direction: 'ltr', textAlign: 'right' }}>
            API: {getApiBaseUrl()}
          </Text>
        </Space>
      </section>

      <section className="sanad-auth-panel">
        <Card className="sanad-card" style={{ width: '100%', maxWidth: 440 }} bordered={false}>
          {checking ? (
            <div style={{ padding: '48px 0', textAlign: 'center' }}>
              <Spin size="large" />
              <div style={{ marginTop: 16 }}>
                <Text type="secondary">جارٍ التحقق من حالة الخادم...</Text>
              </div>
            </div>
          ) : statusError ? (
            <Space direction="vertical" size={16} style={{ width: '100%' }}>
              <Alert
                type="error"
                showIcon
                message="الخادم غير متاح حاليًا"
                description={statusError}
              />
              <Button type="primary" block onClick={() => void checkStatus()}>
                إعادة المحاولة
              </Button>
            </Space>
          ) : authStatus?.needsInitialSetup ? (
            <>
              <Title level={4} style={{ marginTop: 0, marginBottom: 4 }}>
                إعداد حساب المدرس الأول
              </Title>
              <Paragraph type="secondary" style={{ marginBottom: 20 }}>
                لا يوجد حساب إداري مفعّل بعد. أنشئ حساب المدرس المسؤول الآن، وسيُغلق مسار التأسيس تلقائيًا
                بعد حفظ الحساب.
              </Paragraph>
              {formError && (
                <Alert type="error" showIcon message={formError} style={{ marginBottom: 16 }} />
              )}
              <Form layout="vertical" onFinish={handleInitialSetup} requiredMark={false}>
                <Form.Item
                  label="الاسم الكامل"
                  name="fullName"
                  rules={[{ required: true, message: 'أدخل اسم المدرس الكامل' }]}
                >
                  <Input prefix={<UserOutlined />} placeholder="مثال: أ. محمد عبد الله" size="large" />
                </Form.Item>
                <Form.Item
                  label="رقم الهاتف"
                  name="phone"
                  rules={[{ required: true, message: 'أدخل رقم الهاتف المستخدم للدخول' }]}
                >
                  <Input prefix={<PhoneOutlined />} placeholder="01000000000" size="large" dir="ltr" />
                </Form.Item>
                <Form.Item
                  label="كلمة مرور قوية (10 أحرف على الأقل)"
                  name="password"
                  rules={[
                    { required: true, message: 'أدخل كلمة المرور' },
                    { min: 10, message: 'يجب أن تكون كلمة المرور 10 أحرف على الأقل' },
                  ]}
                >
                  <Input.Password prefix={<LockOutlined />} placeholder="••••••••••" size="large" />
                </Form.Item>
                <Form.Item
                  label="تأكيد كلمة المرور"
                  name="confirmPassword"
                  dependencies={['password']}
                  rules={[
                    { required: true, message: 'أكد كلمة المرور' },
                    ({ getFieldValue }) => ({
                      validator(_, value) {
                        if (!value || getFieldValue('password') === value) {
                          return Promise.resolve();
                        }
                        return Promise.reject(new Error('كلمتا المرور غير متطابقتين'));
                      },
                    }),
                  ]}
                >
                  <Input.Password prefix={<LockOutlined />} placeholder="••••••••••" size="large" />
                </Form.Item>
                {authStatus.passcodeConfigured && (
                  <Form.Item
                    label="رمز التأسيس (ADMIN_BOOTSTRAP_PASSCODE)"
                    name="bootstrapPasscode"
                    rules={[{ required: true, message: 'أدخل رمز التأسيس المضبوط في الخادم' }]}
                  >
                    <Input.Password
                      prefix={<SafetyCertificateOutlined />}
                      placeholder="رمز التأسيس من ملف البيئة"
                      size="large"
                    />
                  </Form.Item>
                )}
                <Button type="primary" htmlType="submit" block size="large" loading={submitting}>
                  إنشاء حساب المدرس والدخول
                </Button>
              </Form>
            </>
          ) : (
            <>
              <Title level={4} style={{ marginTop: 0, marginBottom: 4 }}>
                تسجيل الدخول للإدارة
              </Title>
              <Paragraph type="secondary" style={{ marginBottom: 20 }}>
                أدخل رقم هاتف حساب المدرس أو المساعد للوصول إلى صلاحياتك.
              </Paragraph>
              {formError && (
                <Alert type="error" showIcon message={formError} style={{ marginBottom: 16 }} />
              )}
              <Form layout="vertical" onFinish={handleLogin} requiredMark={false}>
                <Form.Item
                  label="رقم الهاتف"
                  name="phone"
                  rules={[{ required: true, message: 'أدخل رقم الهاتف' }]}
                >
                  <Input prefix={<PhoneOutlined />} placeholder="01000000000" size="large" dir="ltr" />
                </Form.Item>
                <Form.Item
                  label="كلمة المرور"
                  name="password"
                  rules={[{ required: true, message: 'أدخل كلمة المرور' }]}
                >
                  <Input.Password prefix={<LockOutlined />} placeholder="••••••••" size="large" />
                </Form.Item>
                <Button type="primary" htmlType="submit" block size="large" loading={submitting}>
                  دخول إلى لوحة التحكم
                </Button>
              </Form>
            </>
          )}
        </Card>
      </section>
    </div>
  );
};
