import { useCallback, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Alert, Button, Card, Col, Descriptions, Modal, Row, Select, Space, Statistic, Table, Tag,
} from 'antd';
import { DollarOutlined, EyeOutlined, ReloadOutlined, SafetyCertificateOutlined } from '@ant-design/icons';
import { useApiResource } from '../../hooks/useApiResource';
import { financeApi } from '../../services/financeApi';
import { formatDateTime } from '../../utils/format';
import { paymentTxStatusMeta } from '../../utils/financeMeta';
import { StatusTag } from './adminShared';
import '../store/storePages.css';

const tabularNumberStyle = { fontVariantNumeric: 'tabular-nums' };
const formatVND = (amount) => `${Number(amount ?? 0).toLocaleString('en-US', { maximumFractionDigits: 0 })} đ`;
const formatMoney = (amount) => <span style={tabularNumberStyle}>{formatVND(amount)}</span>;

export default function AdminFinancePage() {
  const [status, setStatus] = useState();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [paymentDetail, setPaymentDetail] = useState(null);

  const loadReconciliation = useCallback(() => financeApi.reconciliation(), []);
  const loadPayments = useCallback(
    () => financeApi.payments({ ...(status ? { status } : {}), page, size }),
    [status, page, size],
  );

  const recon = useApiResource(loadReconciliation);
  const payments = useApiResource(loadPayments);

  const summary = recon.data;
  const diff = Number(summary?.difference || 0);
  const apiLoading = recon.loading || payments.loading;

  function reloadAll() {
    if (apiLoading) return;
    recon.reload();
    payments.reload();
  }

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>TÀI CHÍNH HỆ THỐNG</span>
        <h1>Tổng quan &amp; Đối soát sổ cái</h1>
        <p>Kiểm tra cân đối dòng tiền VNPay, nghĩa vụ chi trả cửa hàng, hoàn tiền và nhật ký giao dịch thanh toán.</p>
      </div>
      <Space wrap>
        <Link
          to="/admin/payment-reconciliation"
          aria-disabled={apiLoading}
          onClick={(event) => {
            if (apiLoading) event.preventDefault();
          }}
        >
          <Button icon={<SafetyCertificateOutlined />} loading={apiLoading} disabled={apiLoading}>
            Đối soát giao dịch VNPay
          </Button>
        </Link>
        <Button icon={<ReloadOutlined />} loading={apiLoading} disabled={apiLoading} onClick={reloadAll}>
          Làm mới
        </Button>
      </Space>
    </div>

    {recon.error && <Alert type="error" showIcon message={recon.error} style={{ marginBottom: 16 }} />}

    {summary && <Alert
      type={diff === 0 ? 'success' : 'warning'}
      showIcon
      style={{
        marginBottom: 20,
        ...(diff === 0 ? { backgroundColor: '#fff', borderColor: '#d9e3dc' } : {}),
      }}
      message={diff === 0
        ? <>Sổ cái cân khớp (Chênh lệch: {formatMoney(diff)})</>
        : <>Phát hiện chênh lệch sổ cái: {formatMoney(diff)}</>}
      description={
        <Space wrap size={16}>
          <span>
            Outbox chờ gửi: <Tag><span style={tabularNumberStyle}>{summary.pendingOutbox ?? 0}</span></Tag>
          </span>
          <span>Cập nhật snapshot gần nhất: {summary.snapshotUpdatedAt ? formatDateTime(summary.snapshotUpdatedAt) : 'Chưa có'}</span>
        </Space>
      }
    />}

    <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={recon.loading}>
          <Statistic
            title="Tổng tiền đã thu (VNPay)"
            value={Number(summary?.received || 0)}
            formatter={formatMoney}
          />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Phân bổ = số dư đang giữ + đã chi trả cửa hàng + đã hoàn tiền cho khách.
          </div>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={recon.loading}>
          <Statistic title="Số dư đang giữ" value={Number(summary?.balance || 0)} formatter={formatMoney} />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Gồm đơn CONFIRMED chờ hoàn tất, khoản chưa gom kỳ chi trả và hoa hồng nền tảng.
          </div>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={recon.loading}>
          <Statistic title="Hoa hồng nền tảng" value={Number(summary?.commission || 0)} formatter={formatMoney} />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Khoản này đã được tính trong số dư đang giữ.
          </div>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={recon.loading}>
          <Statistic title="Chênh lệch đối soát" value={diff} formatter={formatMoney} />
        </Card>
      </Col>
    </Row>

    <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
      <Col xs={24} sm={12} lg={8}>
        <Card className="store-card" loading={recon.loading}>
          <Statistic title="Đã chi trả cửa hàng" value={Number(summary?.paidOut || 0)} formatter={formatMoney} />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Chờ chi trả: {formatMoney(summary?.payoutPending)} · Chưa gom kỳ: {formatMoney(summary?.unallocated)}
          </div>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={8}>
        <Card className="store-card" loading={recon.loading}>
          <Statistic title="Đã hoàn tiền cho khách" value={Number(summary?.refunded || 0)} formatter={formatMoney} />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Đang chờ hoàn tiền: {formatMoney(summary?.refundPending)}
          </div>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={8}>
        <Card className="store-card" loading={recon.loading}>
          <Statistic title="Đơn đã thu tiền chưa hoàn tất" value={Number(summary?.unfulfilled || 0)} formatter={formatMoney} />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Tổng tiền các đơn CONFIRMED chờ khách nhận hàng
          </div>
        </Card>
      </Col>
    </Row>

    <Card
      className="store-card"
      title={<><DollarOutlined />Lịch sử giao dịch thanh toán</>}
      extra={<Select
        allowClear
        placeholder="Trạng thái giao dịch"
        style={{ width: 190 }}
        value={status}
        onChange={(value) => { setStatus(value); setPage(0); }}
        options={Object.entries(paymentTxStatusMeta).map(([value, meta]) => ({ value, label: meta.label }))}
      />}
    >
      {payments.error && <Alert type="error" showIcon message={payments.error} style={{ marginBottom: 14 }} />}
      <Table
        className="admin-payment-history-table"
        rowKey="id"
        loading={payments.loading}
        dataSource={payments.data?.items || []}
        pagination={{
          current: page + 1,
          pageSize: size,
          total: payments.data?.total || 0,
          showSizeChanger: true,
          pageSizeOptions: [10, 20, 50],
          onChange: (nextPage, nextSize) => {
            setPage(nextSize === size ? nextPage - 1 : 0);
            setSize(nextSize);
          },
        }}
        columns={[
        { title: 'Payment ID', dataIndex: 'id', width: 95, render: (id) => <span style={tabularNumberStyle}>#{id}</span> },
        { title: 'Đơn hàng', dataIndex: 'orderId', width: 100, render: (id) => <span style={tabularNumberStyle}>#{id}</span> },
        { title: 'Số tiền', dataIndex: 'amount', width: 145, render: formatMoney },
          {
            title: 'Trạng thái',
            dataIndex: 'status',
            width: 130,
            render: (value) => <StatusTag meta={paymentTxStatusMeta} value={value} />,
          },
          { title: 'Thanh toán lúc', dataIndex: 'paidAt', width: 180, render: (value) => value ? formatDateTime(value) : '—' },
          { title: 'Tạo lúc', dataIndex: 'createdAt', width: 180, render: formatDateTime },
          {
            title: 'Chi tiết',
            width: 95,
            render: (_, record) => (
              <Button size="small" icon={<EyeOutlined />} onClick={() => setPaymentDetail(record)}>
                Xem
              </Button>
            ),
          },
        ]}
      />
    </Card>
    <Modal
      title={paymentDetail ? `Chi tiết giao dịch #${paymentDetail.id}` : 'Chi tiết giao dịch'}
      open={Boolean(paymentDetail)}
      width={760}
      onCancel={() => setPaymentDetail(null)}
      footer={<Button onClick={() => setPaymentDetail(null)}>Đóng</Button>}
    >
      {paymentDetail && <Descriptions bordered size="small" column={{ xs: 1, sm: 2 }} items={[
        { key: 'id', label: 'Payment ID', children: `#${paymentDetail.id}` },
        { key: 'order', label: 'Đơn hàng', children: `#${paymentDetail.orderId}` },
        { key: 'status', label: 'Trạng thái', children: <StatusTag meta={paymentTxStatusMeta} value={paymentDetail.status} /> },
        { key: 'amount', label: 'Số tiền', children: formatMoney(paymentDetail.amount) },
        { key: 'method', label: 'Phương thức', children: paymentDetail.paymentMethod || '—' },
        { key: 'reference', label: 'Mã tham chiếu', children: paymentDetail.txnRef || '—' },
        { key: 'gateway', label: 'Mã giao dịch VNPay', children: paymentDetail.gatewayTxnNo || '—' },
        { key: 'bank', label: 'Ngân hàng', children: paymentDetail.bankCode || '—' },
        { key: 'created', label: 'Tạo lúc', children: formatDateTime(paymentDetail.createdAt) },
        { key: 'expires', label: 'Hết hạn lúc', children: paymentDetail.expiresAt ? formatDateTime(paymentDetail.expiresAt) : '—' },
        { key: 'paid', label: 'Thanh toán lúc', children: paymentDetail.paidAt ? formatDateTime(paymentDetail.paidAt) : '—' },
      ]} />}
    </Modal>
  </main>;
}
