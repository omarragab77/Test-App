import React, { useEffect, useState } from 'react';
import {
  Alert,
  App,
  Button,
  Card,
  Col,
  Divider,
  Form,
  Input,
  InputNumber,
  Modal,
  Popconfirm,
  Rate,
  Row,
  Select,
  Space,
  Table,
  Tabs,
  Tag,
  Typography,
} from 'antd';
import {
  BellOutlined,
  CheckOutlined,
  CloseOutlined,
  CopyOutlined,
  DownloadOutlined,
  KeyOutlined,
  PlusOutlined,
  ReloadOutlined,
  StopOutlined,
} from '@ant-design/icons';
import {
  ActivationBatchResult,
  ActivationBatchRow,
  adminApi,
  AdminComment,
  AdminCourse,
  AdminExam,
  AdminPayment,
  AdminPlan,
  AuditLogRow,
  formatDateTime,
  formatEgp,
  HardLessonStat,
} from '../api/client';

const { Title, Text } = Typography;

// Neutralize CSV formula injection (=, +, -, @, tab, CR) before export
function csvSafeCell(value: string): string {
  const safe = /^[=+\-@\t\r]/.test(value) ? `'${value}` : value;
  return `"${safe.replace(/"/g, '""')}"`;
}

// ---------------- 4. Subscriptions, Plans, Codes & Payments ----------------
export const SubscriptionsSection: React.FC = () => {
  const { message } = App.useApp();
  const [plans, setPlans] = useState<AdminPlan[]>([]);
  const [payments, setPayments] = useState<AdminPayment[]>([]);
  const [batches, setBatches] = useState<ActivationBatchRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [batchResult, setBatchResult] = useState<ActivationBatchResult | null>(null);
  const [revokeBatchId, setRevokeBatchId] = useState('');
  const [manualLoading, setManualLoading] = useState(false);
  const [batchLoading, setBatchLoading] = useState(false);
  const [manualForm] = Form.useForm();
  const [batchForm] = Form.useForm();

  const load = async () => {
    setLoading(true);
    try {
      const [p, pay, b] = await Promise.all([
        adminApi.listPlans(),
        adminApi.listPayments(),
        adminApi.listActivationBatches(),
      ]);
      setPlans(p);
      setPayments(pay);
      setBatches(b);
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحميل بيانات الاشتراكات.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const handleManualActivate = async (values: {
    userId: string;
    planId: string;
    durationDays?: number;
    method?: string;
    reference?: string;
  }) => {
    setManualLoading(true);
    try {
      const idempKey = typeof crypto !== 'undefined' && crypto.randomUUID ? crypto.randomUUID() : `sub-${Date.now()}`;
      await adminApi.activateManualSubscription(values, idempKey);
      message.success('تم تفعيل الاشتراك وتسجيل الدفعة بنجاح.');
      manualForm.resetFields();
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تفعيل الاشتراك.');
    } finally {
      setManualLoading(false);
    }
  };

  const handleCreateBatch = async (values: { planId: string; label: string; quantity: number }) => {
    setBatchLoading(true);
    try {
      const res = await adminApi.createActivationBatch(values);
      setBatchResult(res);
      batchForm.resetFields();
      message.success(`تم توليد ${res.quantity} كود تفعيل بنجاح.`);
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر توليد دفعة الأكواد.');
    } finally {
      setBatchLoading(false);
    }
  };

  const handleRevokeBatch = async (idOverride?: string) => {
    const id = (idOverride ?? revokeBatchId).trim();
    if (!id) {
      message.warning('أدخل معرّف الدفعة (Batch ID).');
      return;
    }
    try {
      await adminApi.revokeActivationBatch(id);
      message.success('تم إلغاء دفعة الأكواد.');
      setRevokeBatchId('');
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إلغاء الدفعة.');
    }
  };

  const copyAllCodes = async () => {
    if (!batchResult) return;
    try {
      await navigator.clipboard.writeText(batchResult.codes.join('\n'));
      message.success('تم نسخ جميع الأكواد.');
    } catch {
      message.warning('تعذر النسخ التلقائي.');
    }
  };

  const downloadCsv = () => {
    if (!batchResult) return;
    const csvRows = ['code', ...batchResult.codes.map(csvSafeCell)];
    const blob = new Blob([`\uFEFF${csvRows.join('\n')}`], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `sanad-codes-${batchResult.batchId.slice(0, 8)}.csv`;
    link.click();
    URL.revokeObjectURL(url);
  };

  return (
    <Space direction="vertical" size={16} style={{ width: '100%' }}>
      <Row justify="space-between" align="middle" gutter={[12, 12]}>
        <Col>
          <Title level={4} style={{ margin: 0 }}>
            الاشتراكات والأكواد والمدفوعات
          </Title>
          <Text type="secondary">الباقات، التفعيل اليدوي، توليد وإلغاء دفعات الأكواد، وسجل الدفعات</Text>
        </Col>
        <Col>
          <Button icon={<ReloadOutlined />} onClick={() => void load()} loading={loading}>
            تحديث
          </Button>
        </Col>
      </Row>

      <Row gutter={[16, 16]}>
        <Col xs={24} lg={12}>
          <Card className="sanad-card" bordered={false} title="تفعيل اشتراك يدوي">
            <Form
              form={manualForm}
              layout="vertical"
              initialValues={{ method: 'cash_center' }}
              onFinish={handleManualActivate}
            >
              <Form.Item name="userId" label="معرّف الطالب (User UUID)" rules={[{ required: true }]}>
                <Input dir="ltr" placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx" />
              </Form.Item>
              <Form.Item name="planId" label="الباقة" rules={[{ required: true }]}>
                <Select
                  placeholder="اختر الباقة"
                  options={plans.map((p) => ({
                    value: p.id,
                    label: `${p.name} — ${formatEgp(p.pricePiasters)}`,
                  }))}
                />
              </Form.Item>
              <Row gutter={12}>
                <Col span={12}>
                  <Form.Item name="durationDays" label="مدة مخصصة (أيام)">
                    <InputNumber min={1} max={365} style={{ width: '100%' }} placeholder="افتراضي الباقة" />
                  </Form.Item>
                </Col>
                <Col span={12}>
                  <Form.Item name="method" label="طريقة الدفع">
                    <Select
                      options={[
                        { value: 'cash_center', label: 'نقدي بالسنتر' },
                        { value: 'vodafone_cash', label: 'فودافون كاش' },
                        { value: 'instapay', label: 'إنستاباي' },
                      ]}
                    />
                  </Form.Item>
                </Col>
              </Row>
              <Form.Item name="reference" label="مرجع الإيصال (اختياري)">
                <Input placeholder="رقم التحويل أو الإيصال" />
              </Form.Item>
              <Button type="primary" htmlType="submit" block loading={manualLoading}>
                تفعيل الاشتراك الآن
              </Button>
            </Form>
          </Card>
        </Col>

        <Col xs={24} lg={12}>
          <Card className="sanad-card" bordered={false} title="توليد دفعة أكواد مسبقة الدفع">
            <Form
              form={batchForm}
              layout="vertical"
              initialValues={{ quantity: 20 }}
              onFinish={handleCreateBatch}
            >
              <Form.Item name="planId" label="الباقة" rules={[{ required: true }]}>
                <Select
                  placeholder="اختر الباقة"
                  options={plans.map((p) => ({
                    value: p.id,
                    label: `${p.name} — ${formatEgp(p.pricePiasters)}`,
                  }))}
                />
              </Form.Item>
              <Form.Item name="label" label="اسم الدفعة" rules={[{ required: true }]}>
                <Input placeholder="مثال: دفعة مكتبة النور - ديسمبر" />
              </Form.Item>
              <Form.Item name="quantity" label="عدد الأكواد (1 إلى 200)" rules={[{ required: true }]}>
                <InputNumber min={1} max={200} style={{ width: '100%' }} />
              </Form.Item>
              <Button type="primary" icon={<KeyOutlined />} htmlType="submit" block loading={batchLoading}>
                توليد الأكواد (تُعرض مرة واحدة)
              </Button>
            </Form>

            <Divider style={{ margin: '18px 0' }} />
            <Text strong style={{ fontSize: 13 }}>
              إلغاء دفعة أكواد كاملة
            </Text>
            <Space.Compact style={{ width: '100%', marginTop: 8 }}>
              <Input
                dir="ltr"
                placeholder="Batch ID"
                value={revokeBatchId}
                onChange={(e) => setRevokeBatchId(e.target.value)}
              />
              <Popconfirm title="تأكيد إلغاء جميع الأكواد غير المستخدمة في هذه الدفعة؟" onConfirm={() => void handleRevokeBatch()}>
                <Button danger icon={<StopOutlined />}>
                  إلغاء
                </Button>
              </Popconfirm>
            </Space.Compact>
          </Card>
        </Col>
      </Row>

      <Card className="sanad-card" bordered={false}>
        <Tabs
          items={[
            {
              key: 'plans',
              label: `الباقات (${plans.length})`,
              children: (
                <Table<AdminPlan>
                  rowKey="id"
                  loading={loading}
                  dataSource={plans}
                  pagination={false}
                  columns={[
                    { title: 'اسم الباقة', dataIndex: 'name' },
                    {
                      title: 'المدة',
                      dataIndex: 'durationDays',
                      render: (d: number | null) => (d ? `${d} يوم` : 'مفتوحة'),
                    },
                    {
                      title: 'السعر',
                      dataIndex: 'pricePiasters',
                      render: (p: number) => <span className="tabular-num">{formatEgp(p)}</span>,
                    },
                    {
                      title: 'الحالة',
                      dataIndex: 'isActive',
                      render: (a: boolean) => <Tag color={a ? 'green' : 'default'}>{a ? 'متاحة' : 'موقوفة'}</Tag>,
                    },
                  ]}
                />
              ),
            },
            {
              key: 'batches',
              label: `دفعات الأكواد (${batches.length})`,
              children: (
                <Table<ActivationBatchRow>
                  rowKey="id"
                  loading={loading}
                  dataSource={batches}
                  scroll={{ x: 740 }}
                  pagination={{ pageSize: 10 }}
                  columns={[
                    { title: 'اسم الدفعة', dataIndex: 'label' },
                    { title: 'الباقة', dataIndex: 'planName' },
                    {
                      title: 'الاستخدام',
                      width: 120,
                      align: 'center',
                      render: (_, row) => (
                        <span className="tabular-num">
                          {row.redeemedCount} / {row.quantity}
                        </span>
                      ),
                    },
                    {
                      title: 'الحالة',
                      dataIndex: 'revokedAt',
                      width: 110,
                      render: (revokedAt: string | null) => (
                        <Tag color={revokedAt ? 'red' : 'green'}>{revokedAt ? 'ملغاة' : 'نشطة'}</Tag>
                      ),
                    },
                    {
                      title: 'تاريخ الإنشاء',
                      dataIndex: 'createdAt',
                      render: (v: string) => formatDateTime(v),
                    },
                    {
                      title: 'إجراء',
                      width: 120,
                      render: (_, row) =>
                        row.revokedAt ? (
                          <Text type="secondary">—</Text>
                        ) : (
                          <Popconfirm
                            title="تأكيد إلغاء الأكواد غير المستخدمة في هذه الدفعة؟"
                            onConfirm={() => void handleRevokeBatch(row.id)}
                          >
                            <Button size="small" danger icon={<StopOutlined />}>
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
              key: 'payments',
              label: `سجل المدفوعات (${payments.length})`,
              children: (
                <Table<AdminPayment>
                  rowKey="id"
                  loading={loading}
                  dataSource={payments}
                  scroll={{ x: 680 }}
                  pagination={{ pageSize: 10 }}
                  columns={[
                    { title: 'الطالب', dataIndex: 'studentName' },
                    {
                      title: 'المبلغ',
                      dataIndex: 'amountPiasters',
                      render: (p: number) => <span className="tabular-num">{formatEgp(p)}</span>,
                    },
                    { title: 'الطريقة', dataIndex: 'method' },
                    { title: 'المرجع', dataIndex: 'reference', render: (v: string | null) => v || '—' },
                    { title: 'الحالة', dataIndex: 'status', render: (s: string) => <Tag color="green">{s}</Tag> },
                    { title: 'التاريخ', dataIndex: 'createdAt', render: (v: string) => formatDateTime(v) },
                  ]}
                />
              ),
            },
          ]}
        />
      </Card>

      <Modal
        title="أكواد التفعيل الجديدة — احفظها الآن"
        open={Boolean(batchResult)}
        onCancel={() => setBatchResult(null)}
        width={680}
        footer={[
          <Button key="copy" icon={<CopyOutlined />} onClick={() => void copyAllCodes()}>
            نسخ الكل
          </Button>,
          <Button key="csv" icon={<DownloadOutlined />} onClick={downloadCsv}>
            تحميل CSV
          </Button>,
          <Button key="close" type="primary" onClick={() => setBatchResult(null)}>
            تم الحفظ
          </Button>,
        ]}
      >
        {batchResult && (
          <Space direction="vertical" size={14} style={{ width: '100%' }}>
            <Alert
              type="warning"
              showIcon
              message="تُعرض هذه الأكواد مرة واحدة فقط لأسباب أمنية"
              description={`تُحفظ بصمة SHA-256 + Pepper فقط داخل PostgreSQL. معرّف الدفعة (Batch ID): ${batchResult.batchId}`}
            />
            <div className="sanad-code-grid">
              {batchResult.codes.map((code) => (
                <div key={code} className="sanad-code-pill">
                  {code}
                </div>
              ))}
            </div>
          </Space>
        )}
      </Modal>
    </Space>
  );
};

// ---------------- 5. Exams & Questions Section ----------------
export const ExamsSection: React.FC = () => {
  const { message } = App.useApp();
  const [exams, setExams] = useState<AdminExam[]>([]);
  const [courses, setCourses] = useState<AdminCourse[]>([]);
  const [loading, setLoading] = useState(true);
  const [examModalOpen, setExamModalOpen] = useState(false);
  const [targetExam, setTargetExam] = useState<AdminExam | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [questionType, setQuestionType] = useState<'mcq' | 'true_false'>('mcq');
  const [examForm] = Form.useForm();
  const [qForm] = Form.useForm();

  const load = async () => {
    setLoading(true);
    try {
      const [e, c] = await Promise.all([adminApi.listExams(), adminApi.listCourses()]);
      setExams(e);
      setCourses(c);
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحميل الامتحانات.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const handleCreateExam = async (values: {
    courseId: string;
    title: string;
    durationMinutes: number;
    attemptsAllowed: number;
  }) => {
    setSubmitting(true);
    try {
      await adminApi.createExam(values);
      message.success('تم إنشاء الامتحان.');
      setExamModalOpen(false);
      examForm.resetFields();
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إنشاء الامتحان.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAddQuestion = async (values: {
    type: 'mcq' | 'true_false';
    prompt: string;
    option0?: string;
    option1?: string;
    option2?: string;
    option3?: string;
    correctIndex: number;
    explanation?: string;
    points: number;
  }) => {
    if (!targetExam) return;
    setSubmitting(true);
    try {
      const options =
        values.type === 'true_false'
          ? ['صواب', 'خطأ']
          : [values.option0, values.option1, values.option2, values.option3]
              .map((o) => (o || '').trim())
              .filter(Boolean);
      await adminApi.addExamQuestion(targetExam.id, {
        type: values.type,
        prompt: values.prompt,
        options,
        correctIndex: values.correctIndex,
        explanation: values.explanation,
        points: values.points,
      });
      message.success('تم إضافة السؤال إلى الامتحان.');
      qForm.resetFields();
      setTargetExam(null);
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إضافة السؤال.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Space direction="vertical" size={16} style={{ width: '100%' }}>
      <Row justify="space-between" align="middle" gutter={[12, 12]}>
        <Col>
          <Title level={4} style={{ margin: 0 }}>
            الامتحانات وبنك الأسئلة
          </Title>
          <Text type="secondary">إنشاء الامتحانات وإضافة أسئلة اختيار متعدد أو صواب/خطأ</Text>
        </Col>
        <Col>
          <Space>
            <Button icon={<ReloadOutlined />} onClick={() => void load()} loading={loading}>
              تحديث
            </Button>
            <Button type="primary" icon={<PlusOutlined />} onClick={() => setExamModalOpen(true)}>
              امتحان جديد
            </Button>
          </Space>
        </Col>
      </Row>

      <Card className="sanad-card" bordered={false}>
        <Table<AdminExam>
          rowKey="id"
          loading={loading}
          dataSource={exams}
          scroll={{ x: 680 }}
          pagination={{ pageSize: 10 }}
          columns={[
            { title: 'عنوان الامتحان', dataIndex: 'title' },
            { title: 'الكورس', dataIndex: 'courseTitle' },
            {
              title: 'المدة',
              dataIndex: 'durationMinutes',
              render: (m: number) => `${m} دقيقة`,
            },
            { title: 'المحاولات', dataIndex: 'attemptsAllowed', align: 'center' },
            { title: 'الأسئلة', dataIndex: 'questionCount', align: 'center' },
            {
              title: 'الإجراءات',
              width: 150,
              render: (_, row) => (
                <Button size="small" icon={<PlusOutlined />} onClick={() => setTargetExam(row)}>
                  إضافة سؤال
                </Button>
              ),
            },
          ]}
        />
      </Card>

      <Modal
        title="إنشاء امتحان جديد"
        open={examModalOpen}
        onCancel={() => setExamModalOpen(false)}
        footer={null}
      >
        <Form
          form={examForm}
          layout="vertical"
          initialValues={{ durationMinutes: 20, attemptsAllowed: 2 }}
          onFinish={handleCreateExam}
        >
          <Form.Item name="courseId" label="الكورس" rules={[{ required: true }]}>
            <Select options={courses.map((c) => ({ value: c.id, label: c.title }))} />
          </Form.Item>
          <Form.Item name="title" label="عنوان الامتحان" rules={[{ required: true }]}>
            <Input placeholder="مثال: اختبار الوحدة الأولى" />
          </Form.Item>
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="durationMinutes" label="المدة (دقائق)" rules={[{ required: true }]}>
                <InputNumber min={5} max={180} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="attemptsAllowed" label="المحاولات المسموحة" rules={[{ required: true }]}>
                <InputNumber min={1} max={10} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
          </Row>
          <Button type="primary" htmlType="submit" block loading={submitting}>
            إنشاء الامتحان
          </Button>
        </Form>
      </Modal>

      <Modal
        title={targetExam ? `إضافة سؤال إلى: ${targetExam.title}` : 'إضافة سؤال'}
        open={Boolean(targetExam)}
        onCancel={() => setTargetExam(null)}
        footer={null}
      >
        <Form
          form={qForm}
          layout="vertical"
          initialValues={{ type: 'mcq', correctIndex: 0, points: 5 }}
          onFinish={handleAddQuestion}
        >
          <Form.Item name="type" label="نوع السؤال">
            <Select
              onChange={(val: 'mcq' | 'true_false') => setQuestionType(val)}
              options={[
                { value: 'mcq', label: 'اختيار من متعدد' },
                { value: 'true_false', label: 'صواب أو خطأ' },
              ]}
            />
          </Form.Item>
          <Form.Item name="prompt" label="نص السؤال" rules={[{ required: true }]}>
            <Input.TextArea rows={2} />
          </Form.Item>
          {questionType === 'mcq' && (
            <>
              <Form.Item name="option0" label="الاختيار 1" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
              <Form.Item name="option1" label="الاختيار 2" rules={[{ required: true }]}>
                <Input />
              </Form.Item>
              <Form.Item name="option2" label="الاختيار 3">
                <Input />
              </Form.Item>
              <Form.Item name="option3" label="الاختيار 4">
                <Input />
              </Form.Item>
            </>
          )}
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="correctIndex" label="فهرس الإجابة الصحيحة (يبدأ من 0)">
                <InputNumber min={0} max={questionType === 'mcq' ? 3 : 1} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="points" label="الدرجة">
                <InputNumber min={1} max={100} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="explanation" label="تفسير الإجابة (اختياري)">
            <Input.TextArea rows={2} />
          </Form.Item>
          <Button type="primary" htmlType="submit" block loading={submitting}>
            حفظ السؤال
          </Button>
        </Form>
      </Modal>
    </Space>
  );
};

// ---------------- 6. Feedback, Comments & Hard Lessons ----------------
export const FeedbackSection: React.FC = () => {
  const { message } = App.useApp();
  const [comments, setComments] = useState<AdminComment[]>([]);
  const [hardLessons, setHardLessons] = useState<HardLessonStat[]>([]);
  const [loading, setLoading] = useState(true);

  const load = async () => {
    setLoading(true);
    try {
      const [c, h] = await Promise.all([adminApi.listComments(), adminApi.getHardLessons()]);
      setComments(c);
      setHardLessons(h);
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحميل التفاعل.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  const handleModerate = async (id: string, status: 'approved' | 'rejected') => {
    try {
      await adminApi.moderateComment(id, status);
      message.success(status === 'approved' ? 'تم اعتماد التعليق ونشره.' : 'تم رفض التعليق.');
      await load();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تنفيذ المراجعة.');
    }
  };

  return (
    <Space direction="vertical" size={16} style={{ width: '100%' }}>
      <Row justify="space-between" align="middle">
        <Col>
          <Title level={4} style={{ margin: 0 }}>
            التعليقات وتقرير الدروس الصعبة
          </Title>
          <Text type="secondary">الإشراف على أسئلة الطلاب ورصد الدروس التي تحتاج إعادة شرح</Text>
        </Col>
        <Col>
          <Button icon={<ReloadOutlined />} onClick={() => void load()} loading={loading}>
            تحديث
          </Button>
        </Col>
      </Row>

      <Card className="sanad-card" bordered={false}>
        <Tabs
          items={[
            {
              key: 'comments',
              label: `التعليقات (${comments.filter((c) => c.status === 'pending_moderation').length} بانتظار المراجعة)`,
              children: (
                <Table<AdminComment>
                  rowKey="id"
                  loading={loading}
                  dataSource={comments}
                  scroll={{ x: 760 }}
                  pagination={{ pageSize: 10 }}
                  columns={[
                    { title: 'الطالب', dataIndex: 'authorName', width: 150 },
                    { title: 'الدرس', dataIndex: 'lessonTitle', width: 180 },
                    { title: 'المحتوى', dataIndex: 'content' },
                    {
                      title: 'الحالة',
                      dataIndex: 'status',
                      width: 130,
                      render: (s: AdminComment['status']) => (
                        <Tag color={s === 'approved' ? 'green' : s === 'rejected' ? 'red' : 'gold'}>
                          {s === 'approved' ? 'معتمد' : s === 'rejected' ? 'مرفوض' : 'بانتظار'}
                        </Tag>
                      ),
                    },
                    {
                      title: 'إجراء',
                      width: 150,
                      render: (_, row) =>
                        row.status === 'pending_moderation' ? (
                          <Space>
                            <Button
                              size="small"
                              type="primary"
                              icon={<CheckOutlined />}
                              onClick={() => void handleModerate(row.id, 'approved')}
                            >
                              اعتماد
                            </Button>
                            <Button
                              size="small"
                              danger
                              icon={<CloseOutlined />}
                              onClick={() => void handleModerate(row.id, 'rejected')}
                            >
                              رفض
                            </Button>
                          </Space>
                        ) : (
                          <Text type="secondary">مُراجع</Text>
                        ),
                    },
                  ]}
                />
              ),
            },
            {
              key: 'hard-lessons',
              label: `الدروس الصعبة (${hardLessons.length})`,
              children: (
                <Table<HardLessonStat>
                  rowKey="id"
                  loading={loading}
                  dataSource={hardLessons}
                  scroll={{ x: 640 }}
                  pagination={{ pageSize: 10 }}
                  columns={[
                    { title: 'الدرس', dataIndex: 'title' },
                    { title: 'الكورس', dataIndex: 'courseTitle' },
                    {
                      title: 'لم أفهم',
                      dataIndex: 'notUnderstoodCount',
                      align: 'center',
                      render: (v: number) => <Tag color={v > 0 ? 'red' : 'default'}>{v}</Tag>,
                    },
                    {
                      title: 'فهم جزئي',
                      dataIndex: 'partialCount',
                      align: 'center',
                      render: (v: number) => <Tag color={v > 0 ? 'gold' : 'default'}>{v}</Tag>,
                    },
                    {
                      title: 'متوسط التقييم',
                      dataIndex: 'avgRating',
                      render: (v: number | null) => (v != null ? <Rate disabled allowHalf value={v} /> : '—'),
                    },
                  ]}
                />
              ),
            },
          ]}
        />
      </Card>
    </Space>
  );
};

// ---------------- 7. Notifications Broadcast ----------------
export const NotificationsSection: React.FC = () => {
  const { message } = App.useApp();
  const [courses, setCourses] = useState<AdminCourse[]>([]);
  const [sending, setSending] = useState(false);
  const [form] = Form.useForm();

  useEffect(() => {
    adminApi
      .listCourses()
      .then(setCourses)
      .catch(() => {
        /* ignore for roles without course listing */
      });
  }, []);

  const handleBroadcast = async (values: {
    title: string;
    body: string;
    courseId?: string;
    category: string;
  }) => {
    setSending(true);
    try {
      await adminApi.broadcastNotification(values);
      message.success('تم إرسال الإشعار بنجاح.');
      form.resetFields();
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر إرسال الإشعار.');
    } finally {
      setSending(false);
    }
  };

  return (
    <Space direction="vertical" size={16} style={{ width: '100%', maxWidth: 680 }}>
      <div>
        <Title level={4} style={{ margin: 0 }}>
          إرسال إشعار للطلاب
        </Title>
        <Text type="secondary">يصل الإشعار لجميع الطلاب أو لطلاب كورس محدد</Text>
      </div>
      <Card className="sanad-card" bordered={false}>
        <Form
          form={form}
          layout="vertical"
          initialValues={{ category: 'lesson' }}
          onFinish={handleBroadcast}
        >
          <Form.Item name="title" label="عنوان الإشعار" rules={[{ required: true }]}>
            <Input placeholder="مثال: تم نشر حصة مراجعة جديدة" />
          </Form.Item>
          <Form.Item name="body" label="نص الرسالة" rules={[{ required: true }]}>
            <Input.TextArea rows={4} placeholder="اكتب تفاصيل الإشعار للطلاب..." />
          </Form.Item>
          <Row gutter={12}>
            <Col xs={24} sm={12}>
              <Form.Item name="courseId" label="استهداف كورس (اختياري)">
                <Select
                  allowClear
                  placeholder="جميع الطلاب"
                  options={courses.map((c) => ({ value: c.id, label: c.title }))}
                />
              </Form.Item>
            </Col>
            <Col xs={24} sm={12}>
              <Form.Item name="category" label="التصنيف">
                <Select
                  options={[
                    { value: 'lesson', label: 'درس جديد' },
                    { value: 'exam', label: 'امتحان' },
                    { value: 'announcement', label: 'إعلان عام' },
                  ]}
                />
              </Form.Item>
            </Col>
          </Row>
          <Button type="primary" icon={<BellOutlined />} htmlType="submit" block loading={sending}>
            بث الإشعار الآن
          </Button>
        </Form>
      </Card>
    </Space>
  );
};

// ---------------- 8. Immutable Audit Logs ----------------
export const AuditLogsSection: React.FC = () => {
  const { message } = App.useApp();
  const [rows, setRows] = useState<AuditLogRow[]>([]);
  const [loading, setLoading] = useState(true);

  const load = async () => {
    setLoading(true);
    try {
      setRows(await adminApi.listAuditLogs());
    } catch (err) {
      message.error(err instanceof Error ? err.message : 'تعذر تحميل سجل التعديلات.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void load();
  }, []);

  return (
    <Space direction="vertical" size={16} style={{ width: '100%' }}>
      <Row justify="space-between" align="middle">
        <Col>
          <Title level={4} style={{ margin: 0 }}>
            سجل التعديلات الإدارية (Audit Log)
          </Title>
          <Text type="secondary">سجل غير قابل للتعديل يوثّق من نفّذ كل إجراء ومتى</Text>
        </Col>
        <Col>
          <Button icon={<ReloadOutlined />} onClick={() => void load()} loading={loading}>
            تحديث
          </Button>
        </Col>
      </Row>
      <Card className="sanad-card" bordered={false}>
        <Table<AuditLogRow>
          rowKey="id"
          loading={loading}
          dataSource={rows}
          scroll={{ x: 760 }}
          pagination={{ pageSize: 15 }}
          columns={[
            { title: 'المسؤول', dataIndex: 'actorName', width: 160 },
            {
              title: 'الإجراء',
              dataIndex: 'action',
              render: (a: string) => <Tag color="blue">{a}</Tag>,
            },
            { title: 'نوع الكيان', dataIndex: 'entityType', width: 150 },
            {
              title: 'معرّف الكيان',
              dataIndex: 'entityId',
              render: (v: string | null) => <span dir="ltr" style={{ fontSize: 12 }}>{v || '—'}</span>,
            },
            {
              title: 'الوقت',
              dataIndex: 'createdAt',
              width: 170,
              render: (v: string) => formatDateTime(v),
            },
          ]}
        />
      </Card>
    </Space>
  );
};
