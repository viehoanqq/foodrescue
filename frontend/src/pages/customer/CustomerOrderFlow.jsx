import { useCallback, useEffect, useRef, useState } from 'react';
import { Alert, Button, Card, Empty, InputNumber, Pagination, Radio, Select, Space, Spin, Steps, Tag } from 'antd';
import { ArrowLeftOutlined, CheckCircleOutlined, DeleteOutlined } from '@ant-design/icons';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../../auth/AuthProvider';
import { money } from '../../demo/data';
import { confirmDialog, toast } from '../../components/feedback';
import { orderApi, notifyCartChanged } from '../../services/orderApi';
import { catalogApi } from '../../services/catalogApi';
import { clearRequestKey, financeApi, hasRequestKey, requestKey } from '../../services/financeApi';
import { useApiResource } from '../../hooks/useApiResource';
import { resolveImageUrl } from '../../utils/imageUrl';
import './customerOrderFlow.css';

const statusLabels = {
  PENDING_PAYMENT: 'Chờ thanh toán', CONFIRMED: 'Chờ nhận', COMPLETED: 'Đã hoàn thành',
  CANCELLED: 'Đã hủy', EXPIRED: 'Hết hạn', NO_SHOW: 'Không đến nhận', CREATING: 'Đang tạo',
};
const paymentLabels = {
  UNPAID: 'Chưa thanh toán', PAID: 'Đã thanh toán', REFUND_PENDING: 'Chờ hoàn tiền', REFUNDED: 'Đã hoàn tiền',
};
const formatDate = value => value ? value.replace('T', ' ').slice(0, 19) : 'Chưa có';
const checkoutScope = user => `checkout:${user.id}`;

function FlowHeader({ current }) {
  return <Steps className="checkout-steps" size="small" current={current} items={[
    { title: 'Giỏ hàng' }, { title: 'Thông tin nhận' }, { title: 'Thanh toán' }, { title: 'Hoàn tất' },
  ]} />;
}

function OrderStatus({ order }) {
  return <Tag color={['COMPLETED', 'CONFIRMED'].includes(order.status) ? 'green' : 'orange'}>
    {statusLabels[order.status] || order.status}
  </Tag>;
}

function ResourceState({ resource }) {
  if (resource.loading) return <div className="checkout-loading"><Spin size="large" /></div>;
  if (resource.error) return <Alert type="error" showIcon message={resource.error}
    action={<Button onClick={resource.reload}>Thử lại</Button>} />;
  return null;
}

function useCart() {
  const { user } = useAuth();
  const load = useCallback(async () => {
    if (!user?.id) throw new Error('Vui lòng đăng nhập');
    const cart = await orderApi.cart();
    const rows = await Promise.all(cart.items.map(async item => {
      try {
        return { ...item, batch: await catalogApi.publicBatch(item.batchId) };
      } catch (error) {
        return { ...item, batch: null, error: error.message };
      }
    }));
    return { ...cart, rows };
  }, [user?.id]);
  return useApiResource(load);
}

function useOrder(orderId) {
  const { user } = useAuth();
  const load = useCallback(() => {
    if (!user?.id) return Promise.reject(new Error('Vui lòng đăng nhập'));
    return orderApi.detail(orderId);
  }, [orderId, user?.id]);
  return useApiResource(load);
}

function CartSummary({ rows }) {
  const totalCount = rows.reduce((sum, row) => sum + row.quantity, 0);
  const total = rows.reduce((sum, row) => sum + (row.batch?.rescuePrice || 0) * row.quantity, 0);
  const storeName = rows[0]?.batch?.store?.name;
  return <>
    <p className="checkout-summary-count">
      {totalCount} túi{storeName ? ` · ${storeName}` : ''}
    </p>
    {rows.length > 0 && <div className="checkout-summary-items">
      {rows.map((row) => (
        <div className="checkout-summary-item" key={row.batchId}>
          <img
            src={resolveImageUrl(row.batch?.imageUrl || row.batch?.category?.imageUrl || '/category-meal.svg')}
            alt={row.batch?.title || `Túi #${row.batchId}`}
          />
          <div className="checkout-summary-meta">
            <strong className="checkout-summary-title">{row.batch?.title || `Túi #${row.batchId}`}</strong>
            <span>
              SL: {row.quantity} × {row.batch ? money(row.batch.rescuePrice) : '—'}
            </span>
          </div>
          <b className="checkout-summary-line-total">
            {row.batch ? money(row.batch.rescuePrice * row.quantity) : '—'}
          </b>
        </div>
      ))}
    </div>}
    <div className="checkout-total"><span>Tạm tính</span><strong>{money(total)}</strong></div>
    <p className="checkout-help">Giá và số lượng được xác nhận khi tạo đơn. Mỗi đơn nhận tại một cửa hàng.</p>
  </>;
}

