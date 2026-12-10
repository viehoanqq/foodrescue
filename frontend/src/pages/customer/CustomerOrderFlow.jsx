import { useCallback, useEffect, useRef, useState } from 'react';
import { Alert, Button, Card, Empty, Form, Input, InputNumber, Pagination, Radio, Select, Space, Spin, Steps, Tag } from 'antd';
import { ArrowLeftOutlined, CheckCircleOutlined, ClockCircleOutlined, CreditCardOutlined, DeleteOutlined, EditOutlined, MinusOutlined, PlusOutlined, QrcodeOutlined, WalletOutlined } from '@ant-design/icons';
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { QRCodeSVG } from 'qrcode.react';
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
const formatPickupDate = value => {
  if (!value) return 'Chưa có';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? formatDate(value) : new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false,
  }).format(date);
};
const checkoutScope = user => `checkout:${user.id}`;

function FlowHeader({ current }) {
  return <Steps className="checkout-steps" size="small" current={current} items={[
    { title: 'Giỏ hàng' }, { title: 'Thông tin nhận' }, { title: 'Thanh toán' },
    { title: 'Chuyển khoản' }, { title: 'Hoàn tất' },
  ]} />;
}

function OrderStatus({ order }) {
  return <Tag className={`order-status-tag order-status-${String(order.status || '').toLowerCase()}`}>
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
  const load = useCallback(async () => {
    if (!user?.id) return Promise.reject(new Error('Vui lòng đăng nhập'));
    const order = await orderApi.detail(orderId);
    const items = await Promise.all((order.items || []).map(async item => {
      try { return { ...item, batch: await catalogApi.publicBatch(item.batchId) }; }
      catch { return { ...item, batch: null }; }
    }));
    return { ...order, items };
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
  const [cartRows, setCartRows] = useState([]);
  useEffect(() => { if (cart.data) setCartRows(cart.data.rows || []); }, [cart.data]);
  async function change(batchId, quantity) {
    if (busy) return;
    setBusy(true);
    try {
      if (quantity === null) await orderApi.removeItem(batchId);
      else await orderApi.updateItem(batchId, quantity);
      setCartRows(current => quantity === null
        ? current.filter(row => row.batchId !== batchId)
        : current.map(row => row.batchId === batchId ? { ...row, quantity } : row));
      notifyCartChanged();
    } catch (error) { toast.error(error.message); }
    finally { setBusy(false); }
  }
  function confirmRemove(batchId) {
    confirmDialog({
      title: 'Xóa túi khỏi giỏ hàng?',
      content: 'Sản phẩm này sẽ bị xóa khỏi giỏ hàng của bạn.',
      okText: 'Xóa sản phẩm', cancelText: 'Giữ lại', danger: true,
      onOk: () => change(batchId, null),
    });
  }
  const rows = cart.data ? cartRows : [];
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
          <div className="checkout-product-body"><div className="checkout-product-heading"><Link to={`/batches/${row.batchId}`}><strong>{row.batch?.title || `Túi #${row.batchId}`}</strong></Link>
              <div className="checkout-product-actions">
              <div className="checkout-quantity-control" aria-label={`Số lượng túi ${row.batchId}`}>
                <Button aria-label="Giảm số lượng" icon={<MinusOutlined />} disabled={busy || row.quantity <= 1}
                  onClick={() => change(row.batchId, row.quantity - 1)} />
                <InputNumber aria-label={`Số lượng túi ${row.batchId}`} min={1} max={5} controls={false}
                  value={row.quantity} disabled={busy} onChange={value => { if (value) change(row.batchId, value); }} />
                <Button aria-label="Tăng số lượng" icon={<PlusOutlined />} disabled={busy || row.quantity >= 5}
                  onClick={() => change(row.batchId, row.quantity + 1)} />
              </div>
              <Button danger disabled={busy} icon={<DeleteOutlined />} aria-label={`Xóa túi ${row.batchId}`}
                onClick={() => confirmRemove(row.batchId)} />
              </div>
            </div>
            <span>{row.batch?.store?.name}</span>
            {row.batch ? <span>Nhận {formatDate(row.batch.pickupStart)} – {formatDate(row.batch.pickupEnd)}</span>
              : <Alert type="warning" message={row.error || 'Túi không còn bán'} />}
            <div className="checkout-product-bottom">{row.batch && <b>{money(row.batch.rescuePrice)}</b>}</div>
            {row.batch && (row.batch.status !== 'AVAILABLE' || row.quantity > row.batch.remainingQuantity)
              && <Alert type="warning" message="Túi đã ngừng bán hoặc không còn đủ số lượng" />}
          </div></article>)}
      </section></div>}
  </main>;
}

