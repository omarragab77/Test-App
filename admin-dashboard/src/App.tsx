import React, { useEffect, useMemo, useState } from 'react';
import { App as AntApp, Avatar, Button, Drawer, Grid, Layout, Menu, Space, Tag, Typography } from 'antd';
import {
  AuditOutlined,
  BellOutlined,
  BookOutlined,
  CreditCardOutlined,
  DashboardOutlined,
  FormOutlined,
  LogoutOutlined,
  MenuOutlined,
  MessageOutlined,
  TeamOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { AdminRole, AdminUser, ROLE_LABELS, setAccessToken, setUnauthorizedHandler } from './api/client';
import { AuthGate } from './components/AuthGate';
import { CoursesSection, OverviewSection, StudentsSection } from './components/Sections';
import {
  AuditLogsSection,
  ExamsSection,
  FeedbackSection,
  NotificationsSection,
  SubscriptionsSection,
} from './components/OperationsSections';

const { Header, Sider, Content } = Layout;
const { Text, Title } = Typography;
const { useBreakpoint } = Grid;

type SectionKey =
  | 'overview'
  | 'courses'
  | 'students'
  | 'subscriptions'
  | 'exams'
  | 'feedback'
  | 'notifications'
  | 'audit';

interface NavItem {
  key: SectionKey;
  label: string;
  icon: React.ReactNode;
  roles: AdminRole[];
}

const NAV_ITEMS: NavItem[] = [
  {
    key: 'overview',
    label: 'نظرة عامة',
    icon: <DashboardOutlined />,
    roles: ['teacher', 'content_admin', 'support_admin', 'finance_admin'],
  },
  {
    key: 'courses',
    label: 'الكورسات والدروس',
    icon: <BookOutlined />,
    roles: ['teacher', 'content_admin'],
  },
  {
    key: 'students',
    label: 'الطلاب والأجهزة',
    icon: <TeamOutlined />,
    roles: ['teacher', 'support_admin'],
  },
  {
    key: 'subscriptions',
    label: 'الاشتراكات والأكواد',
    icon: <CreditCardOutlined />,
    roles: ['teacher', 'finance_admin'],
  },
  {
    key: 'exams',
    label: 'الامتحانات والأسئلة',
    icon: <FormOutlined />,
    roles: ['teacher', 'content_admin'],
  },
  {
    key: 'feedback',
    label: 'التعليقات والدروس الصعبة',
    icon: <MessageOutlined />,
    roles: ['teacher', 'content_admin', 'support_admin'],
  },
  {
    key: 'notifications',
    label: 'بث الإشعارات',
    icon: <BellOutlined />,
    roles: ['teacher'],
  },
  {
    key: 'audit',
    label: 'سجل التعديلات',
    icon: <AuditOutlined />,
    roles: ['teacher'],
  },
];

export default function App() {
  const { message } = AntApp.useApp();
  const screens = useBreakpoint();
  const isMobile = !screens.lg;

  const [user, setUser] = useState<AdminUser | null>(null);
  const [activeKey, setActiveKey] = useState<SectionKey>('overview');
  const [drawerOpen, setDrawerOpen] = useState(false);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      setUser(null);
      setActiveKey('overview');
      message.warning('انتهت جلسة الإدارة. يرجى تسجيل الدخول مجددًا.');
    });
    return () => setUnauthorizedHandler(null);
  }, [message]);

  const allowedNavItems = useMemo(() => {
    if (!user) return [];
    return NAV_ITEMS.filter((item) => item.roles.includes(user.role));
  }, [user]);

  const handleLogout = () => {
    setAccessToken(null);
    setUser(null);
    setActiveKey('overview');
  };

  if (!user) {
    return (
      <AuthGate
        onAuthenticated={(loggedInUser) => {
          setUser(loggedInUser);
          setActiveKey('overview');
        }}
      />
    );
  }

  const sidebarContent = (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <div style={{ padding: '20px 18px 16px' }}>
        <Space size={10} align="center">
          <span className="sanad-brand-mark">س</span>
          <div>
            <Title level={5} style={{ color: '#ffffff', margin: 0, fontWeight: 800 }}>
              سَنَد | SANAD
            </Title>
            <Text style={{ color: 'rgba(255,255,255,0.68)', fontSize: 12 }}>
              لوحة تحكم المدرس
            </Text>
          </div>
        </Space>
      </div>
      <Menu
        theme="dark"
        mode="inline"
        selectedKeys={[activeKey]}
        style={{ padding: '4px 10px', flex: 1 }}
        items={allowedNavItems.map((item) => ({
          key: item.key,
          icon: item.icon,
          label: item.label,
        }))}
        onClick={(info) => {
          setActiveKey(info.key as SectionKey);
          setDrawerOpen(false);
        }}
      />
      <div style={{ padding: '14px 16px', borderTop: '1px solid rgba(255,255,255,0.1)' }}>
        <Text style={{ color: 'rgba(255,255,255,0.62)', fontSize: 12, display: 'block' }}>
          سندك في طريقك للجامعة.
        </Text>
      </div>
    </div>
  );

  const renderActiveSection = () => {
    switch (activeKey) {
      case 'overview':
        return <OverviewSection />;
      case 'courses':
        return <CoursesSection />;
      case 'students':
        return <StudentsSection />;
      case 'subscriptions':
        return <SubscriptionsSection />;
      case 'exams':
        return <ExamsSection />;
      case 'feedback':
        return <FeedbackSection />;
      case 'notifications':
        return <NotificationsSection />;
      case 'audit':
        return <AuditLogsSection />;
      default:
        return <OverviewSection />;
    }
  };

  return (
    <Layout style={{ minHeight: '100vh', background: 'var(--sanad-paper)' }}>
      {!isMobile && (
        <Sider width={250} className="sanad-sider">
          {sidebarContent}
        </Sider>
      )}

      <Drawer
        placement="right"
        open={isMobile && drawerOpen}
        onClose={() => setDrawerOpen(false)}
        width={260}
        styles={{ body: { padding: 0, background: '#112B4A' }, header: { display: 'none' } }}
      >
        {sidebarContent}
      </Drawer>

      <Layout style={{ background: 'var(--sanad-paper)' }}>
        <Header className="sanad-header">
          <Space size={10}>
            {isMobile && (
              <Button
                type="text"
                icon={<MenuOutlined />}
                aria-label="فتح القائمة"
                onClick={() => setDrawerOpen(true)}
              />
            )}
            <Text strong style={{ color: '#112B4A', fontSize: 15 }}>
              {allowedNavItems.find((i) => i.key === activeKey)?.label || 'نظرة عامة'}
            </Text>
          </Space>

          <Space size={12}>
            {!isMobile && (
              <Space size={8}>
                <Avatar style={{ backgroundColor: '#112B4A' }} icon={<UserOutlined />} size="small" />
                <Text strong style={{ fontSize: 13 }}>
                  {user.fullName}
                </Text>
                <Tag color="green" style={{ margin: 0 }}>
                  {ROLE_LABELS[user.role]}
                </Tag>
              </Space>
            )}
            <Button icon={<LogoutOutlined />} onClick={handleLogout}>
              {isMobile ? '' : 'خروج'}
            </Button>
          </Space>
        </Header>

        <Content style={{ padding: isMobile ? 16 : 24, maxWidth: 1280, width: '100%', margin: '0 auto' }}>
          {renderActiveSection()}
        </Content>
      </Layout>
    </Layout>
  );
}