function validCart(rows) {
  return rows.length > 0 && rows.every(row => row.batch && row.batch.status === 'AVAILABLE'
    && row.quantity <= row.batch.remainingQuantity)
    && new Set(rows.map(row => row.batch.storeId)).size === 1;
}

export function CustomerCartPage() {
  const cart = useCart();
  const { user } = useAuth();
  const [busy, setBusy] = useState(false);
  async function change(batchId, quantity) {
    if (busy) return;
    setBusy(true);
    try {
      if (quantity === null) await orderApi.removeItem(batchId);
      else await orderApi.updateItem(batchId, quantity);
      notifyCartChanged();
      cart.reload();
    } catch (error) { toast.error(error.message); }
    finally { setBusy(false); }
  }
  const rows = cart.data?.rows || [];
  return <main className="checkout-page"><h1>Giỏ hàng</h1><FlowHeader current={0} />
    <ResourceState resource={cart} />
    {cart.data && <div className="checkout-layout checkout-cart-layout">
      <aside className="checkout-side-card"><h2>Thông tin đơn hàng</h2><CartSummary rows={rows} />
        <div className="checkout-side-actions">
          <Link to="/customer/checkout"><Button type="primary" block disabled={busy || !validCart(rows)}>Tiếp tục đặt đơn</Button></Link>
          {hasRequestKey(checkoutScope(user)) && <Link to="/customer/checkout/payment"><Button block>Kiểm tra yêu cầu đặt đơn trước</Button></Link>}
          <Link className="checkout-continue" to="/batches">Tiếp tục chọn túi</Link>
        </div>
      </aside><section className="checkout-main-card"><h2>Sản phẩm trong giỏ</h2>
        {rows.length === 0 && <Empty description="Giỏ hàng đang trống" />}
        {rows.map(row => <article className="checkout-product" key={row.batchId}>
          <img src={resolveImageUrl(row.batch?.imageUrl || row.batch?.category?.imageUrl || '/category-meal.svg')} alt={row.batch?.title || 'Túi thực phẩm'} />
          <div className="checkout-product-body"><Link to={`/batches/${row.batchId}`}><strong>{row.batch?.title || `Túi #${row.batchId}`}</strong></Link>
            <span>{row.batch?.store?.name}</span>
            {row.batch ? <><span>Nhận {formatDate(row.batch.pickupStart)} – {formatDate(row.batch.pickupEnd)}</span>
              <b>{money(row.batch.rescuePrice)}</b></> : <Alert type="warning" message={row.error || 'Túi không còn bán'} />}
            <div className="checkout-product-bottom"><InputNumber aria-label={`Số lượng túi ${row.batchId}`} min={1} max={5}
              value={row.quantity} disabled={busy} onChange={value => { if (value) change(row.batchId, value); }} />
              <Button danger disabled={busy} icon={<DeleteOutlined />} aria-label={`Xóa túi ${row.batchId}`}
                onClick={() => change(row.batchId, null)} /></div>
            {row.batch && (row.batch.status !== 'AVAILABLE' || row.quantity > row.batch.remainingQuantity)
              && <Alert type="warning" message="Túi đã ngừng bán hoặc không còn đủ số lượng" />}
          </div></article>)}
      </section></div>}
  </main>;
}

