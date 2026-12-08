import { useCallback, useEffect, useState } from 'react';
import {
  Alert, Button, Card, DatePicker, Descriptions, Form, Input, Modal, Select, Space, Spin, Table, Tag,
} from 'antd';
import { ArrowLeftOutlined, ShopOutlined } from '@ant-design/icons';
import { Link, useParams } from 'react-router-dom';
import { useAuth } from '../../auth/AuthProvider';
import { useApiResource } from '../../hooks/useApiResource';
import { orderApi } from '../../services/orderApi';
import { resolveImageUrl } from '../../utils/imageUrl';
import { toast } from '../../components/feedback';
import { formatDateTime, formatVnd as money } from '../../utils/format';
import './storePages.css';

const orderStatusMeta = {
  PENDING_PAYMENT: { label: 'Chờ thanh toán', color: 'gold' },
  CONFIRMED: { label: 'Chờ nhận', color: 'green' },
  COMPLETED: { label: 'Đã hoàn thành', color: 'blue' },
  CANCELLED: { label: 'Đã hủy', color: 'red' },
  EXPIRED: { label: 'Hết hạn', color: 'default' },
  NO_SHOW: { label: 'Không đến nhận', color: 'volcano' },
};

const paymentStatusMeta = {
  UNPAID: { label: 'Chưa thanh toán', color: 'default' },
  PAID: { label: 'Đã thanh toán', color: 'green' },
  REFUND_PENDING: { label: 'Chờ hoàn tiền', color: 'orange' },
  REFUNDED: { label: 'Đã hoàn tiền', color: 'purple' },
};

const paymentMethodNames = {
  VNPAY: 'VNPay',
  MOMO: 'Ví MoMo',
  ZALOPAY: 'ZaloPay',
  VIETQR: 'VietQR',
};

function OrderStatusTag({ value }) {
  const meta = orderStatusMeta[value];
  return <Tag className={value === 'CONFIRMED' ? 'store-order-tag-pickup' : 'store-order-tag-muted'}>{meta?.label || value || 'Không rõ'}</Tag>;
}

function PaymentStatusTag({ value }) {
  const meta = paymentStatusMeta[value];
  return <Tag className="store-order-tag-muted">{meta?.label || value || 'Không rõ'}</Tag>;
}

