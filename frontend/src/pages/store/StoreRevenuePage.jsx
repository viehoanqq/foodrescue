import { useCallback, useState } from 'react';
import {
  Alert, Button, Card, Col, DatePicker, Descriptions, Modal, Row, Select, Space, Spin, Statistic, Table, Tabs, Tag,
} from 'antd';
import { ReloadOutlined } from '@ant-design/icons';
import dayjs from 'dayjs';
import { useApiResource } from '../../hooks/useApiResource';
import { financeApi } from '../../services/financeApi';
import { toast } from '../../components/feedback';
import { formatDateTime, formatVnd as money } from '../../utils/format';
import './storePages.css';

const { RangePicker } = DatePicker;

const payoutStatusMeta = {
  PENDING: { label: 'Chờ chi trả', color: 'gold' },
  PAID: { label: 'Đã chi trả', color: 'green' },
  CANCELLED: { label: 'Đã hủy', color: 'red' },
};

export default function StoreRevenuePage() {
  const [range, setRange] = useState([dayjs().subtract(29, 'day'), dayjs()]);
  const [statementPage, setStatementPage] = useState(0);
  const [payoutPage, setPayoutPage] = useState(0);
  const [payoutStatus, setPayoutStatus] = useState();
  const [selectedPayout, setSelectedPayout] = useState(null);
  const [loadingDetail, setLoadingDetail] = useState(false);

  const from = range?.[0]?.format('YYYY-MM-DD');
  const to = range?.[1]?.format('YYYY-MM-DD');

  const loadRevenue = useCallback(() => financeApi.storeRevenue({ from, to }), [from, to]);
  const loadStatement = useCallback(
    () => financeApi.storeStatement({ from, to, page: statementPage, size: 10 }),
    [from, to, statementPage],
  );
  const loadPayouts = useCallback(
    () => financeApi.storePayouts({ ...(payoutStatus ? { status: payoutStatus } : {}), page: payoutPage, size: 10 }),
    [payoutStatus, payoutPage],
  );

  const revenue = useApiResource(loadRevenue);
  const statement = useApiResource(loadStatement);
  const payouts = useApiResource(loadPayouts);

  async function openPayout(id) {
    setLoadingDetail(true);
    try {
      setSelectedPayout(await financeApi.storePayout(id));
    } catch (failure) {
      toast.error(failure.message || 'Không tải được chi tiết kỳ chi trả');
    } finally {
      setLoadingDetail(false);
    }
  }

  function reloadAll() {
    revenue.reload();
    statement.reload();
    payouts.reload();
  }

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>TÀI CHÍNH CỬA HÀNG</span>
        <h1>Doanh thu &amp; Chi trả</h1>
        <p>Tổng hợp doanh thu đủ điều kiện đối soát, hoa hồng nền tảng và các kỳ thanh toán.</p>
      </div>
      <Space wrap>
        <RangePicker
          allowClear={false}
          format="DD/MM/YYYY"
          value={range}
          onChange={(next) => {
            if (next?.[0] && next?.[1]) {
              setRange(next);
              setStatementPage(0);
            }
          }}
        />
        <Button icon={<ReloadOutlined />} onClick={reloadAll}>Làm mới</Button>
      </Space>
    </div>

    {revenue.error && <Alert type="error" showIcon message={revenue.error} style={{ marginBottom: 16 }} />}

    <Row gutter={[16, 16]} style={{ marginBottom: 20 }}>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={revenue.loading}>
          <Statistic title="Đơn đủ điều kiện" value={revenue.data?.orderCount || 0} />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={revenue.loading}>
          <Statistic title="Tổng doanh thu" value={Number(revenue.data?.grossAmount || 0)} suffix="đ" />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={revenue.loading}>
          <Statistic title="Hoa hồng nền tảng" value={Number(revenue.data?.commissionAmount || 0)} suffix="đ" />
        </Card>
      </Col>
      <Col xs={24} sm={12} lg={6}>
        <Card className="store-card" loading={revenue.loading}>
          <Statistic title="Thực nhận cửa hàng" value={Number(revenue.data?.netAmount || 0)} suffix="đ" />
        </Card>
      </Col>
    </Row>

    <Card className="store-card">
      <Tabs items={[
        {
          key: 'daily',
          label: 'Theo ngày',
          children: <Table
            rowKey="day"
            loading={revenue.loading}
            dataSource={revenue.data?.daily || []}
            pagination={{ pageSize: 15, showSizeChanger: false }}
            columns={[
              { title: 'Ngày', dataIndex: 'day' },
              { title: 'Số đơn', dataIndex: 'orderCount' },
              { title: 'Doanh thu', dataIndex: 'grossAmount', render: money },
              { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
              { title: 'Thực nhận', dataIndex: 'netAmount', render: money },
            ]}
          />,
        },
        {
          key: 'statement',
          label: 'Bảng kê đơn hàng',
          children: <>
            {statement.error && <Alert type="error" showIcon message={statement.error} style={{ marginBottom: 12 }} />}
            <Table
              rowKey="orderId"
              loading={statement.loading}
              dataSource={statement.data?.items || []}
              scroll={{ x: 840 }}
              pagination={{
                current: statementPage + 1,
                pageSize: 10,
                total: statement.data?.total || 0,
                showSizeChanger: false,
                onChange: (next) => setStatementPage(next - 1),
              }}
              columns={[
                { title: 'Đơn hàng', dataIndex: 'orderId', render: (id) => `#${id}` },
                { title: 'Trạng thái', dataIndex: 'status', render: (value) => <Tag>{value}</Tag> },
                { title: 'Hoàn tất lúc', dataIndex: 'completedAt', render: formatDateTime },
                { title: 'Tổng tiền', dataIndex: 'totalAmount', render: money },
                { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
                { title: 'Thực nhận', dataIndex: 'storeEarning', render: money },
                {
                  title: 'Kỳ chi trả',
                  render: (_, row) => row.payoutCode
                    ? <Tag color={payoutStatusMeta[row.payoutStatus]?.color || 'default'}>
                        {row.payoutCode} · {payoutStatusMeta[row.payoutStatus]?.label || row.payoutStatus}
                      </Tag>
                    : <Tag>Chưa đưa vào kỳ</Tag>,
                },
              ]}
            />
          </>,
        },
        {
          key: 'payouts',
          label: 'Kỳ chi trả',
          children: <>
            <Space style={{ marginBottom: 14 }}>
              <Select
                allowClear
                placeholder="Trạng thái kỳ chi trả"
                style={{ minWidth: 190 }}
                value={payoutStatus}
                onChange={(value) => { setPayoutStatus(value); setPayoutPage(0); }}
                options={Object.entries(payoutStatusMeta).map(([value, meta]) => ({ value, label: meta.label }))}
              />
            </Space>
            {payouts.error && <Alert type="error" showIcon message={payouts.error} style={{ marginBottom: 12 }} />}
            <Table
              rowKey="id"
              loading={payouts.loading}
              dataSource={payouts.data?.items || []}
              scroll={{ x: 920 }}
              pagination={{
                current: payoutPage + 1,
                pageSize: 10,
                total: payouts.data?.total || 0,
                showSizeChanger: false,
                onChange: (next) => setPayoutPage(next - 1),
              }}
              columns={[
                { title: 'Mã kỳ', dataIndex: 'payoutCode' },
                { title: 'Khoảng ngày', render: (_, row) => `${row.periodFrom} → ${row.periodTo}` },
                { title: 'Doanh thu', dataIndex: 'grossAmount', render: money },
                { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
                { title: 'Thực nhận', dataIndex: 'netAmount', render: money },
                { title: 'Tài khoản nhận', render: (_, row) => `${row.bankName || ''} ${row.bankAccountNo || ''}`.trim() || '—' },
                {
                  title: 'Trạng thái',
                  dataIndex: 'status',
                  render: (value) => <Tag color={payoutStatusMeta[value]?.color || 'default'}>{payoutStatusMeta[value]?.label || value}</Tag>,
                },
                { title: 'Mã chuyển khoản', dataIndex: 'transferRef', render: (value) => value || '—' },
                {
                  title: 'Chi tiết',
                  render: (_, row) => <Button size="small" loading={loadingDetail} onClick={() => openPayout(row.id)}>Xem</Button>,
                },
              ]}
            />
          </>,
        },
      ]} />
    </Card>

    <Modal
      title={selectedPayout ? `Kỳ chi trả ${selectedPayout.payoutCode}` : 'Chi tiết kỳ chi trả'}
      open={Boolean(selectedPayout)}
      footer={<Button onClick={() => setSelectedPayout(null)}>Đóng</Button>}
      onCancel={() => setSelectedPayout(null)}
      width={760}
    >
      {loadingDetail && <Spin />}
      {selectedPayout && <>
        <Descriptions bordered size="small" column={{ xs: 1, sm: 2 }} style={{ marginBottom: 16 }} items={[
          { key: 'period', label: 'Khoảng ngày', children: `${selectedPayout.periodFrom} → ${selectedPayout.periodTo}` },
          {
            key: 'status',
            label: 'Trạng thái',
            children: <Tag color={payoutStatusMeta[selectedPayout.status]?.color || 'default'}>
              {payoutStatusMeta[selectedPayout.status]?.label || selectedPayout.status}
            </Tag>,
          },
          { key: 'gross', label: 'Doanh thu', children: money(selectedPayout.grossAmount) },
          { key: 'net', label: 'Thực nhận', children: <strong>{money(selectedPayout.netAmount)}</strong> },
          { key: 'bank', label: 'Tài khoản', children: `${selectedPayout.bankName || ''} · ${selectedPayout.bankAccountNo || ''}` },
          { key: 'transfer', label: 'Mã chuyển khoản', children: selectedPayout.transferRef || 'Chưa có' },
        ]} />
        <Table
          rowKey="orderId"
          size="small"
          pagination={false}
          dataSource={selectedPayout.items || []}
          columns={[
            { title: 'Đơn hàng', dataIndex: 'orderId', render: (id) => `#${id}` },
            { title: 'Tổng tiền', dataIndex: 'grossAmount', render: money },
            { title: 'Hoa hồng', dataIndex: 'commissionAmount', render: money },
            { title: 'Thực nhận', dataIndex: 'netAmount', render: money },
          ]}
        />
      </>}
    </Modal>
  </main>;
}