export function CheckoutInfoPage() {
  const { user } = useAuth();
  const cart = useCart();
  const rows = cart.data?.rows || [];
  const firstBatch = rows[0]?.batch;
  return <main className="checkout-page"><h1>Thông tin nhận hàng</h1><FlowHeader current={1} />
    <ResourceState resource={cart} />
    {cart.data && <div className="checkout-layout">
      <section className="checkout-main-card">
        <h2>Nhận tại cửa hàng</h2>
        <p><strong>{firstBatch?.store?.name || 'Cửa hàng của túi đã chọn'}</strong></p>
        {firstBatch?.store?.address && <p>Địa chỉ: {firstBatch.store.address}</p>}
        {firstBatch && <p>Khung giờ nhận: {formatDate(firstBatch.pickupStart)} – {formatDate(firstBatch.pickupEnd)}</p>}
        <p>Tài khoản đặt đơn: {user.fullName}</p>
        <p>Bạn đến cửa hàng trong khung giờ nhận và cung cấp mã nhận hàng sau khi thanh toán thành công.</p>
        {!validCart(rows) && <Alert type="warning" message="Vui lòng kiểm tra lại sản phẩm trong giỏ" />}
      </section>
      <aside className="checkout-side-card">
        <h2>Thông tin đơn hàng</h2>
        <CartSummary rows={rows} />
        <div className="checkout-side-actions">
          <Link to="/customer/checkout/payment"><Button type="primary" block disabled={!validCart(rows)}>Tiếp tục thanh toán</Button></Link>
          <Link to="/customer/cart"><Button block>Quay lại giỏ</Button></Link>
        </div>
      </aside>
    </div>}
  </main>;
}

export function CheckoutPaymentPage() {
  const { user } = useAuth();
  const cart = useCart();
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);
  const [paymentMethod, setPaymentMethod] = useState('VNPAY');
  const submitting = useRef(false);
  const scope = checkoutScope(user);
  const rows = cart.data?.rows || [];
  const pending = hasRequestKey(scope);
  const firstBatch = rows[0]?.batch;
  async function createOrder() {
    if (submitting.current) return;
    submitting.current = true;
    setBusy(true);
    try {
      const order = await orderApi.create(requestKey(scope));
      clearRequestKey(scope);
      notifyCartChanged();
      navigate(`/customer/payment/${order.id}`, { replace: true });
    } catch (error) {
      // Keep the key on timeout/5xx: Order may already have committed the request.
      if (error.status >= 400 && error.status < 500) clearRequestKey(scope);
      toast.error(error.message);
    } finally { submitting.current = false; setBusy(false); }
  }
  return <main className="checkout-page"><h1>Xác nhận đặt đơn</h1><FlowHeader current={2} />
    <ResourceState resource={cart} />
    {cart.data && <div className="checkout-layout">
      <section className="checkout-main-card">
        <h2>Chọn hình thức thanh toán trước</h2>
        {firstBatch?.store?.name && <p><strong>{firstBatch.store.name}</strong>{firstBatch.store.address ? ` · ${firstBatch.store.address}` : ''}</p>}
        {firstBatch && <p>Khung giờ nhận: {formatDate(firstBatch.pickupStart)} – {formatDate(firstBatch.pickupEnd)}</p>}
        <p>Tài khoản đặt đơn: {user.fullName}</p>
        <Radio.Group value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value)} style={{ width: '100%', margin: '12px 0' }}>
          <Space direction="vertical" style={{ width: '100%' }}>
            <Radio value="VNPAY">
              <strong>VNPay (VNPAY-QR / Thẻ ATM nội địa / Thẻ quốc tế)</strong>{' '}
              <Tag color="green">Đang hoạt động</Tag>
            </Radio>
            <Radio value="MOMO">
              <strong>Ví điện tử MoMo</strong>{' '}
              <Tag color="green">Đang hoạt động</Tag>
            </Radio>
            <Radio value="ZALOPAY">
              <strong>Ví điện tử ZaloPay</strong>{' '}
              <Tag color="green">Đang hoạt động</Tag>
            </Radio>
            <Radio value="VIETQR">
              <strong>Chuyển khoản nhanh VietQR</strong>{' '}
              <Tag color="green">Đang hoạt động</Tag>
            </Radio>
          </Space>
        </Radio.Group>
        <Alert
          showIcon
          type="info"
          style={{ marginBottom: 12 }}
          message="Không hỗ trợ thanh toán tiền mặt khi nhận hàng (COD)"
          description={
            paymentMethod === 'VNPAY'
              ? 'Túi giải cứu số lượng có hạn nên cần thanh toán trước để giữ chỗ. Sau khi tạo đơn, bạn sẽ chuyển sang cổng VNPay Sandbox.'
              : 'Túi giải cứu cần thanh toán trước để giữ chỗ. Hình thức này đang ở chế độ mô phỏng và sẽ chuyển tiếp qua cổng thanh toán chung của hệ thống.'
          }
        />
        {pending && <Alert showIcon type="info" message="Có yêu cầu đặt đơn chưa nhận được kết quả"
          description="Bấm kiểm tra lại để lấy đơn đã tạo hoặc tiếp tục cùng yêu cầu, tránh tạo trùng." />}
        {!pending && !validCart(rows) && <Alert type="warning" message="Vui lòng kiểm tra lại sản phẩm trong giỏ" />}
      </section>
      <aside className="checkout-side-card">
        <h2>Thông tin đơn hàng</h2>
        <CartSummary rows={rows} />
        <div className="checkout-side-actions">
          <Button type="primary" block loading={busy} disabled={!pending && !validCart(rows)} onClick={createOrder}>
            {pending ? 'Kiểm tra lại yêu cầu đặt đơn' : 'Tạo đơn và tiếp tục'}
          </Button>
          <Link to="/customer/checkout"><Button block disabled={busy}>Quay lại thông tin nhận</Button></Link>
          <Link to="/customer/cart"><Button block disabled={busy}>Quay lại giỏ</Button></Link>
        </div>
      </aside>
    </div>}
  </main>;
}

