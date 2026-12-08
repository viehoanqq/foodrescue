import { useCallback, useEffect, useState } from 'react';
import { Alert, Button, Card, Descriptions, Input, Space, Table } from 'antd';
import { CheckCircleOutlined, SearchOutlined } from '@ant-design/icons';
import { Link, useSearchParams } from 'react-router-dom';
import { orderApi } from '../../services/orderApi';
import { confirmDialog, toast } from '../../components/feedback';
import { formatDateTime, formatVnd as money } from '../../utils/format';
import './storePages.css';

export default function StorePickupPage() {
  const [searchParams] = useSearchParams();
  const initialCode = searchParams.get('code')?.trim().toUpperCase() || '';
  const [code, setCode] = useState(initialCode);
  const [lookup, setLookup] = useState(null);
  const [completed, setCompleted] = useState(null);
  const [loading, setLoading] = useState(Boolean(initialCode));
  const [handingOver, setHandingOver] = useState(false);
  const [error, setError] = useState('');

  const runLookup = useCallback(async (rawCode) => {
    const clean = String(rawCode || '').trim().toUpperCase();
    if (!clean) {
      setError('Nhập mã nhận hàng khách cung cấp.');
      setLookup(null);
      return;
    }
    setLoading(true);
    setError('');
    setCompleted(null);
    try {
      const result = await orderApi.pickupLookup(clean);
      setCode(result.pickupCode || clean);
      setLookup(result);
    } catch (failure) {
      setLookup(null);
      setError(failure.message || 'Không tìm thấy đơn phù hợp với mã nhận hàng');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!initialCode) return undefined;
    let active = true;
    orderApi.pickupLookup(initialCode)
      .then((result) => {
        if (!active) return;
        setCode(result.pickupCode || initialCode);
        setLookup(result);
        setError('');
      })
      .catch((failure) => {
        if (!active) return;
        setLookup(null);
        setError(failure.message || 'Không tìm thấy đơn phù hợp với mã nhận hàng');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, [initialCode]);

  async function confirmHandover() {
    if (!lookup?.pickupCode) return;
    setHandingOver(true);
    try {
      const order = await orderApi.pickupHandover(lookup.pickupCode);
      setCompleted(order);
      setLookup(null);
      toast.success(`Đã giao đơn ${order.orderCode || `#${order.id}`}`);
    } catch (failure) {
      toast.error(failure.message || 'Không thể xác nhận giao hàng');
      throw failure;
    } finally {
      setHandingOver(false);
    }
  }

  return <main className="store-page">
    <div className="store-page-heading">
      <span>NHẬN HÀNG TẠI QUẦY</span>
      <h1>Giao hàng theo mã nhận</h1>
      <p>Tra cứu mã 6 ký tự từ khách hàng để đối chiếu túi giải cứu và xác nhận bàn giao.</p>
    </div>

    <Card className="store-card">
      <Space wrap style={{ width: '100%' }}>
        <Input.Search
          placeholder="Nhập mã nhận hàng (VD: FR1234)"
          value={code}
          maxLength={20}
          onChange={(event) => setCode(event.target.value.toUpperCase())}
          onSearch={runLookup}
          loading={loading}
          enterButton={<><SearchOutlined /> Tra cứu</>}
          style={{ width: 'min(360px, 100%)' }}
        />
        {(lookup || error || completed) && <Button onClick={() => { setCode(''); setLookup(null); setCompleted(null); setError(''); }}>Xóa kết quả</Button>}
      </Space>

      {error && <Alert type="warning" showIcon message={error} style={{ marginTop: 16 }} />}

      {completed && <div className="store-pickup-success" role="status">
        <CheckCircleOutlined className="store-pickup-success-icon" />
        <div className="store-pickup-success-copy">
          <strong>Đã bàn giao đơn {completed.orderCode || `#${completed.id}`}</strong>
          <span>Trạng thái: Đã hoàn tất · Thực nhận: {money(completed.storeEarning)}</span>
        </div>
        <Link to={`/store/orders/${completed.id}`}><Button>Xem đơn hàng</Button></Link>
      </div>}

      {lookup && <div style={{ marginTop: 20 }}>
        {lookup.early && <Alert type="info" showIcon style={{ marginBottom: 14 }}
          message="Đơn hàng chưa tới giờ nhận chính thức"
          description="Hệ thống chỉ cho phép bàn giao sớm tối đa 15 phút trước giờ bắt đầu." />}
        {lookup.late && <Alert type="warning" showIcon style={{ marginBottom: 14 }}
          message="Đơn hàng đã qua giờ kết thúc dự kiến"
          description="Kiểm tra nhanh tình trạng túi trước khi xác nhận bàn giao trong thời gian ân hạn." />}

        <Descriptions bordered column={{ xs: 1, sm: 2 }} items={[
          { key: 'orderCode', label: 'Mã đơn', children: <Link className="store-pickup-value" to={`/store/orders/${lookup.orderId}`}>{lookup.orderCode || `#${lookup.orderId}`}</Link> },
          { key: 'pickupCode', label: 'Mã nhận hàng', children: <span className="store-pickup-code">{lookup.pickupCode}</span> },
          { key: 'customer', label: 'Khách hàng', children: lookup.customerName || `Khách #${lookup.customerId}` },
          { key: 'phone', label: 'Số điện thoại', children: lookup.customerPhone || 'Chưa cập nhật' },
          { key: 'total', label: 'Tổng tiền', children: money(lookup.totalAmount) },
          { key: 'window', label: 'Khung giờ nhận', span: 2, children: `${formatDateTime(lookup.pickupStart)} → ${formatDateTime(lookup.pickupEnd)}` },
        ]} />

        <Table
          style={{ marginTop: 16 }}
          rowKey={(item) => item.id || item.batchId}
          pagination={false}
          dataSource={lookup.items || []}
          columns={[
            { title: 'Mã túi', dataIndex: 'batchId', render: (id) => `#${id}` },
            { title: 'Số lượng', dataIndex: 'quantity' },
            { title: 'Đơn giá', dataIndex: 'unitPrice', render: money },
            { title: 'Thành tiền', dataIndex: 'subtotal', render: money },
          ]}
        />

        <Space className="store-pickup-actions" wrap>
          <Link to={`/store/orders/${lookup.orderId}`}><Button>Xem đơn hàng</Button></Link>
          <Button
            type="primary"
            loading={handingOver}
            onClick={() => confirmDialog({
              title: 'Xác nhận đã giao túi cho khách?',
              content: `Đơn ${lookup.orderCode || `#${lookup.orderId}`} (${lookup.pickupCode}) sẽ chuyển sang COMPLETED.`,
              okText: 'Đã giao',
              cancelText: 'Quay lại',
              tone: 'eco',
              onOk: confirmHandover,
            })}
          >
            Xác nhận đã giao
          </Button>
        </Space>
      </div>}
    </Card>
  </main>;
}
