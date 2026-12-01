import { useCallback, useState } from 'react';
import {
  Alert, Button, Descriptions, Form, Input, Modal, Select, Space, Spin, Table, Typography,
} from 'antd';
import { EyeOutlined, ReloadOutlined } from '@ant-design/icons';
import { useApiResource } from '../../hooks/useApiResource';
import { orderApi } from '../../services/orderApi';
import { storeApi } from '../../services/storeApi';
import { toast } from '../../components/feedback';
import { formatDateTime, formatVnd as money } from '../../utils/format';
import { orderPaymentStatusMeta, orderStatusMeta } from '../../utils/financeMeta';
import { StatusTag } from './adminShared';
import '../store/storePages.css';

function canAdminCancel(order) {
  return Boolean(order && ['PENDING_PAYMENT', 'CONFIRMED'].includes(order.status));
}

export default function AdminOrdersPage() {
  const [draftCode, setDraftCode] = useState('');
  const [code, setCode] = useState('');
  const [status, setStatus] = useState();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [detail, setDetail] = useState(null);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelling, setCancelling] = useState(false);
  const [cancelForm] = Form.useForm();

  const loadOrders = useCallback(() => orderApi.adminOrders({
    ...(code ? { code } : {}),
    ...(status ? { status } : {}),
    page,
    size,
  }), [code, status, page, size]);

  const loadStores = useCallback(
    () => storeApi.adminAllStores().catch(() => ({ list: [], byId: {} })),
    [],
  );

  const orders = useApiResource(loadOrders);
  const stores = useApiResource(loadStores);
  const storeById = stores.data?.byId || {};

  function storeLabel(storeId) {
    const found = storeById[storeId];
    return found ? `${found.name} (#${storeId})` : `Cửa hàng #${storeId}`;
  }

  async function openDetail(id) {
    setLoadingDetail(true);
    try {
      setDetail(await orderApi.adminOrder(id));
    } catch (failure) {
      toast.error(failure.message || 'Không tải được chi tiết đơn hàng');
    } finally {
      setLoadingDetail(false);
    }
  }

  function openCancel(order) {
    setCancelTarget(order);
    cancelForm.setFieldsValue({ reason: '' });
  }

  async function submitCancel(values) {
    if (!cancelTarget || cancelling) return;
    setCancelling(true);
    try {
      const updated = await orderApi.cancelAdminOrder(cancelTarget.id, values.reason.trim());
      setCancelTarget(null);
      cancelForm.resetFields();
      if (detail?.id === updated.id) setDetail(updated);
      orders.reload();
      toast.success(`Đã hủy đơn ${updated.orderCode || `#${updated.id}`}`);
    } catch (failure) {
      toast.error(failure.message || 'Không thể hủy đơn hàng');
    } finally {
      setCancelling(false);
    }
  }

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>QUẢN TRỊ ĐƠN HÀNG</span>
        <h1>Đơn hàng toàn hệ thống</h1>
        <p>Tra cứu mã đơn, theo dõi thanh toán, khung giờ nhận túi và xử lý hủy đơn cấp quản trị.</p>
      </div>
      <Button icon={<ReloadOutlined />} onClick={orders.reload}>Làm mới</Button>
    </div>

    <div className="store-filters">
      <Input.Search
        allowClear
        placeholder="Tìm theo mã đơn (VD: FR-...)"
        style={{ width: 260 }}
        value={draftCode}
        onChange={(event) => {
          const next = event.target.value;
          setDraftCode(next);
          if (!next) {
            setCode('');
            setPage(0);
          }
        }}
        onSearch={(value) => {
          setCode(value.trim());
          setPage(0);
        }}
      />
      <Select
        allowClear
        placeholder="Trạng thái đơn"
        style={{ minWidth: 190 }}
        value={status}
        onChange={(value) => { setStatus(value); setPage(0); }}
        options={Object.entries(orderStatusMeta).map(([value, meta]) => ({ value, label: meta.label }))}
      />
      <Button onClick={() => { setDraftCode(''); setCode(''); setStatus(undefined); setPage(0); }}>
        Xóa lọc
      </Button>
    </div>

    {orders.error && <Alert type="error" showIcon message={orders.error} style={{ marginBottom: 16 }} />}

    <Table
      rowKey="id"
      loading={orders.loading}
      dataSource={orders.data?.content || []}
      scroll={{ x: 1080 }}
      pagination={{
        current: page + 1,
        pageSize: size,
        total: orders.data?.totalElements || 0,
        showSizeChanger: true,
        pageSizeOptions: [10, 20, 50],
        onChange: (nextPage, nextSize) => {
          setPage(nextSize === size ? nextPage - 1 : 0);
          setSize(nextSize);
        },
      }}
      columns={[
        {
          title: 'Mã đơn',
          dataIndex: 'orderCode',
          render: (orderCode, record) => <Typography.Text strong>{orderCode || `#${record.id}`}</Typography.Text>,
        },
        { title: 'Cửa hàng', dataIndex: 'storeId', render: storeLabel },
        { title: 'Khách hàng', dataIndex: 'customerId', render: (id) => `Khách #${id}` },
        { title: 'Số túi', dataIndex: 'itemCount', width: 80 },
        { title: 'Tổng tiền', dataIndex: 'totalAmount', render: money },
        { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
        {
          title: 'Trạng thái',
          dataIndex: 'status',
          render: (value) => <StatusTag meta={orderStatusMeta} value={value} />,
        },
        {
          title: 'Thanh toán',
          dataIndex: 'paymentStatus',
          render: (value) => <StatusTag meta={orderPaymentStatusMeta} value={value} />,
        },
        { title: 'Ngày tạo', dataIndex: 'createdAt', render: formatDateTime },
        {
          title: 'Thao tác',
          render: (_, record) => <Space>
            <Button size="small" icon={<EyeOutlined />} loading={loadingDetail} onClick={() => openDetail(record.id)}>
              Chi tiết
            </Button>
            <Button size="small" danger disabled={!canAdminCancel(record)} onClick={() => openCancel(record)}>
              Hủy đơn
            </Button>
          </Space>,
        },
      ]}
    />

    <Modal
      title={detail ? `Chi tiết đơn ${detail.orderCode || `#${detail.id}`}` : 'Chi tiết đơn hàng'}
      open={Boolean(detail)}
      width={820}
      onCancel={() => setDetail(null)}
      footer={<Space>
        <Button onClick={() => setDetail(null)}>Đóng</Button>
        {canAdminCancel(detail) && (
          <Button danger onClick={() => openCancel(detail)}>Hủy đơn hàng</Button>
        )}
      </Space>}
    >
      {loadingDetail && <Spin />}
      {detail && <>
        <Descriptions bordered size="small" column={{ xs: 1, sm: 2 }} style={{ marginBottom: 16 }} items={[
          { key: 'code', label: 'Mã đơn', children: detail.orderCode || `#${detail.id}` },
          { key: 'store', label: 'Cửa hàng', children: storeLabel(detail.storeId) },
          { key: 'customer', label: 'Khách hàng', children: `Khách #${detail.customerId}` },
          { key: 'pickupCode', label: 'Mã nhận hàng', children: detail.pickupCode || 'Chưa cấp' },
          { key: 'status', label: 'Trạng thái đơn', children: <StatusTag meta={orderStatusMeta} value={detail.status} /> },
          { key: 'paymentStatus', label: 'Thanh toán', children: <StatusTag meta={orderPaymentStatusMeta} value={detail.paymentStatus} /> },
          { key: 'total', label: 'Tổng tiền', children: money(detail.totalAmount) },
          { key: 'commission', label: `Hoa hồng (${detail.commissionRate ?? 0}%)`, children: money(detail.commissionAmount) },
          { key: 'earning', label: 'Thực nhận cửa hàng', children: money(detail.storeEarning) },
          { key: 'pickupWindow', label: 'Khung giờ nhận', children: `${formatDateTime(detail.pickupStart)} → ${formatDateTime(detail.pickupEnd)}` },
          { key: 'createdAt', label: 'Tạo lúc', children: formatDateTime(detail.createdAt) },
          { key: 'completedAt', label: 'Hoàn tất lúc', children: detail.completedAt ? formatDateTime(detail.completedAt) : 'Chưa hoàn tất' },
          ...(detail.cancelReason ? [{ key: 'cancelReason', label: 'Lý do hủy', span: 2, children: detail.cancelReason }] : []),
        ]} />
        <Table
          rowKey={(item) => item.id || item.batchId}
          size="small"
          pagination={false}
          dataSource={detail.items || []}
          columns={[
            { title: 'Mã túi (Batch)', dataIndex: 'batchId', render: (id) => `#${id}` },
            { title: 'Số lượng', dataIndex: 'quantity' },
            { title: 'Đơn giá', dataIndex: 'unitPrice', render: money },
            { title: 'Thành tiền', dataIndex: 'subtotal', render: money },
          ]}
        />
      </>}
    </Modal>

    <Modal
      title={cancelTarget ? `Hủy đơn ${cancelTarget.orderCode || `#${cancelTarget.id}`}?` : 'Hủy đơn hàng'}
      open={Boolean(cancelTarget)}
      onOk={() => cancelForm.submit()}
      okText="Xác nhận hủy đơn"
      okButtonProps={{ danger: true, loading: cancelling }}
      cancelText="Quay lại"
      onCancel={() => {
        if (!cancelling) {
          setCancelTarget(null);
          cancelForm.resetFields();
        }
      }}
    >
      {cancelTarget && <Alert
        type="warning"
        showIcon
        style={{ marginBottom: 16 }}
        message={cancelTarget.paymentStatus === 'PAID'
          ? 'Đơn đã thanh toán: hệ thống sẽ trả túi về kho và tự động sinh yêu cầu hoàn tiền cho khách.'
          : 'Đơn chưa thanh toán: hệ thống sẽ giải phóng số lượng túi giữ chỗ về kho.'}
      />}
      <Form form={cancelForm} layout="vertical" onFinish={submitCancel}>
        <Form.Item
          name="reason"
          label="Lý do hủy đơn"
          rules={[
            { required: true, whitespace: true, message: 'Vui lòng nhập lý do hủy đơn' },
            { max: 255, message: 'Tối đa 255 ký tự' },
          ]}
        >
          <Input.TextArea rows={3} maxLength={255} showCount placeholder="VD: Quản trị viên hủy theo yêu cầu hỗ trợ" />
        </Form.Item>
      </Form>
    </Modal>
  </main>;
}