export function CustomerPaymentPage() {
  const { orderId } = useParams();
  const { user } = useAuth();
  const resource = useOrder(orderId);
  const order = resource.data;
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [recordedOrder, setRecordedOrder] = useState(null);
  const recorded = recordedOrder === orderId;
  const submitting = useRef(false);
  const scope = `payment:${user.id}:${orderId}`;
  async function pay() {
    if (submitting.current) return;
    submitting.current = true;
    setBusy(true);
    setError('');
    try {
      const link = await financeApi.paymentLink(Number(orderId), requestKey(scope));
      if (link.status === 'SUCCESS') { setRecordedOrder(orderId); resource.reload(); return; }
      if (link.status === 'FAILED') {
        clearRequestKey(scope);
        setError('Lần thanh toán trước đã thất bại. Bấm thanh toán để tạo lần mới.');
        return;
      }
      const target = new URL(link.paymentUrl);
      if (!['https:', 'http:'].includes(target.protocol)) throw new Error('Link thanh toán không hợp lệ');
      window.location.assign(target.href);
    } catch (failure) { setError(failure.message); }
    finally { submitting.current = false; setBusy(false); }
  }
  return <main className="checkout-page checkout-payment-page"><h1>Thanh toán VNPay</h1><FlowHeader current={2} />
    <ResourceState resource={resource} />
    {order && <div className="checkout-layout">
      <section className="checkout-main-card">
        <h2>Đơn {order.orderCode || `#${order.id}`}</h2>
        <p>Hạn thanh toán đơn: {formatDate(order.paymentExpiresAt)}</p>
        <p>Khung giờ nhận: {formatDate(order.pickupStart)} – {formatDate(order.pickupEnd)}</p>
        <p>Bạn sẽ được chuyển đến trang VNPay. Không chia sẻ thông tin ngân hàng với người khác.</p>
        {error && <Alert type="error" showIcon message={error} />}
        {recorded && <Alert type="success" showIcon message="Giao dịch đã thanh toán thành công"
          description="Đơn hàng đang được cập nhật. Xem trạng thái đơn để lấy mã nhận hàng hoặc thông tin hoàn tiền." />}
        {!(order.status === 'PENDING_PAYMENT' && order.paymentStatus === 'UNPAID' && !recorded) && !recorded && (
          <Alert type="info" showIcon message={paymentLabels[order.paymentStatus] || statusLabels[order.status]}
            description={`Trạng thái đơn: ${statusLabels[order.status] || order.status}`} />
        )}
      </section>
      <aside className="checkout-side-card">
        <h2>Thông tin đơn hàng</h2>
        <p className="checkout-summary-count">{order.itemCount || 0} túi · Cửa hàng #{order.storeId}</p>
        {(order.items || []).length > 0 && <div className="checkout-summary-items">
          {order.items.map((item) => (
            <div className="checkout-summary-item" key={item.id || item.batchId}>
              <img src="/category-meal.svg" alt={`Túi #${item.batchId}`} />
              <div className="checkout-summary-meta">
                <strong className="checkout-summary-title">Túi #{item.batchId}</strong>
                <span>SL: {item.quantity} × {money(item.unitPrice)}</span>
              </div>
              <b className="checkout-summary-line-total">{money(item.subtotal)}</b>
            </div>
          ))}
        </div>}
        <div className="checkout-total"><span>Tổng thanh toán</span><strong>{money(order.totalAmount)}</strong></div>
        <div className="checkout-side-actions">
          {order.status === 'PENDING_PAYMENT' && order.paymentStatus === 'UNPAID' && !recorded && (
            <Button type="primary" block size="large" loading={busy} onClick={pay}>Thanh toán qua VNPay</Button>
          )}
          <Link to={`/me/orders/${order.id}`}><Button block>Xem trạng thái đơn hàng</Button></Link>
        </div>
      </aside>
    </div>}
  </main>;
}

