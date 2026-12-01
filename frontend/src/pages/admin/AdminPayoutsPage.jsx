import { useCallback, useState } from 'react';
import {
  Alert, Button, DatePicker, Descriptions, Form, Input, Modal, Select, Space, Spin, Table, Tag, Typography,
} from 'antd';
import { CheckOutlined, CloseOutlined, EyeOutlined, PlusOutlined, ReloadOutlined } from '@ant-design/icons';
import dayjs from 'dayjs';
import { useApiResource } from '../../hooks/useApiResource';
import { clearRequestKey, financeApi, requestKey } from '../../services/financeApi';
import { storeApi } from '../../services/storeApi';
import { confirmDialog, toast } from '../../components/feedback';
import { formatDateTime, formatVnd as money } from '../../utils/format';
import { financeErrorMessage, payoutStatusMeta } from '../../utils/financeMeta';
import { StatusTag } from './adminShared';
import '../store/storePages.css';

const { RangePicker } = DatePicker;

export default function AdminPayoutsPage() {
  const [storeId, setStoreId] = useState();
  const [status, setStatus] = useState();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [detail, setDetail] = useState(null);
  const [loadingDetail, setLoadingDetail] = useState(false);

  const [createOpen, setCreateOpen] = useState(false);
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState('');
  const [createForm] = Form.useForm();

  const [paidTarget, setPaidTarget] = useState(null);
  const [paying, setPaying] = useState(false);
  const [paidForm] = Form.useForm();

  const [cancellingId, setCancellingId] = useState(null);

  const loadPayouts = useCallback(() => financeApi.adminPayouts({
    ...(storeId ? { storeId } : {}),
    ...(status ? { status } : {}),
    page,
    size,
  }), [storeId, status, page, size]);

  const loadStores = useCallback(
    () => storeApi.adminAllStores().catch(() => ({ list: [], byId: {} })),
    [],
  );

  const payouts = useApiResource(loadPayouts);
  const stores = useApiResource(loadStores);
  const storeList = stores.data?.list || [];
  const storeById = stores.data?.byId || {};
  const storeOptions = storeList.map((store) => ({
    value: store.id,
    label: `${store.name} (#${store.id})`,
  }));

  function storeLabel(id) {
    const found = storeById[id];
    return found ? `${found.name} (#${id})` : `Cửa hàng #${id}`;
  }

  async function openDetail(id) {
    setLoadingDetail(true);
    try {
      setDetail(await financeApi.adminPayout(id));
    } catch (failure) {
      toast.error(failure.message || 'Không tải được chi tiết kỳ chi trả');
    } finally {
      setLoadingDetail(false);
    }
  }

  function openCreate() {
    setCreateError('');
    createForm.setFieldsValue({
      storeId: storeId || undefined,
      range: [dayjs().subtract(29, 'day'), dayjs()],
    });
    setCreateOpen(true);
  }

  async function submitCreate(values) {
    if (creating || !values.range?.[0] || !values.range?.[1]) return;
    const from = values.range[0].format('YYYY-MM-DD');
    const to = values.range[1].format('YYYY-MM-DD');
    const scope = `admin_payout:${values.storeId}:${from}:${to}`;
    const key = requestKey(scope);
    setCreating(true);
    setCreateError('');
    try {
      const created = await financeApi.createAdminPayout({ storeId: values.storeId, from, to }, key);
      clearRequestKey(scope);
      setCreateOpen(false);
      createForm.resetFields();
      payouts.reload();
      toast.success(`Đã tạo kỳ chi trả ${created.payoutCode || `#${created.id}`}`);
      if (created?.id) openDetail(created.id);
    } catch (failure) {
      if (failure.status >= 400 && failure.status < 500) clearRequestKey(scope);
      const message = financeErrorMessage(failure, 'Không tạo được kỳ chi trả');
      setCreateError(message);
      toast.error(message);
    } finally {
      setCreating(false);
    }
  }

  function openPaid(record) {
    setPaidTarget(record);
    paidForm.setFieldsValue({ transferRef: '' });
  }

  async function submitPaid(values) {
    if (!paidTarget || paying) return;
    setPaying(true);
    try {
      const updated = await financeApi.markAdminPayoutPaid(paidTarget.id, values.transferRef.trim());
      setPaidTarget(null);
      paidForm.resetFields();
      payouts.reload();
      toast.success(`Đã xác nhận chi trả ${updated.payoutCode || `#${updated.id}`}`);
      if (detail?.id === updated.id) openDetail(updated.id);
    } catch (failure) {
      toast.error(financeErrorMessage(failure, 'Không xác nhận được chi trả'));
    } finally {
      setPaying(false);
    }
  }

  function confirmCancelPayout(record) {
    confirmDialog({
      title: `Hủy kỳ chi trả ${record.payoutCode || `#${record.id}`}?`,
      content: 'Các đơn hàng trong kỳ này sẽ được giải phóng để có thể gom vào kỳ chi trả mới.',
      okText: 'Xác nhận hủy',
      cancelText: 'Quay lại',
      danger: true,
      onOk: async () => {
        setCancellingId(record.id);
        try {
          const updated = await financeApi.cancelAdminPayout(record.id);
          payouts.reload();
          toast.success(`Đã hủy kỳ chi trả ${updated.payoutCode || `#${updated.id}`}`);
          if (detail?.id === updated.id) openDetail(updated.id);
        } catch (failure) {
          toast.error(financeErrorMessage(failure, 'Không hủy được kỳ chi trả'));
        } finally {
          setCancellingId(null);
        }
      },
    });
  }

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>TÀI CHÍNH HỆ THỐNG</span>
        <h1>Quản lý chi trả cửa hàng</h1>
        <p>Tạo kỳ chi trả từ đơn hoàn tất chưa thanh toán cho đối tác, xác nhận chuyển khoản hoặc hủy kỳ chờ.</p>
      </div>
      <Space wrap>
        <Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>Tạo kỳ chi trả</Button>
        <Button icon={<ReloadOutlined />} onClick={payouts.reload}>Làm mới</Button>
      </Space>
    </div>

    <div className="store-filters">
      <Select
        allowClear
        showSearch
        optionFilterProp="label"
        placeholder="Lọc theo cửa hàng"
        style={{ minWidth: 250 }}
        value={storeId}
        onChange={(value) => { setStoreId(value); setPage(0); }}
        options={storeOptions}
      />
      <Select
        allowClear
        placeholder="Trạng thái kỳ chi trả"
        style={{ minWidth: 190 }}
        value={status}
        onChange={(value) => { setStatus(value); setPage(0); }}
        options={Object.entries(payoutStatusMeta).map(([value, meta]) => ({ value, label: meta.label }))}
      />
      <Button onClick={() => { setStoreId(undefined); setStatus(undefined); setPage(0); }}>Xóa lọc</Button>
    </div>

    {payouts.error && <Alert type="error" showIcon message={payouts.error} style={{ marginBottom: 16 }} />}

    <Table
      rowKey="id"
      loading={payouts.loading}
      dataSource={payouts.data?.items || []}
      scroll={{ x: 1120 }}
      pagination={{
        current: page + 1,
        pageSize: size,
        total: payouts.data?.total || 0,
        showSizeChanger: true,
        pageSizeOptions: [10, 20, 50],
        onChange: (nextPage, nextSize) => {
          setPage(nextSize === size ? nextPage - 1 : 0);
          setSize(nextSize);
        },
      }}
      columns={[
        {
          title: 'Mã kỳ',
          dataIndex: 'payoutCode',
          render: (code, record) => <Typography.Text strong>{code || `#${record.id}`}</Typography.Text>,
        },
        { title: 'Cửa hàng', dataIndex: 'storeId', render: storeLabel },
        { title: 'Khoảng ngày', render: (_, row) => `${row.periodFrom} → ${row.periodTo}` },
        { title: 'Số đơn', dataIndex: 'orderCount', width: 80 },
        { title: 'Doanh thu', dataIndex: 'grossAmount', render: money },
        { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
        { title: 'Thực nhận', dataIndex: 'netAmount', render: money },
        {
          title: 'Tài khoản nhận',
          render: (_, row) => `${row.bankName || ''} ${row.bankAccountNo || ''}`.trim() || '—',
        },
        {
          title: 'Trạng thái',
          dataIndex: 'status',
          render: (value) => <StatusTag meta={payoutStatusMeta} value={value} />,
        },
        { title: 'Mã CK', dataIndex: 'transferRef', render: (v) => v || '—' },
        {
          title: 'Thao tác',
          render: (_, record) => <Space>
            <Button size="small" icon={<EyeOutlined />} loading={loadingDetail} onClick={() => openDetail(record.id)}>
              Xem
            </Button>
            {record.status === 'PENDING' && <>
              <Button size="small" type="primary" icon={<CheckOutlined />} onClick={() => openPaid(record)}>
                Đã chi trả
              </Button>
              <Button
                size="small"
                danger
                icon={<CloseOutlined />}
                loading={cancellingId === record.id}
                onClick={() => confirmCancelPayout(record)}
              >
                Hủy kỳ
              </Button>
            </>}
          </Space>,
        },
      ]}
    />

    <Modal
      title={detail ? `Chi tiết kỳ chi trả ${detail.payoutCode || `#${detail.id}`}` : 'Chi tiết kỳ chi trả'}
      open={Boolean(detail)}
      width={800}
      onCancel={() => setDetail(null)}
      footer={<Space>
        <Button onClick={() => setDetail(null)}>Đóng</Button>
        {detail?.status === 'PENDING' && <>
          <Button
            danger
            icon={<CloseOutlined />}
            loading={cancellingId === detail.id}
            onClick={() => confirmCancelPayout(detail)}
          >
            Hủy kỳ
          </Button>
          <Button type="primary" icon={<CheckOutlined />} onClick={() => openPaid(detail)}>
            Xác nhận đã chi trả
          </Button>
        </>}
      </Space>}
    >
      {loadingDetail && <Spin />}
      {detail && <>
        <Descriptions bordered size="small" column={{ xs: 1, sm: 2 }} style={{ marginBottom: 16 }} items={[
          { key: 'store', label: 'Cửa hàng', children: storeLabel(detail.storeId) },
          { key: 'period', label: 'Khoảng ngày', children: `${detail.periodFrom} → ${detail.periodTo}` },
          { key: 'status', label: 'Trạng thái', children: <StatusTag meta={payoutStatusMeta} value={detail.status} /> },
          { key: 'count', label: 'Số đơn hàng', children: detail.orderCount },
          { key: 'gross', label: 'Doanh thu', children: money(detail.grossAmount) },
          { key: 'fee', label: 'Hoa hồng', children: money(detail.commissionAmount) },
          { key: 'net', label: 'Thực nhận', children: <Typography.Text strong>{money(detail.netAmount)}</Typography.Text> },
          { key: 'bank', label: 'Tài khoản nhận', children: `${detail.bankName || ''} · ${detail.bankAccountNo || ''} (${detail.bankAccountName || ''})` },
          { key: 'transfer', label: 'Mã chuyển khoản', children: detail.transferRef || 'Chưa có' },
          { key: 'createdAt', label: 'Tạo lúc', children: formatDateTime(detail.createdAt) },
          { key: 'paidAt', label: 'Chi trả lúc', children: detail.paidAt ? formatDateTime(detail.paidAt) : 'Chưa chi trả' },
        ]} />
        <Table
          rowKey="orderId"
          size="small"
          pagination={false}
          dataSource={detail.items || []}
          columns={[
            { title: 'Đơn hàng', dataIndex: 'orderId', render: (id) => `#${id}` },
            { title: 'Doanh thu', dataIndex: 'grossAmount', render: money },
            { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
            { title: 'Thực nhận', dataIndex: 'netAmount', render: money },
            {
              title: 'Hiệu lực',
              dataIndex: 'active',
              render: (active) => <Tag color={active ? 'green' : 'default'}>{active ? 'Đang gắn kỳ' : 'Đã giải phóng'}</Tag>,
            },
          ]}
        />
      </>}
    </Modal>

    <Modal
      title="Tạo kỳ chi trả cho cửa hàng"
      open={createOpen}
      onOk={() => createForm.submit()}
      okText="Tạo kỳ chi trả"
      cancelText="Đóng"
      confirmLoading={creating}
      onCancel={() => {
        if (!creating) {
          setCreateOpen(false);
          setCreateError('');
        }
      }}
    >
      <Alert
        type="info"
        showIcon
        style={{ marginBottom: 16 }}
        message="Gom đơn hàng đủ điều kiện chưa chi trả"
        description="Hệ thống chỉ gom các đơn COMPLETED/NO_SHOW đã thanh toán thành công và chưa thuộc kỳ chi trả nào trong khoảng ngày đã chọn."
      />
      {createError && <Alert type="error" showIcon message={createError} style={{ marginBottom: 16 }} />}
      <Form form={createForm} layout="vertical" onFinish={submitCreate}>
        <Form.Item
          name="storeId"
          label="Cửa hàng"
          rules={[{ required: true, message: 'Vui lòng chọn cửa hàng' }]}
        >
          <Select
            showSearch
            optionFilterProp="label"
            placeholder="Chọn cửa hàng"
            options={storeOptions}
            onChange={() => setCreateError('')}
          />
        </Form.Item>
        <Form.Item
          name="range"
          label="Khoảng ngày đối soát"
          rules={[{ required: true, message: 'Vui lòng chọn khoảng ngày' }]}
        >
          <RangePicker
            allowClear={false}
            format="DD/MM/YYYY"
            style={{ width: '100%' }}
            onChange={() => setCreateError('')}
          />
        </Form.Item>
      </Form>
    </Modal>

    <Modal
      title={paidTarget ? `Xác nhận chi trả ${paidTarget.payoutCode || `#${paidTarget.id}`}` : 'Xác nhận đã chi trả'}
      open={Boolean(paidTarget)}
      onOk={() => paidForm.submit()}
      okText="Xác nhận đã chuyển khoản"
      cancelText="Quay lại"
      confirmLoading={paying}
      onCancel={() => {
        if (!paying) {
          setPaidTarget(null);
          paidForm.resetFields();
        }
      }}
    >
      {paidTarget && <Alert
        type="info"
        showIcon
        style={{ marginBottom: 16 }}
        message={`${storeLabel(paidTarget.storeId)} · Thực nhận: ${money(paidTarget.netAmount)}`}
        description={`Tài khoản: ${paidTarget.bankName || ''} ${paidTarget.bankAccountNo || ''} (${paidTarget.bankAccountName || ''})`}
      />}
      <Form form={paidForm} layout="vertical" onFinish={submitPaid}>
        <Form.Item
          name="transferRef"
          label="Mã giao dịch / chứng từ chuyển khoản"
          rules={[
            { required: true, whitespace: true, message: 'Vui lòng nhập mã giao dịch chuyển khoản' },
            { max: 100, message: 'Tối đa 100 ký tự' },
          ]}
        >
          <Input maxLength={100} placeholder="VD: FT26335123456789" />
        </Form.Item>
      </Form>
    </Modal>
  </main>;
}
