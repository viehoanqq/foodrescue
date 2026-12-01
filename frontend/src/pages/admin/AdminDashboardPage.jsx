import { useCallback, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Alert, Button, Card, Col, DatePicker, Row, Space, Statistic, Table, Tag, Typography,
} from 'antd';
import {
  ArrowRightOutlined, BankOutlined, DollarOutlined, InboxOutlined, ReloadOutlined, ShopOutlined, UserOutlined,
} from '@ant-design/icons';
import dayjs from 'dayjs';
import { useApiResource } from '../../hooks/useApiResource';
import { financeApi } from '../../services/financeApi';
import { formatVnd as money } from '../../utils/format';
import '../store/storePages.css';

const { RangePicker } = DatePicker;

export default function AdminDashboardPage() {
  const [range, setRange] = useState([dayjs().subtract(29, 'day'), dayjs()]);
  const from = range?.[0]?.format('YYYY-MM-DD');
  const to = range?.[1]?.format('YYYY-MM-DD');

  const loadDashboard = useCallback(() => financeApi.adminDashboard({ from, to }), [from, to]);
  const loadReconciliation = useCallback(() => financeApi.reconciliation(), []);

  const dashboard = useApiResource(loadDashboard);
  const reconciliation = useApiResource(loadReconciliation);

  const counts = dashboard.data?.counts;
  const users = counts?.users || {};
  const stores = counts?.stores || {};
  const recon = reconciliation.data || {};
  const dailyRows = [...(dashboard.data?.daily || [])].reverse();

  function reloadAll() {
    dashboard.reload();
    reconciliation.reload();
  }

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>QUẢN TRỊ HỆ THỐNG</span>
        <h1>Tổng quan vận hành</h1>
        <p>Theo dõi tài khoản, cửa hàng đối tác, dòng tiền đơn hàng hoàn tất và các đầu việc chờ xử lý.</p>
      </div>
      <Space wrap>
        <RangePicker
          allowClear={false}
          format="DD/MM/YYYY"
          value={range}
          onChange={(next) => {
            if (next?.[0] && next?.[1]) setRange(next);
          }}
        />
        <Button icon={<ReloadOutlined />} onClick={reloadAll}>Làm mới</Button>
      </Space>
    </div>

    {dashboard.error && <Alert type="error" showIcon message={dashboard.error} style={{ marginBottom: 16 }} />}
    {reconciliation.error && <Alert type="warning" showIcon message={reconciliation.error} style={{ marginBottom: 16 }} />}

    <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={dashboard.loading}>
          <Statistic title="Tổng tài khoản" value={users.totalUsers ?? 0} prefix={<UserOutlined />} />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Khách hoạt động: {users.activeCustomers ?? 0}
          </div>
          <Link to="/admin/users" style={{ display: 'inline-block', marginTop: 8, fontSize: 13 }}>
            Quản lý tài khoản <ArrowRightOutlined />
          </Link>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={dashboard.loading}>
          <Statistic title="Cửa hàng đã duyệt" value={stores.approved ?? 0} prefix={<ShopOutlined />} />
          <Space size={4} wrap style={{ marginTop: 8 }}>
            <Tag color="gold">Chờ duyệt: {stores.pending ?? 0}</Tag>
            <Tag color="red">Đã khóa: {stores.locked ?? 0}</Tag>
          </Space>
          <div>
            <Link to="/admin/stores" style={{ display: 'inline-block', marginTop: 8, fontSize: 13 }}>
              Duyệt cửa hàng <ArrowRightOutlined />
            </Link>
          </div>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={reconciliation.loading}>
          <Statistic title="Chờ hoàn tiền" value={Number(recon.refundPending || 0)} suffix="đ" />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Đã hoàn: {money(recon.refunded)}
          </div>
          <Link to="/admin/refunds" style={{ display: 'inline-block', marginTop: 8, fontSize: 13 }}>
            Xử lý hoàn tiền <ArrowRightOutlined />
          </Link>
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={reconciliation.loading}>
          <Statistic title="Chờ chi trả cửa hàng" value={Number(recon.payoutPending || 0)} suffix="đ" prefix={<BankOutlined />} />
          <div style={{ marginTop: 8, color: '#5f6b65', fontSize: 13 }}>
            Chưa gom kỳ: {money(recon.unallocated)}
          </div>
          <Link to="/admin/payouts" style={{ display: 'inline-block', marginTop: 8, fontSize: 13 }}>
            Quản lý chi trả <ArrowRightOutlined />
          </Link>
        </Card>
      </Col>
    </Row>

    <Card
      className="store-card"
      title={<><DollarOutlined />Doanh thu đối soát theo kỳ ({from} → {to})</>}
      extra={<Link to="/admin/orders"><Button size="small" icon={<InboxOutlined />}>Xem đơn hàng</Button></Link>}
    >
      <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
        <Col xs={24} sm={12} lg={6}>
          <Statistic title="Đơn đủ điều kiện" value={dashboard.data?.orderCount || 0} />
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Statistic title="Tổng doanh thu (GMV)" value={Number(dashboard.data?.grossAmount || 0)} suffix="đ" />
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Statistic title="Hoa hồng nền tảng" value={Number(dashboard.data?.commissionAmount || 0)} suffix="đ" />
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Statistic title="Thực nhận cửa hàng" value={Number(dashboard.data?.netAmount || 0)} suffix="đ" />
        </Col>
      </Row>

      <Typography.Title level={5} style={{ marginBottom: 12 }}>Chi tiết theo ngày</Typography.Title>
      <Table
        rowKey="day"
        loading={dashboard.loading}
        dataSource={dailyRows}
        pagination={{ pageSize: 10, showSizeChanger: false }}
        columns={[
          { title: 'Ngày', dataIndex: 'day' },
          { title: 'Số đơn', dataIndex: 'orderCount' },
          { title: 'Doanh thu (GMV)', dataIndex: 'grossAmount', render: money },
          { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
          { title: 'Thực nhận cửa hàng', dataIndex: 'netAmount', render: money },
        ]}
      />
    </Card>
  </main>;
}