export function PaymentResultPage() {
  const { search } = useLocation();
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState({ search: null, data: null, error: '', checking: true });
  useEffect(() => {
    let active = true;
    let timer;
    const params = Object.fromEntries(new URLSearchParams(search));
    async function check(attempt = 0) {
      if (!params.vnp_TxnRef || !params.vnp_SecureHash) {
        setState({ search, data: null, error: 'Đường dẫn kết quả thanh toán thiếu thông tin xác minh.', checking: false });
        return;
      }
      try {
        const result = await financeApi.result(params);
        if (!active) return;
        const checking = result.status === 'PENDING' && attempt < 9;
        setState({ search, data: result, error: '', checking });
        if (checking) timer = window.setTimeout(() => check(attempt + 1), 3000);
      } catch (error) {
        if (active) setState({ search, data: null, error: error.message, checking: false });
      }
    }
    check();
    return () => { active = false; window.clearTimeout(timer); };
  }, [search, revision]);
  const result = state.search === search ? state.data : null;
  const success = result?.status === 'SUCCESS';
  return <main className="checkout-page checkout-finish-page"><Card>
    {success && <CheckCircleOutlined className="checkout-success-icon" />}
    <h1>{success ? 'Thanh toán thành công' : result?.status === 'FAILED' ? 'Thanh toán chưa thành công' : 'Kết quả thanh toán'}</h1>
    {state.error && <Alert type="error" showIcon message={state.error} />}
    {!state.error && !result && <Spin />}
    {result && <><p>Đơn #{result.orderId} · {money(result.amount)}</p>
      {success ? <p>Hệ thống đã ghi nhận giao dịch. Xem đơn để kiểm tra trạng thái và mã nhận hàng; đơn đã hủy hoặc hết hạn sẽ được xử lý hoàn tiền.</p>
        : result.status === 'PENDING' ? <Alert type="info" showIcon message={result.reconciliationState === 'MANUAL_REVIEW' ? 'Giao dịch đang chờ kiểm tra' : 'Đang chờ xác nhận từ VNPay'}
          description="Nếu đã bị trừ tiền, hãy chờ cập nhật kết quả trước khi thanh toán lại." />
          : <Alert type="warning" showIcon message="Giao dịch chưa thành công. Bạn có thể xem đơn để thử lại nếu còn hạn." />}</>}
    <div className="checkout-finish-actions">
      {result && <Link to={`/me/orders/${result.orderId}`}><Button type="primary">Xem đơn hàng</Button></Link>}
      {!success && <Button loading={state.checking && !state.error} onClick={() => setRevision(value => value + 1)}>Kiểm tra lại</Button>}
      <Link to="/me/orders"><Button>Đơn của tôi</Button></Link>
    </div>
  </Card></main>;
}

export function CustomerPaymentCompletePage() {
  const { orderId } = useParams();
  const resource = useOrder(orderId);
  const order = resource.data;
  return <main className="checkout-page checkout-finish-page"><ResourceState resource={resource} />
    {order && <Card><h1>{order.paymentStatus === 'PAID' ? 'Đơn đã thanh toán' : 'Trạng thái đơn hàng'}</h1>
      <OrderStatus order={order} /><p>{paymentLabels[order.paymentStatus]}</p>
      {order.status === 'CONFIRMED' && order.paymentStatus === 'PAID' && order.pickupCode
        && <div className="checkout-pickup-code">{order.pickupCode}</div>}
      <Link to={`/me/orders/${order.id}`}><Button type="primary">Xem chi tiết đơn</Button></Link>
    </Card>}
  </main>;
}

