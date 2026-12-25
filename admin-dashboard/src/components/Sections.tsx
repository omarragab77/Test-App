import React, { useEffect, useState } from 'react';
import {
  Alert,
  App,
  Button,
  Card,
  Col,
  Form,
  Input,
  InputNumber,
  Modal,
  Popconfirm,
  Row,
  Select,
  Space,
  Switch,
  Table,
  Tabs,
  Tag,
  Typography,
} from 'antd';
import {
  BookOutlined,
  CloudUploadOutlined,
  CopyOutlined,
  DeleteOutlined,
  ExclamationCircleOutlined,
  MessageOutlined,
  MobileOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  TeamOutlined,
  VideoCameraAddOutlined,
} from '@ant-design/icons';
import {
  adminApi,
  AdminCourse,
  AdminDeviceRow,
  AdminStudent,
  CreateLessonResult,
  DeviceChangeRequest,
  formatDateTime,
  OverviewStats,
} from '../api/client';

const { Title, Text } = Typography;

const COURSE_STATUS_META: Record<AdminCourse['status'], { label: string; color: string }> = {
  draft: { label: 'مسودة', color: 'default' },
  scheduled: { label: 'مجدول', color: 'gold' },
  published: { label: 'منشور', color: 'green' },
  archived: { label: 'مؤرشف', color: 'red' },
};