export function CheckoutInfoPage() {
  const { user, updateProfile } = useAuth();
  const cart = useCart();
  const [editingRecipient, setEditingRecipient] = useState(false);
  const [savingRecipient, setSavingRecipient] = useState(false);
  const [recipientForm] = Form.useForm();
  const rows = cart.data?.rows || [];
  const firstBatch = rows[0]?.batch;
  useEffect(() => {
    recipientForm.setFieldsValue({ fullName: user?.fullName || '', phone: user?.phone || '' });
  }, [recipientForm, user?.fullName, user?.phone]);

  async function saveRecipient(values) {
    setSavingRecipient(true);
    try {
      await updateProfile({
        fullName: values.fullName.trim(), phone: values.phone.trim(),
        address: user.address ?? null, latitude: user.latitude ?? null, longitude: user.longitude ?? null,
      });
      setEditingRecipient(false);
      toast.success('Đã cập nhật thông tin người nhận');
    } catch (error) {
      toast.error(error.message || 'Không cập nhật được thông tin người nhận');
    } finally { setSavingRecipient(false); }
  }
  return <main className="checkout-page"><h1>Thông tin nhận hàng</h1><FlowHeader current={1} />
    <ResourceState resource={cart} />
    {cart.data && <div className="checkout-layout">
      <section className="checkout-main-card">
        <h2>Nhận tại cửa hàng</h2>
        <p><strong>{firstBatch?.store?.name || 'Cửa hàng của túi đã chọn'}</strong></p>
        {firstBatch?.store?.address && <p>Địa chỉ: {firstBatch.store.address}</p>}
        {firstBatch && <p>Khung giờ nhận: {formatDate(firstBatch.pickupStart)} – {formatDate(firstBatch.pickupEnd)}</p>}
        <div className="checkout-recipient-heading"><h3>Thông tin người nhận</h3>
          {!editingRecipient && <Button type="text" aria-label="Sửa thông tin người nhận" icon={<EditOutlined />}
            onClick={() => setEditingRecipient(true)} />}
        </div>
        <Form form={recipientForm} layout="vertical" onFinish={saveRecipient}
          className={`checkout-recipient-form${editingRecipient ? ' is-editing' : ' is-readonly'}`}>
          <Form.Item name="fullName" label="Họ và tên" rules={[{ required: true, whitespace: true, message: 'Nhập họ và tên' }, { max: 100 }]}>
            <Input maxLength={100} readOnly={!editingRecipient} placeholder="Họ và tên người nhận" />
          </Form.Item>
          <Form.Item name="phone" label="Số điện thoại" rules={[{ required: true, whitespace: true, message: 'Nhập số điện thoại' }, { max: 20 }]}>
            <Input maxLength={20} readOnly={!editingRecipient} placeholder="Số điện thoại liên hệ" />
          </Form.Item>
          {editingRecipient && <Space><Button type="primary" htmlType="submit" loading={savingRecipient}>Lưu thông tin</Button>
            <Button onClick={() => { recipientForm.setFieldsValue({ fullName: user.fullName, phone: user.phone }); setEditingRecipient(false); }}>Hủy</Button></Space>}
        </Form>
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
  async function createOrder() {
    if (submitting.current) return;
    submitting.current = true;
    setBusy(true);
    try {
      const order = await orderApi.create(requestKey(scope));
      clearRequestKey(scope);
      notifyCartChanged();
      navigate(`/customer/payment/${order.id}?method=${paymentMethod}`, { replace: true });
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
        <Alert
          showIcon
          type="warning"
          className="checkout-payment-note"
          message="Không hỗ trợ thanh toán tiền mặt khi nhận hàng (COD)"
          description="Túi giải cứu cần được thanh toán trước để giữ chỗ."
        />
        <Radio.Group className="checkout-payment-options" value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value)}>
          <Radio className="checkout-payment-option" value="VNPAY">
            <span className="checkout-payment-icon"><CreditCardOutlined /></span>
            <span className="checkout-payment-option-copy"><strong>VNPay</strong><small>QR, thẻ ATM nội địa, thẻ quốc tế</small></span>
          </Radio>
          <Radio className="checkout-payment-option" value="MOMO">
            <span className="checkout-payment-icon"><WalletOutlined /></span>
            <span className="checkout-payment-option-copy"><strong>Ví MoMo</strong><small>Thanh toán bằng ví điện tử</small></span>
          </Radio>
          <Radio className="checkout-payment-option" value="ZALOPAY">
            <span className="checkout-payment-icon"><WalletOutlined /></span>
            <span className="checkout-payment-option-copy"><strong>ZaloPay</strong><small>Thanh toán bằng ví điện tử</small></span>
          </Radio>
          <Radio className="checkout-payment-option" value="VIETQR">
            <span className="checkout-payment-icon"><QrcodeOutlined /></span>
            <span className="checkout-payment-option-copy"><strong>VietQR</strong><small>Quét mã QR chuyển khoản</small></span>
          </Radio>
        </Radio.Group>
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
        </div>
      </aside>
    </div>}
  </main>;
}