export function CustomerOrdersPage() {
  const { user } = useAuth();
  const [status, setStatus] = useState('ALL');
  const [page, setPage] = useState(0);
  const load = useCallback(() => {
    if (!user?.id) return Promise.reject(new Error('Vui lòng đăng nhập'));
    return orderApi.list({ page, size: 10, ...(status !== 'ALL' ? { status } : {}) });
  }, [page, status, user?.id]);
  const resource = useApiResource(load);
  return <div className="customer-orders-page"><div className="customer-orders-heading"><h1>Đơn của tôi</h1>
    <Button onClick={resource.reload}>Cập nhật</Button></div>
    <Select aria-label="Lọc trạng thái đơn" value={status} style={{ minWidth: 180, marginBottom: 20 }}
      onChange={value => { setStatus(value); setPage(0); }} options={[
        { value: 'ALL', label: 'Tất cả' }, ...Object.entries(statusLabels).filter(([value]) => value !== 'CREATING')
          .map(([value, label]) => ({ value, label })),
      ]} />
    <ResourceState resource={resource} />
    {resource.data && <>{resource.data.content.length === 0 && <Empty description="Chưa có đơn ở trạng thái này" />}
      {resource.data.content.map(order => <Link className="customer-order-card" to={`/me/orders/${order.id}`} key={order.id}>
        <div><strong>{order.orderCode || `Đơn #${order.id}`}</strong><span>{formatDate(order.createdAt)}</span></div>
        <p>Cửa hàng #{order.storeId}</p><div><OrderStatus order={order} /><span>{paymentLabels[order.paymentStatus]}</span>
          <b>{money(order.totalAmount)}</b></div></Link>)}
      <Pagination current={page + 1} total={resource.data.totalElements} pageSize={10} showSizeChanger={false}
        onChange={value => setPage(value - 1)} />
    </>}
  </div>;
}

export function CustomerOrderDetailPage() {
  const { orderId } = useParams();
  const resource = useOrder(orderId);
  const order = resource.data;
  const [busy, setBusy] = useState(false);
  async function cancel() {
    setBusy(true);
    try { await orderApi.cancel(orderId); resource.reload(); }
    catch (error) { toast.error(error.message); }
    finally { setBusy(false); }
  }
  return <div className="customer-orders-page"><Link to="/me/orders"><ArrowLeftOutlined /> Tất cả đơn</Link>
    <ResourceState resource={resource} />
    {order && <><div className="customer-orders-heading"><h1>Đơn {order.orderCode || `#${order.id}`}</h1><OrderStatus order={order} /></div>
      <Card className="customer-order-detail-card"><h2>Cửa hàng #{order.storeId}</h2>
        <p>Ngày tạo: {formatDate(order.createdAt)}</p><p>Thanh toán: {paymentLabels[order.paymentStatus]}</p>
        <p>Nhận từ {formatDate(order.pickupStart)} đến {formatDate(order.pickupEnd)}</p>
        {order.items.map(item => <p className="customer-order-item" key={item.id || item.batchId}>
          <Link to={`/batches/${item.batchId}`}>Túi #{item.batchId} × {item.quantity}</Link><b>{money(item.subtotal)}</b></p>)}
        <div className="checkout-total"><span>Tổng tiền</span><strong>{money(order.totalAmount)}</strong></div>
        {order.status === 'CONFIRMED' && order.paymentStatus === 'PAID' && order.pickupCode
          && <div className="checkout-pickup-code">Mã nhận hàng: {order.pickupCode}</div>}
        {order.paymentStatus === 'REFUND_PENDING' && <Alert type="info" message="Đơn đang chờ hoàn tiền" />}
        <Space wrap><Button onClick={resource.reload}>Cập nhật trạng thái</Button>
          {order.status === 'COMPLETED' && order.paymentStatus === 'PAID'
            && <Link to={`/stores/${order.storeId}?reviewOrderId=${order.id}`}>
              <Button type="primary">Đánh giá cửa hàng</Button>
            </Link>}
          {order.status === 'PENDING_PAYMENT' && order.paymentStatus === 'UNPAID'
            && <Link to={`/customer/payment/${order.id}`}><Button type="primary">Tiếp tục thanh toán</Button></Link>}
          {['PENDING_PAYMENT', 'CONFIRMED'].includes(order.status) && <Button danger loading={busy} onClick={() => confirmDialog({
            title: 'Xác nhận hoàn tiền?', content: 'Đơn đã thanh toán sẽ được xử lý hoàn tiền. Bạn cần chờ chủ cửa hàng xác nhận và hệ thống xử lý hoàn tiền. Bạn có chắc muốn hủy đơn này?',
            okText: 'Xác nhận', cancelText: 'Giữ đơn', danger: true, onOk: cancel,
          })}>Hủy đơn</Button>}
        </Space>
      </Card></>}
  </div>;
}