// ---------------- 1. Overview Section ----------------
export const OverviewSection: React.FC = () => {
  const { message } = App.useApp();
  const [stats, setStats] = useState<OverviewStats | null>(null);
  const [loading, setLoading] = useState(true);

  const load = async () => {
    setLoading(true);
    try {
      setStats(await adminApi.getOverview());
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحميل الإحصائيات.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const cards = [
    {
      label: 'الطلاب النشطون',
      value: stats?.activeStudents ?? '—',
      icon: <TeamOutlined style={{ fontSize: 22, color: '#00875A' }} />,
      accent: '#e6f4ee',
    },
    {
      label: 'الاشتراكات السارية',
      value: stats?.activeSubscriptions ?? '—',
      icon: <BookOutlined style={{ fontSize: 22, color: '#112B4A' }} />,
      accent: '#e8eef5',
    },
    {
      label: 'الكورسات الفعالة',
      value: stats?.totalCourses ?? '—',
      icon: <VideoCameraAddOutlined style={{ fontSize: 22, color: '#00875A' }} />,
      accent: '#e6f4ee',
    },
    {
      label: 'تعليقات بانتظار المراجعة',
      value: stats?.pendingComments ?? '—',
      icon: <MessageOutlined style={{ fontSize: 22, color: '#D9A01C' }} />,
      accent: '#fdf5df',
    },
    {
      label: 'بلاغات الدروس المفتوحة',
      value: stats?.openReports ?? '—',
      icon: <ExclamationCircleOutlined style={{ fontSize: 22, color: '#c0392b' }} />,
      accent: '#fdeceb',
    },
    {
      label: 'طلبات تغيير الجهاز المعلقة',
      value: stats?.pendingDeviceRequests ?? '—',
      icon: <MobileOutlined style={{ fontSize: 22, color: '#112B4A' }} />,
      accent: '#e8eef5',
    },
  ];

  return (
    <Space direction="vertical" size={20} style={{ width: '100%' }}>
      <Row justify="space-between" align="middle" gutter={[12, 12]}>
        <Col>
          <Title level={4} style={{ margin: 0 }}>
            ملخص المنصة المباشر
          </Title>
          <Text type="secondary">مؤشرات التشغيل الحالية من قاعدة بيانات PostgreSQL</Text>
        </Col>
        <Col>
          <Button icon={<ReloadOutlined />} onClick={() => void load()} loading={loading}>
            تحديث المؤشرات
          </Button>
        </Col>
      </Row>

      <Row gutter={[16, 16]}>
        {cards.map((item) => (
          <Col xs={24} sm={12} lg={8} key={item.label}>
            <Card className="sanad-card" bordered={false} loading={loading}>
              <Row justify="space-between" align="middle">
                <Col>
                  <Text type="secondary" style={{ fontSize: 13 }}>
                    {item.label}
                  </Text>
                  <div className="sanad-kpi-value tabular-num" style={{ marginTop: 6 }}>
                    {item.value}
                  </div>
                </Col>
                <Col>
                  <div
                    style={{
                      width: 48,
                      height: 48,
                      borderRadius: 12,
                      background: item.accent,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                    }}
                  >
                    {item.icon}
                  </div>
                </Col>
              </Row>
            </Card>
          </Col>
        ))}
      </Row>
    </Space>
  );
};

// ---------------- 2. Courses & Lessons Section ----------------
export const CoursesSection: React.FC = () => {
  const { message } = App.useApp();
  const [courses, setCourses] = useState<AdminCourse[]>([]);
  const [loading, setLoading] = useState(true);
  const [courseModalOpen, setCourseModalOpen] = useState(false);
  const [lessonCourse, setLessonCourse] = useState<AdminCourse | null>(null);
  const [tusResult, setTusResult] = useState<CreateLessonResult | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [courseForm] = Form.useForm();
  const [lessonForm] = Form.useForm();

  const load = async () => {
    setLoading(true);
    try {
      setCourses(await adminApi.listCourses());
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحميل الكورسات.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const handleCreateCourse = async (values: {
    title: string;
    subject: string;
    description?: string;
    status: 'draft' | 'scheduled' | 'published';
  }) => {
    setSubmitting(true);
    try {
      await adminApi.createCourse(values);
      message.success('تم إنشاء الكورس بنجاح.');
      setCourseModalOpen(false);
      courseForm.resetFields();
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إنشاء الكورس.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleStatusChange = async (id: string, status: AdminCourse['status']) => {
    try {
      await adminApi.updateCourseStatus(id, status);
      message.success('تم تحديث حالة الكورس.');
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحديث الحالة.');
    }
  };

  const handleCreateLesson = async (values: {
    title: string;
    summary?: string;
    isFreePreview?: boolean;
    durationMinutes?: number;
  }) => {
    if (!lessonCourse) return;
    setSubmitting(true);
    try {
      const result = await adminApi.createLesson(lessonCourse.id, {
        title: values.title,
        summary: values.summary,
        isFreePreview: Boolean(values.isFreePreview),
        durationSeconds: Math.round((values.durationMinutes || 0) * 60),
      });
      setTusResult(result);
      lessonForm.resetFields();
      setLessonCourse(null);
      message.success('تم إضافة الدرس وتجهيز توقيع الرفع المباشر.');
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إضافة الدرس.');
    } finally {
      setSubmitting(false);
    }
  };

  const copyText = async (text: string, label: string) => {
    try {
      await navigator.clipboard.writeText(text);
      message.success(`تم نسخ ${label}.`);
    } catch {
      message.warning('تعذر النسخ التلقائي. يمكنك تحديد النص ونسخه يدويًا.');
    }
  };

  return (
    <Space direction="vertical" size={16} style={{ width: '100%' }}>
      <Row justify="space-between" align="middle" gutter={[12, 12]}>
        <Col>
          <Title level={4} style={{ margin: 0 }}>
            الكورسات والدروس
          </Title>
          <Text type="secondary">إدارة حالة النشر وإضافة الدروس مع توقيع Bunny Stream TUS المؤقت</Text>
        </Col>
        <Col>
          <Space>
            <Button icon={<ReloadOutlined />} onClick={() => void load()} loading={loading}>
              تحديث
            </Button>
            <Button type="primary" icon={<PlusOutlined />} onClick={() => setCourseModalOpen(true)}>
              كورس جديد
            </Button>
          </Space>
        </Col>
      </Row>

      <Card className="sanad-card" bordered={false}>
        <Table<AdminCourse>
          rowKey="id"
          loading={loading}
          dataSource={courses}
          scroll={{ x: 760 }}
          pagination={{ pageSize: 10 }}
          columns={[
            {
              title: 'عنوان الكورس',
              dataIndex: 'title',
              render: (val: string, record) => (
                <div>
                  <Text strong>{val}</Text>
                  <div style={{ fontSize: 12, color: '#5f6c7d' }}>{record.subject}</div>
                </div>
              ),
            },
            {
              title: 'الوحدات',
              dataIndex: 'unitCount',
              width: 90,
              align: 'center',
              render: (val: number) => <span className="tabular-num">{val}</span>,
            },
            {
              title: 'الدروس',
              dataIndex: 'lessonCount',
              width: 90,
              align: 'center',
              render: (val: number) => <span className="tabular-num">{val}</span>,
            },
            {
              title: 'الحالة',
              dataIndex: 'status',
              width: 170,
              render: (status: AdminCourse['status'], record) => (
                <Select
                  size="small"
                  value={status}
                  style={{ width: 135 }}
                  onChange={(next) => void handleStatusChange(record.id, next)}
                  options={Object.entries(COURSE_STATUS_META).map(([value, meta]) => ({
                    value,
                    label: <Tag color={meta.color} style={{ margin: 0 }}>{meta.label}</Tag>,
                  }))}
                />
              ),
            },
            {
              title: 'الإجراءات',
              width: 170,
              render: (_, record) => (
                <Button
                  type="default"
                  size="small"
                  icon={<CloudUploadOutlined />}
                  onClick={() => setLessonCourse(record)}
                >
                  إضافة درس / رفع
                </Button>
              ),
            },
          ]}
        />
      </Card>

      <Modal
        title="إنشاء كورس جديد"
        open={courseModalOpen}
        onCancel={() => setCourseModalOpen(false)}
        footer={null}
      >
        <Form
          form={courseForm}
          layout="vertical"
          initialValues={{ status: 'draft' }}
          onFinish={handleCreateCourse}
        >
          <Form.Item name="title" label="عنوان الكورس" rules={[{ required: true, message: 'مطلوب' }]}>
            <Input placeholder="مثال: مراجعة الفيزياء الحديثة" />
          </Form.Item>
          <Form.Item name="subject" label="المادة الدراسية" rules={[{ required: true, message: 'مطلوب' }]}>
            <Input placeholder="مثال: الفيزياء" />
          </Form.Item>
          <Form.Item name="description" label="وصف مختصر">
            <Input.TextArea rows={3} placeholder="أبرز موضوعات الكورس وأهدافه" />
          </Form.Item>
          <Form.Item name="status" label="حالة النشر الأولية">
            <Select
              options={[
                { value: 'draft', label: 'مسودة' },
                { value: 'scheduled', label: 'مجدول' },
                { value: 'published', label: 'منشور مباشرة' },
              ]}
            />
          </Form.Item>
          <Button type="primary" htmlType="submit" block loading={submitting}>
            حفظ الكورس
          </Button>
        </Form>
      </Modal>

      <Modal
        title={lessonCourse ? `إضافة درس إلى: ${lessonCourse.title}` : 'إضافة درس'}
        open={Boolean(lessonCourse)}
        onCancel={() => setLessonCourse(null)}
        footer={null}
      >
        <Form
          form={lessonForm}
          layout="vertical"
          initialValues={{ isFreePreview: false, durationMinutes: 25 }}
          onFinish={handleCreateLesson}
        >
          <Form.Item name="title" label="عنوان الدرس" rules={[{ required: true, message: 'مطلوب' }]}>
            <Input placeholder="مثال: قانون أوم للدوائر المغلقة" />
          </Form.Item>
          <Form.Item name="summary" label="ملخص الدرس">
            <Input.TextArea rows={2} placeholder="نقاط الشرح الرئيسية للطلاب" />
          </Form.Item>
          <Form.Item name="durationMinutes" label="المدة المتوقعة (بالدقائق)">
            <InputNumber min={0} max={360} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="isFreePreview" label="متاح كمعاينة مجانية" valuePropName="checked">
            <Switch />
          </Form.Item>
          <Button type="primary" htmlType="submit" block loading={submitting}>
            إنشاء الدرس وتوليد توقيع الرفع
          </Button>
        </Form>
      </Modal>

      <Modal
        title="بيانات الرفع المباشر إلى Bunny Stream (TUS)"
        open={Boolean(tusResult)}
        onCancel={() => setTusResult(null)}
        footer={[
          <Button key="close" type="primary" onClick={() => setTusResult(null)}>
            إغلاق
          </Button>,
        ]}
        width={620}
      >
        {tusResult && (
          <Space direction="vertical" size={14} style={{ width: '100%' }}>
            {!tusResult.tusUpload.configured && (
              <Alert
                type="warning"
                showIcon
                message="مفاتيح Bunny Stream غير مضبوطة في الخادم بعد"
                description="أضف BUNNY_LIBRARY_ID وBUNNY_API_KEY في ملف .env على الخادم لتوليد توقيع رفع حقيقي. لا تضع هذه المفاتيح في المتصفح أبدًا."
              />
            )}
            <Alert
              type="info"
              showIcon
              message="توقيع رفع مؤقت وصالح لفترة محدودة"
              description="يُستخدم هذا التوقيع لرفع الفيديو مباشرةً من متصفح المدرس إلى Bunny Stream دون تمرير مفتاح الـ API إلى الواجهة."
            />
            <div className="sanad-mono-box">
              {JSON.stringify(
                {
                  lessonId: tusResult.lessonId,
                  videoId: tusResult.tusUpload.videoId,
                  tusEndpoint: tusResult.tusUpload.tusEndpoint,
                  libraryId: tusResult.tusUpload.libraryId || '(not set)',
                  expirationTime: tusResult.tusUpload.expirationTime,
                  authorizationSignature: tusResult.tusUpload.authorizationSignature || '(not set)',
                },
                null,
                2,
              )}
            </div>
            <Button
              icon={<CopyOutlined />}
              onClick={() => void copyText(tusResult.videoId, 'معرّف الفيديو')}
            >
              نسخ Video ID
            </Button>
          </Space>
        )}
      </Modal>
    </Space>
  );
};

// ---------------- 3. Students & Devices Section ----------------
export const StudentsSection: React.FC = () => {
  const { message } = App.useApp();
  const [students, setStudents] = useState<AdminStudent[]>([]);
  const [devices, setDevices] = useState<AdminDeviceRow[]>([]);
  const [requests, setRequests] = useState<DeviceChangeRequest[]>([]);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [revokeModalOpen, setRevokeModalOpen] = useState(false);
  const [deviceIdInput, setDeviceIdInput] = useState('');

  const loadStudents = async (search = query) => {
    setLoading(true);
    try {
      const [s, d, r] = await Promise.all([
        adminApi.listStudents(search),
        adminApi.listDevices(),
        adminApi.listDeviceChangeRequests(),
      ]);
      setStudents(s);
      setDevices(d);
      setRequests(r);
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحميل بيانات الطلاب.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadStudents('');
  }, []);

  const handleToggleException = async (deviceId: string, allowed: boolean) => {
    try {
      await adminApi.toggleDeviceException(deviceId, allowed);
      message.success(allowed ? 'تم منح استثناء جهاز ثانٍ.' : 'تم إلغاء استثناء الجهاز الثاني.');
      await loadStudents();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحديث الاستثناء.');
    }
  };

  const handleRevokeSingleDevice = async (deviceId: string) => {
    try {
      await adminApi.revokeDevice(deviceId);
      message.success('تم إلغاء تفعيل الجهاز وإنهاء جميع جلساته.');
      await loadStudents();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إلغاء الجهاز.');
    }
  };

  const handleToggleStatus = async (student: AdminStudent) => {
    const nextStatus = student.status === 'active' ? 'suspended' : 'active';
    try {
      await adminApi.setStudentStatus(student.id, nextStatus);
      message.success(nextStatus === 'suspended' ? 'تم إيقاف حساب الطالب وإنهاء جلساته.' : 'تم تفعيل حساب الطالب.');
      await loadStudents();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحديث حالة الطالب.');
    }
  };

  const handleDecision = async (id: string, decision: 'approved' | 'rejected') => {
    try {
      await adminApi.decideDeviceChange(id, decision);
      message.success(decision === 'approved' ? 'تمت الموافقة وإلغاء الجهاز القديم.' : 'تم رفض الطلب.');
      await loadStudents();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تنفيذ القرار.');
    }
  };

  const handleRevokeDeviceById = async () => {
    const trimmed = deviceIdInput.trim();
    if (!trimmed) {
      message.warning('أدخل معرّف الجهاز أولًا.');
      return;
    }
    try {
      await adminApi.revokeDevice(trimmed);
      message.success('تم إلغاء تفعيل الجهاز وإنهاء جميع جلساته.');
      setDeviceIdInput('');
      setRevokeModalOpen(false);
      await loadStudents();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إلغاء الجهاز.');
    }
  };

  return (
    <Space direction="vertical" size={16} style={{ width: '100%' }}>
      <Row justify="space-between" align="middle" gutter={[12, 12]}>
        <Col>
          <Title level={4} style={{ margin: 0 }}>
            الطلاب والأجهزة
          </Title>
          <Text type="secondary">إدارة حالة الحسابات، الأجهزة النشطة، وطلبات تغيير الهاتف</Text>
        </Col>
        <Col>
          <Space wrap>
            <Button danger icon={<DeleteOutlined />} onClick={() => setRevokeModalOpen(true)}>
              إلغاء جهاز بمعرّف
            </Button>
            <Button icon={<ReloadOutlined />} onClick={() => void loadStudents()} loading={loading}>
              تحديث
            </Button>
          </Space>
        </Col>
      </Row>

      <Card className="sanad-card" bordered={false}>
        <Tabs
          items={[
            {
              key: 'students',
              label: `الطلاب (${students.length})`,
              children: (
                <Space direction="vertical" size={14} style={{ width: '100%' }}>
                  <Input
                    allowClear
                    prefix={<SearchOutlined />}
                    placeholder="ابحث بالاسم أو رقم الهاتف أو كود الطالب..."
                    value={query}
                    onChange={(e) => setQuery(e.target.value)}
                    onPressEnter={() => void loadStudents(query)}
                    style={{ maxWidth: 420 }}
                    suffix={
                      <Button type="link" size="small" onClick={() => void loadStudents(query)}>
                        بحث
                      </Button>
                    }
                  />
                  <Table<AdminStudent>
                    rowKey="id"
                    loading={loading}
                    dataSource={students}
                    scroll={{ x: 780 }}
                    pagination={{ pageSize: 10 }}
                    columns={[
                      {
                        title: 'الطالب',
                        dataIndex: 'fullName',
                        render: (name: string, row) => (
                          <div>
                            <Text strong>{name}</Text>
                            <div style={{ fontSize: 12, color: '#5f6c7d' }}>
                              {row.studentCode || 'بدون كود'}
                            </div>
                          </div>
                        ),
                      },
                      {
                        title: 'الهاتف',
                        dataIndex: 'phone',
                        render: (v: string) => <span dir="ltr">{v}</span>,
                      },
                      {
                        title: 'ولي الأمر',
                        dataIndex: 'guardianPhone',
                        render: (v: string | null) => <span dir="ltr">{v || '—'}</span>,
                      },
                      {
                        title: 'الأجهزة',
                        dataIndex: 'activeDevices',
                        width: 90,
                        align: 'center',
                        render: (v: number) => <span className="tabular-num">{v}</span>,
                      },
                      {
                        title: 'الاشتراك',
                        dataIndex: 'hasActiveSub',
                        width: 110,
                        render: (active: boolean) => (
                          <Tag color={active ? 'green' : 'default'}>{active ? 'نشط' : 'منتهي'}</Tag>
                        ),
                      },
                      {
                        title: 'الحساب',
                        dataIndex: 'status',
                        width: 100,
                        render: (st: AdminStudent['status']) => (
                          <Tag color={st === 'active' ? 'blue' : 'red'}>
                            {st === 'active' ? 'مفعّل' : 'موقوف'}
                          </Tag>
                        ),
                      },
                      {
                        title: 'إجراء',
                        width: 130,
                        render: (_, row) => (
                          <Popconfirm
                            title={
                              row.status === 'active'
                                ? 'إيقاف حساب الطالب وإنهاء جلساته؟'
                                : 'إعادة تفعيل حساب الطالب؟'
                            }
                            onConfirm={() => void handleToggleStatus(row)}
                          >
                            <Button size="small" danger={row.status === 'active'}>
                              {row.status === 'active' ? 'إيقاف' : 'تفعيل'}
                            </Button>
                          </Popconfirm>
                        ),
                      },
                    ]}
                  />
                </Space>
              ),
            },
            {
              key: 'devices',
              label: `الأجهزة المسجلة (${devices.filter((d) => !d.revokedAt).length})`,
              children: (
                <Table<AdminDeviceRow>
                  rowKey="id"
                  loading={loading}
                  dataSource={devices}
                  scroll={{ x: 760 }}
                  pagination={{ pageSize: 10 }}
                  columns={[
                    { title: 'الطالب', dataIndex: 'studentName' },
                    { title: 'الجهاز', dataIndex: 'model' },
                    { title: 'النظام', dataIndex: 'osVersion', width: 110 },
                    { title: 'Widevine', dataIndex: 'widevineLevel', width: 110 },
                    {
                      title: 'استثناء جهاز ثانٍ',
                      dataIndex: 'isExceptionAllowed',
                      width: 140,
                      render: (allowed: boolean, row) => (
                        <Switch
                          size="small"
                          checked={allowed}
                          disabled={Boolean(row.revokedAt)}
                          onChange={(checked) => void handleToggleException(row.id, checked)}
                        />
                      ),
                    },
                    {
                      title: 'الحالة',
                      dataIndex: 'revokedAt',
                      width: 100,
                      render: (revokedAt: string | null) => (
                        <Tag color={revokedAt ? 'red' : 'green'}>{revokedAt ? 'ملغى' : 'نشط'}</Tag>
                      ),
                    },
                    {
                      title: 'إجراء',
                      width: 110,
                      render: (_, row) =>
                        row.revokedAt ? (
                          <Text type="secondary">—</Text>
                        ) : (
                          <Popconfirm
                            title="تأكيد إلغاء الجهاز وإنهاء جلساته؟"
                            onConfirm={() => void handleRevokeSingleDevice(row.id)}
                          >
                            <Button size="small" danger icon={<DeleteOutlined />}>
                              إلغاء
                            </Button>
                          </Popconfirm>
                        ),
                    },
                  ]}
                />
              ),
            },
            {
              key: 'device-requests',
              label: `طلبات تغيير الجهاز (${requests.filter((r) => r.status === 'pending').length})`,
              children: (
                <Table<DeviceChangeRequest>
                  rowKey="id"
                  loading={loading}
                  dataSource={requests}
                  scroll={{ x: 700 }}
                  pagination={{ pageSize: 10 }}
                  columns={[
                    { title: 'الطالب', dataIndex: 'studentName' },
                    {
                      title: 'الهاتف',
                      dataIndex: 'phone',
                      render: (v: string) => <span dir="ltr">{v}</span>,
                    },
                    { title: 'السبب', dataIndex: 'reason' },
                    {
                      title: 'التاريخ',
                      dataIndex: 'createdAt',
                      render: (v: string) => formatDateTime(v),
                    },
                    {
                      title: 'الحالة',
                      dataIndex: 'status',
                      render: (st: DeviceChangeRequest['status']) => (
                        <Tag color={st === 'approved' ? 'green' : st === 'rejected' ? 'red' : 'gold'}>
                          {st === 'approved' ? 'مقبول' : st === 'rejected' ? 'مرفوض' : 'قيد المراجعة'}
                        </Tag>
                      ),
                    },
                    {
                      title: 'القرار',
                      width: 170,
                      render: (_, row) =>
                        row.status === 'pending' ? (
                          <Space>
                            <Button
                              size="small"
                              type="primary"
                              onClick={() => void handleDecision(row.id, 'approved')}
                            >
                              موافقة
                            </Button>
                            <Button
                              size="small"
                              danger
                              onClick={() => void handleDecision(row.id, 'rejected')}
                            >
                              رفض
                            </Button>
                          </Space>
                        ) : (
                          <Text type="secondary">تمت المراجعة</Text>
                        ),
                    },
                  ]}
                />
              ),
            },
          ]}
        />
      </Card>

      <Modal
        title="إلغاء جهاز مسجّل بمعرّف UUID"
        open={revokeModalOpen}
        onCancel={() => setRevokeModalOpen(false)}
        onOk={() => void handleRevokeDeviceById()}
        okText="إلغاء الجهاز"
        okButtonProps={{ danger: true }}
      >
        <Text type="secondary">
          سيتم إلغاء الجهاز فورًا وإنهاء جميع جلسات الدخول المرتبطة به.
        </Text>
        <Input
          style={{ marginTop: 12 }}
          placeholder="أدخل Device ID"
          dir="ltr"
          value={deviceIdInput}
          onChange={(e) => setDeviceIdInput(e.target.value)}
        />
      </Modal>
    </Space>
  );
};