export default function StoreOrdersPage() {
  const [status, setStatus] = useState();
  const [date, setDate] = useState(null);
  const [keyword, setKeyword] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [searchRows, setSearchRows] = useState(null);
  const [searchLoading, setSearchLoading] = useState(false);

  const load = useCallback(() => orderApi.storeOrders({
    ...(status ? { status } : {}),
    ...(date ? { date: date.format('YYYY-MM-DD') } : {}),
    page,
    size,
  }), [status, date, page, size]);

  const resource = useApiResource(load);
  const rows = resource.data?.content || [];
  const normalizedKeyword = keyword.trim().toLocaleLowerCase('vi');
  useEffect(() => {
    if (!normalizedKeyword) {
      setSearchRows(null);
      setSearchLoading(false);
      return undefined;
    }
    let active = true;
    setSearchRows([]);
    setSearchLoading(true);
    const timeout = setTimeout(async () => {
      try {
        const params = { page: 0, size: 100, ...(status ? { status } : {}), ...(date ? { date: date.format('YYYY-MM-DD') } : {}) };
        const first = await orderApi.storeOrders(params);
        const allRows = [...(first.content || [])];
        for (let start = 1; active && start < (first.totalPages || 1); start += 5) {
          const pages = await Promise.all(Array.from({ length: Math.min(5, first.totalPages - start) }, (_, index) =>
            orderApi.storeOrders({ ...params, page: start + index })));
          allRows.push(...pages.flatMap((pageResult) => pageResult.content || []));
        }
        if (active) setSearchRows(allRows);
      } catch (failure) {
        if (active) {
          setSearchRows([]);
          toast.error(failure.message || 'Không tìm được đơn hàng');
        }
      } finally {
        if (active) setSearchLoading(false);
      }
    }, 250);
    return () => { active = false; clearTimeout(timeout); };
  }, [normalizedKeyword, status, date]);
  const searchSource = searchRows ?? rows;
  const visibleRows = normalizedKeyword ? searchSource.filter((order) => [
    order.orderCode, order.customerName, order.customerPhone, order.customerId,
    ...(order.items || []).flatMap((item) => [item.batchTitle, item.batchId]),
  ].some((value) => String(value ?? '').toLocaleLowerCase('vi').includes(normalizedKeyword))) : rows;

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>QUẢN LÝ CỬA HÀNG</span>
        <h1>Đơn cửa hàng</h1>
        <p>Theo dõi đơn đặt túi giải cứu, trạng thái thanh toán và lịch nhận hàng tại cửa hàng.</p>
      </div>
    </div>

    <div className="store-filters">
      <Input.Search allowClear placeholder="Tìm mã đơn, khách hàng hoặc túi"
        value={keyword} onChange={(event) => { setKeyword(event.target.value); setPage(0); }} style={{ flex: '1 1 300px', maxWidth: 420 }} />
      <Select
        allowClear
        placeholder="Trạng thái đơn"
        style={{ minWidth: 190 }}
        value={status}
        onChange={(value) => { setStatus(value); setPage(0); }}
        options={Object.entries(orderStatusMeta).map(([value, meta]) => ({ value, label: meta.label }))}
      />
      <DatePicker
        allowClear
        placeholder="Ngày tạo đơn"
        format="DD/MM/YYYY"
        value={date}
        onChange={(value) => { setDate(value); setPage(0); }}
      />
      <Button onClick={() => { setStatus(undefined); setDate(null); setPage(0); }}>Xóa lọc</Button>
    </div>

    {resource.error && <Alert type="error" showIcon message={resource.error} style={{ marginBottom: 16 }} />}

    <Table
      rowKey="id"
      loading={normalizedKeyword ? searchLoading : resource.loading}
      dataSource={visibleRows}
      scroll={{ x: 960 }}
      pagination={normalizedKeyword ? { pageSize: 20, showSizeChanger: true, pageSizeOptions: [10, 20, 50] } : {
        current: page + 1,
        pageSize: size,
        total: resource.data?.totalElements || 0,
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
          dataIndex: 'id',
          render: (_, record) => <Link to={`/store/orders/${record.id}`}>{record.orderCode || `#${record.id}`}</Link>,
        },
        { title: 'Khách hàng', render: (_, record) => record.customerName || `Khách #${record.customerId}` },
        { title: 'Số túi', dataIndex: 'itemCount', width: 90 },
        {
          title: 'Khung giờ nhận',
          render: (_, record) => `${formatDateTime(record.pickupStart)} → ${formatDateTime(record.pickupEnd)}`,
        },
        { title: 'Tổng tiền', dataIndex: 'totalAmount', render: money },
        { title: 'Thực nhận', dataIndex: 'storeEarning', render: money },
        { title: 'Trạng thái', dataIndex: 'status', render: (value) => <OrderStatusTag value={value} /> },
        { title: 'Thanh toán', dataIndex: 'paymentStatus', render: (value) => <PaymentStatusTag value={value} /> },
        { title: 'Ngày tạo', dataIndex: 'createdAt', render: formatDateTime },
        {
          title: 'Thao tác',
          render: (_, record) => <Link to={`/store/orders/${record.id}`}><Button size="small">Chi tiết</Button></Link>,
        },
      ]}
    />
  </main>;
}