export function CustomerPaymentPage() {
  const { orderId } = useParams();
  const [searchParams] = useSearchParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const resource = useOrder(orderId);
  const order = resource.data;
  const [busy, setBusy] = useState(false);
  const [selectedMethod, setSelectedMethod] = useState('VNPAY');
  const [error, setError] = useState('');
  const [recordedOrder, setRecordedOrder] = useState(null);
  const [transferSuccess, setTransferSuccess] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const recorded = recordedOrder === orderId;
  const submitting = useRef(false);
  const scope = `payment:${user.id}:${orderId}`;
  const hasMethod = searchParams.has('method');
  const method = searchParams.get('method') || '';
  const qrMethod = ['MOMO', 'ZALOPAY', 'VIETQR'].includes(method);
  const methodName = { MOMO: 'MoMo', ZALOPAY: 'ZaloPay', VIETQR: 'VietQR' }[method] || 'VNPay';
  useEffect(() => {
    if (!order?.paymentExpiresAt) return undefined;
    const expiration = new Date(order.paymentExpiresAt).getTime();
    const tick = () => setSecondsLeft(Math.max(0, Math.ceil((expiration - Date.now()) / 1000)));
    tick();
    const timer = window.setInterval(tick, 1000);
    return () => window.clearInterval(timer);
  }, [order?.paymentExpiresAt]);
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
  async function confirmTransfer() {
    if (submitting.current || secondsLeft <= 0) return;
    submitting.current = true;
    setBusy(true);
    setError('');
    try {
      const result = await financeApi.simulatePayment(Number(orderId), method, requestKey(scope));
      if (result.status !== 'SUCCESS') throw new Error('Chưa ghi nhận được thanh toán');
      clearRequestKey(scope);
      setTransferSuccess(true);
      resource.reload();
    } catch (failure) { setError(failure.message || 'Không xác nhận được thanh toán'); }
    finally { submitting.current = false; setBusy(false); }
  }
  const countdown = `${String(Math.floor(secondsLeft / 60)).padStart(2, '0')}:${String(secondsLeft % 60).padStart(2, '0')}`;
  const paidSuccess = transferSuccess || order?.paymentStatus === 'PAID';
  const orderStore = order?.items?.find(item => item.batch)?.batch?.store;
  const flowStep = paidSuccess ? 4 : hasMethod ? 3 : 2;
  return <main className="checkout-page checkout-payment-page"><h1>{paidSuccess ? 'Thanh toán thành công' : hasMethod ? `Thanh toán ${methodName}` : 'Chọn phương thức thanh toán'}</h1><FlowHeader current={flowStep} />
    <ResourceState resource={resource} />
    {order && <div className="checkout-layout">
      <section className="checkout-main-card">
        {paidSuccess ? <>
          <h2>Thông tin đơn hàng</h2>
          <div className="checkout-payment-success-inline"><CheckCircleOutlined /><span>Thanh toán thành công</span></div>
          <dl className="checkout-paid-order-details">
            <div><dt>Mã đơn hàng</dt><dd>{order.orderCode || `#${order.id}`}</dd></div>
            <div><dt>Trạng thái thanh toán</dt><dd>Đã thanh toán</dd></div>
            <div><dt>Cửa hàng</dt><dd>{orderStore?.name || `Cửa hàng #${order.storeId}`}</dd></div>
            {orderStore?.address && <div><dt>Địa chỉ nhận</dt><dd>{orderStore.address}</dd></div>}
            <div><dt>Khung giờ nhận</dt><dd>{formatDate(order.pickupStart)} – {formatDate(order.pickupEnd)}</dd></div>
            <div><dt>Người nhận</dt><dd>{user?.fullName || '—'}</dd></div>
            {user?.phone && <div><dt>Số điện thoại</dt><dd>{user.phone}</dd></div>}
            {order.pickupCode && <div><dt>Mã nhận hàng</dt><dd>{order.pickupCode}</dd></div>}
            <div><dt>Tổng thanh toán</dt><dd>{money(order.totalAmount)}</dd></div>
          </dl>
        </> : !hasMethod ? <>
          <h2>Chọn hình thức thanh toán</h2>
          <Radio.Group className="checkout-payment-options" value={selectedMethod}
            onChange={event => setSelectedMethod(event.target.value)}>
            <Radio className="checkout-payment-option" value="VNPAY">
              <span className="checkout-payment-icon"><CreditCardOutlined /></span>
              <span className="checkout-payment-option-copy"><strong>VNPay</strong><small>QR, thẻ ATM nội địa, thẻ quốc tế</small></span>
            </Radio>
            <Radio className="checkout-payment-option" value="MOMO">
              <span className="checkout-payment-icon"><WalletOutlined /></span>
              <span className="checkout-payment-option-copy"><strong>Ví MoMo</strong><small>Thanh toán bằng ví điện tử</small></span>
            </Radio>
            <Radio className="checkout-payment-option" value="ZALOPAY">
              <span className="checkout-payment-icon"><WalletOutlined /></span>
              <span className="checkout-payment-option-copy"><strong>ZaloPay</strong><small>Thanh toán bằng ví điện tử</small></span>
            </Radio>
            <Radio className="checkout-payment-option" value="VIETQR">
              <span className="checkout-payment-icon"><QrcodeOutlined /></span>
              <span className="checkout-payment-option-copy"><strong>VietQR</strong><small>Quét mã QR chuyển khoản</small></span>
            </Radio>
          </Radio.Group>
          {!(order.status === 'PENDING_PAYMENT' && order.paymentStatus === 'UNPAID')
            && <Alert showIcon type="info" message={paymentLabels[order.paymentStatus] || statusLabels[order.status]} />}
        </> : qrMethod ? <>
          <h2>Quét mã QR bằng {methodName}</h2>
          <p>Đơn {order.orderCode || `#${order.id}`} · {money(order.totalAmount)}</p>
          <div className="checkout-payment-countdown">Thời gian giữ đơn còn <strong>{countdown}</strong></div>
          <div className="checkout-qr-code">
            <QRCodeSVG value={`FOODRESCUE|${method}|${order.orderCode || order.id}|${order.totalAmount}`} size={220} level="M" />
            <Tag>QR {methodName}</Tag>
            <p>Quét mã bằng ứng dụng {methodName} hoặc ngân hàng.</p>
          </div>
          <div className="checkout-transfer-details">
            <strong>Thông tin người nhận</strong>
            <div><span>Đơn vị nhận</span><b>FoodRescue</b></div>
            <div><span>Phương thức</span><b>{methodName}</b></div>
            <div><span>Ngân hàng nhận</span><b>Vietcombank</b></div>
            <div><span>Số tài khoản</span><b>0123456789</b></div>
            <div><span>Chủ tài khoản</span><b>FOODRESCUE</b></div>
            <div><span>Số tiền</span><b>{money(order.totalAmount)}</b></div>
            <div><span>Nội dung chuyển khoản</span><b>{order.orderCode || `FR-${order.id}`}</b></div>
          </div>
          {secondsLeft <= 0
            ? <Alert showIcon type="error" message="Đã hết thời gian giữ đơn" description="Vui lòng quay lại túi và đặt đơn mới nếu sản phẩm còn hàng." />
            : <p>Quét mã QR, sau đó nhấn “Đã chuyển khoản” để hoàn tất đơn.</p>}
        </> : <>
          <h2>Đơn {order.orderCode || `#${order.id}`}</h2>
          <p>Hạn thanh toán đơn: {formatDate(order.paymentExpiresAt)}</p>
          <p>Khung giờ nhận: {formatDate(order.pickupStart)} – {formatDate(order.pickupEnd)}</p>
          <p>Bạn sẽ được chuyển đến trang VNPay. Không chia sẻ thông tin ngân hàng với người khác.</p>
        </>}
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
        <p className="checkout-summary-count">{order.itemCount || 0} túi · {order.items?.find(item => item.batch)?.batch?.store?.name || `Cửa hàng #${order.storeId}`}</p>
        {(order.items || []).length > 0 && <div className="checkout-summary-items">
          {order.items.map((item) => (
            <div className="checkout-summary-item" key={item.id || item.batchId}>
              <img src={resolveImageUrl(item.batch?.imageUrl || item.imageUrl || item.batch?.category?.imageUrl || '/category-meal.svg')} alt={item.batch?.title || item.batchTitle || `Túi #${item.batchId}`} />
              <div className="checkout-summary-meta">
                <strong className="checkout-summary-title">{item.batch?.title || item.batchTitle || `Túi #${item.batchId}`}</strong>
                <span>SL: {item.quantity} × {money(item.unitPrice)}</span>
              </div>
              <b className="checkout-summary-line-total">{money(item.subtotal)}</b>
            </div>
          ))}
        </div>}
        <div className="checkout-total"><span>Tổng thanh toán</span><strong>{money(order.totalAmount)}</strong></div>
        <div className="checkout-side-actions">
          {paidSuccess ? <>
            <Link to={`/me/orders/${order.id}`}><Button type="primary" block size="large">Xem đơn hàng</Button></Link>
            <Link to="/batches"><Button block size="large">Mua sắm</Button></Link>
          </> : <>
          {!hasMethod && <Button type="primary" block size="large" disabled={order.status !== 'PENDING_PAYMENT' || order.paymentStatus !== 'UNPAID'}
            onClick={() => navigate(`/customer/payment/${order.id}?method=${selectedMethod}`, { replace: true })}>Tiếp tục thanh toán</Button>}
          {qrMethod && order.status === 'PENDING_PAYMENT' && order.paymentStatus === 'UNPAID' && secondsLeft > 0 && (
            <Button type="primary" block size="large" loading={busy} onClick={confirmTransfer}>Đã chuyển khoản</Button>
          )}
          {!qrMethod && order.status === 'PENDING_PAYMENT' && order.paymentStatus === 'UNPAID' && !recorded && (
            <Button type="primary" block size="large" loading={busy} onClick={pay}>Thanh toán qua VNPay</Button>
          )}
          <Link to={`/me/orders/${order.id}`}><Button block>Xem trạng thái đơn hàng</Button></Link>
          </>}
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
  return <main className="checkout-page checkout-finish-page"><FlowHeader current={success ? 4 : 3} /><Card>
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
  return <main className="checkout-page checkout-finish-page"><FlowHeader current={4} /><ResourceState resource={resource} />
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
  const visibleOrders = resource.data?.content || [];
  const statusOptions = [
    { value: 'ALL', label: 'Tất cả' }, ...Object.entries(statusLabels).filter(([value]) => value !== 'CREATING')
      .map(([value, label]) => ({ value, label })),
  ];
  return <div className="customer-orders-page"><div className="customer-orders-heading"><h1>Đơn của tôi</h1>
    </div>
    <div className="customer-order-filters" role="group" aria-label="Lọc trạng thái đơn hàng">
      {statusOptions.map(option => <button key={option.value} type="button"
        className={`customer-order-filter${status === option.value ? ' is-active' : ''}`}
        aria-pressed={status === option.value}
        onClick={() => { setStatus(option.value); setPage(0); }}>{option.label}</button>)}
    </div>
    <Select className="customer-order-status-mobile" aria-label="Lọc trạng thái đơn hàng" value={status}
      options={statusOptions} onChange={value => { setStatus(value); setPage(0); }} />
    <ResourceState resource={resource} />
    {resource.data && <>{visibleOrders.length === 0 && <Empty description="Chưa có đơn ở trạng thái này" />}
      {visibleOrders.map(order => <Link className="customer-order-card" to={`/me/orders/${order.id}`} key={order.id}>
        <div className="customer-order-card-heading"><div className="customer-order-title-status">
          <strong>{order.orderCode || `Đơn #${order.id}`}</strong><OrderStatus order={order} />
        </div><time>{formatDate(order.createdAt)}</time></div>
        <p>Cửa hàng #{order.storeId}</p><div className="customer-order-card-footer"><span>{paymentLabels[order.paymentStatus]}</span>
          <b>{money(order.totalAmount)}</b></div></Link>)}
      {resource.data.totalElements > 10 && <Pagination current={page + 1}
        total={resource.data.totalElements} pageSize={10} showSizeChanger={false}
        onChange={value => setPage(value - 1)} />
      }
    </>}
  </div>;
}

export function CustomerOrderDetailPage() {
  const { orderId } = useParams();
  const resource = useOrder(orderId);
  const order = resource.data;
  const firstBatch = order?.items?.find(item => item.batch)?.batch;
  const store = firstBatch?.store;
  const [busy, setBusy] = useState(false);
  async function cancel() {
    setBusy(true);
    try { await orderApi.cancel(orderId); resource.reload(); }
    catch (error) { toast.error(error.message); }
    finally { setBusy(false); }
  }
  return <div className="customer-orders-page"><Link to="/me/orders"><ArrowLeftOutlined /> Tất cả đơn</Link>
    <ResourceState resource={resource} />
    {order && <Card className="customer-order-detail-card">
        <div className="customer-order-detail-heading"><h1>Đơn {order.orderCode || `#${order.id}`}</h1><OrderStatus order={order} /></div>
        <section className="customer-order-store-info">
          <h2>{store?.name || 'Cửa hàng'}</h2>
          {store?.address && <p>{store.address}</p>}
          {store?.phone && <p>Điện thoại: {store.phone}</p>}
        </section>
        <div className="customer-order-meta">
          <div><span>Ngày đặt</span><strong>{formatDate(order.createdAt)}</strong></div>
          <div><span>Thanh toán</span><strong>{paymentLabels[order.paymentStatus]}</strong></div>
        </div>
        <div className="customer-order-pickup"><span>Thời gian nhận</span>
          <Tag><ClockCircleOutlined />{formatPickupDate(order.pickupStart)} – {formatPickupDate(order.pickupEnd)}</Tag>
        </div>
        <div className="customer-order-items-list">{order.items.map(item => {
          const contents = <>
            <img src={resolveImageUrl(item.batch?.imageUrl || item.imageUrl || item.batch?.category?.imageUrl || '/category-meal.svg')}
              alt={item.batch?.title || item.batchTitle || 'Túi thực phẩm'} />
            <div className="customer-order-item-info"><strong>{item.batch?.title || item.batchTitle || 'Túi thực phẩm'}</strong>
              <span>SL: {item.quantity} × {money(item.unitPrice)}</span></div>
            <b>{money(item.subtotal)}</b>
          </>;
          return item.batch
            ? <Link className="customer-order-item" to={`/batches/${item.batchId}`} key={item.id || item.batchId}>{contents}</Link>
            : <div className="customer-order-item" key={item.id || item.batchId}>{contents}</div>;
        })}</div>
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
      </Card>}
  </div>;
}