export function StoreOrderDetailPage() {
  const { orderId } = useParams();
  const { user } = useAuth();
  const [cancelOpen, setCancelOpen] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [form] = Form.useForm();

  const load = useCallback(() => orderApi.storeOrder(orderId), [orderId]);
  const resource = useApiResource(load);
  const order = resource.data;
  const canOwnerCancel = user?.role === 'STORE_OWNER' && ['PENDING_PAYMENT', 'CONFIRMED'].includes(order?.status);

  async function submitCancel(values) {
    setCancelling(true);
    try {
      await orderApi.cancelStoreOrder(orderId, values.reason?.trim() || undefined);
      setCancelOpen(false);
      form.resetFields();
      toast.success('Đã hủy đơn hàng');
      resource.reload();
    } catch (failure) {
      toast.error(failure.message || 'Không thể hủy đơn hàng');
    } finally {
      setCancelling(false);
    }
  }

  return <main className="store-page">
    <Link className="store-back-link" to="/store/orders"><ArrowLeftOutlined /> Danh sách đơn cửa hàng</Link>
    {resource.loading && <div className="store-center"><Spin size="large" /></div>}
    {resource.error && <Alert type="error" showIcon message={resource.error} action={<Button onClick={resource.reload}>Thử lại</Button>} />}
    {order && <>
      <div className="store-page-title">
        <div>
          <h1>{order.orderCode || `Đơn #${order.id}`}</h1>
        </div>
        <div className="store-order-detail-status">
          <span>Trạng thái đơn</span>
          <OrderStatusTag value={order.status} />
          <PaymentStatusTag value={order.paymentStatus} />
        </div>
      </div>

      <Card className="store-card" title="Thông tin đơn hàng">
        <Descriptions bordered column={{ xs: 1, sm: 2 }} items={[
          { key: 'customerId', label: 'Mã khách hàng', children: order.customerId ? `#${order.customerId}` : 'Không có dữ liệu' },
          { key: 'customer', label: 'Tên khách hàng', children: order.customerName || 'Không có dữ liệu' },
          { key: 'customerPhone', label: 'Số điện thoại', children: order.customerPhone || 'Chưa cập nhật' },
          { key: 'paymentMethod', label: 'Phương thức thanh toán', children: paymentMethodNames[order.paymentMethod] || order.paymentMethod || 'Không có dữ liệu' },
          { key: 'created', label: 'Ngày tạo', children: formatDateTime(order.createdAt) },
          { key: 'pickupWindow', label: 'Khung giờ nhận', children: `${formatDateTime(order.pickupStart)} → ${formatDateTime(order.pickupEnd)}` },
          { key: 'pickupCode', label: 'Mã nhận hàng', children: order.pickupCode || 'Chỉ cấp sau khi thanh toán' },
          { key: 'total', label: 'Tổng tiền', children: money(order.totalAmount) },
          { key: 'commission', label: `Hoa hồng (${order.commissionRate ?? 0}%)`, children: money(order.commissionAmount) },
          { key: 'earning', label: 'Thực nhận cửa hàng', children: <strong>{money(order.storeEarning)}</strong> },
          { key: 'completedAt', label: 'Hoàn tất lúc', children: order.completedAt ? formatDateTime(order.completedAt) : 'Chưa hoàn tất' },
          ...(order.cancelReason ? [{ key: 'cancelReason', label: 'Lý do hủy', span: 2, children: order.cancelReason }] : []),
        ]} />
      </Card>

      <Card className="store-card" title="Danh sách túi giải cứu">
        <Table
          rowKey={(item) => item.id || item.batchId}
          pagination={false}
          dataSource={order.items || []}
          columns={[
            { title: 'Sản phẩm', render: (_, item) => <div className="store-order-product">
              <img src={resolveImageUrl(item.imageUrl) || '/category-meal.svg'} alt={item.batchTitle || `Túi #${item.batchId}`} />
              <div><strong>{item.batchTitle || 'Túi giải cứu'}</strong><span>ID túi: #{item.batchId}</span></div>
            </div> },
            { title: 'Số lượng', dataIndex: 'quantity' },
            { title: 'Đơn giá', dataIndex: 'unitPrice', render: money },
            { title: 'Thành tiền', dataIndex: 'subtotal', render: money },
          ]}
        />
        <Space className="store-order-detail-actions" wrap>
          {canOwnerCancel && <Button danger onClick={() => setCancelOpen(true)}>Hủy đơn hàng</Button>}
          {order.status === 'CONFIRMED' && order.pickupCode && <Link to={`/store/pickup?code=${encodeURIComponent(order.pickupCode)}`}>
            <Button type="primary" icon={<ShopOutlined />}>Giao hàng tại quầy</Button>
          </Link>}
        </Space>
      </Card>

      <Modal
        title={`Hủy đơn ${order.orderCode || `#${order.id}`}?`}
        open={cancelOpen}
        onOk={() => form.submit()}
        okText="Xác nhận hủy"
        okButtonProps={{ danger: true, loading: cancelling }}
        cancelText="Giữ đơn"
        onCancel={() => { setCancelOpen(false); form.resetFields(); }}
        destroyOnClose
      >
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
          message={order.paymentStatus === 'PAID'
            ? 'Đơn đã thanh toán sẽ được trả kho và tạo yêu cầu hoàn tiền cho khách.'
            : 'Số lượng túi giữ chỗ của đơn sẽ được trả lại kho.'}
        />
        <Form form={form} layout="vertical" onFinish={submitCancel}>
          <Form.Item name="reason" label="Lý do hủy đơn" rules={[{ required: true, whitespace: true, message: 'Nhập lý do hủy đơn' }, { max: 255 }]}>
            <Input.TextArea rows={3} maxLength={255} placeholder="VD: Cửa hàng hết nguyên liệu / đóng cửa sớm" />
          </Form.Item>
        </Form>
      </Modal>
    </>}
  </main>;
}
