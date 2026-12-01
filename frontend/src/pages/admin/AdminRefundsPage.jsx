import { useCallback, useState } from 'react';
import {
  Alert, Button, Descriptions, Form, Input, Modal, Select, Space, Spin, Table, Typography,
} from 'antd';
import { CheckOutlined, EyeOutlined, ReloadOutlined } from '@ant-design/icons';
import { useApiResource } from '../../hooks/useApiResource';
import { financeApi } from '../../services/financeApi';
import { toast } from '../../components/feedback';
import { formatDateTime, formatVnd as money } from '../../utils/format';
import { financeErrorMessage, refundReasonLabel, refundStatusMeta } from '../../utils/financeMeta';
import { StatusTag } from './adminShared';
import '../store/storePages.css';

export default function AdminRefundsPage() {
  const [status, setStatus] = useState();
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [detail, setDetail] = useState(null);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [completeTarget, setCompleteTarget] = useState(null);
  const [completing, setCompleting] = useState(false);
  const [form] = Form.useForm();

  const load = useCallback(
    () => financeApi.adminRefunds({ ...(status ? { status } : {}), page, size }),
    [status, page, size],
  );
  const refunds = useApiResource(load);

  async function openDetail(id) {
    setLoadingDetail(true);
    try {
      setDetail(await financeApi.adminRefund(id));
    } catch (failure) {
      toast.error(failure.message || 'Không tải được chi tiết hoàn tiền');
    } finally {
      setLoadingDetail(false);
    }
  }

  function openComplete(record) {
    setCompleteTarget(record);
    form.setFieldsValue({ gatewayRef: '' });
  }

  async function submitComplete(values) {
    if (!completeTarget || completing) return;
    setCompleting(true);
    try {
      const updated = await financeApi.completeAdminRefund(completeTarget.id, values.gatewayRef.trim());
      setCompleteTarget(null);
      form.resetFields();
      refunds.reload();
      toast.success(`Đã xác nhận hoàn tiền ${updated.refundCode || `#${updated.id}`}`);
      if (detail?.id === updated.id) openDetail(updated.id);
    } catch (failure) {
      toast.error(financeErrorMessage(failure, 'Không xác nhận được hoàn tiền'));
    } finally {
      setCompleting(false);
    }
  }

  return <main className="store-page">
    <div className="store-page-title">
      <div>
        <span>TÀI CHÍNH HỆ THỐNG</span>
        <h1>Quản lý hoàn tiền</h1>
        <p>Theo dõi các yêu cầu hoàn tiền phát sinh từ đơn hủy hoặc thanh toán trễ và ghi nhận mã giao dịch hoàn.</p>
      </div>
      <Button icon={<ReloadOutlined />} onClick={refunds.reload}>Làm mới</Button>
    </div>

    <div className="store-filters">
      <Select
        allowClear
        placeholder="Trạng thái hoàn tiền"
        style={{ minWidth: 200 }}
        value={status}
        onChange={(value) => { setStatus(value); setPage(0); }}
        options={Object.entries(refundStatusMeta).map(([value, meta]) => ({ value, label: meta.label }))}
      />
      <Button onClick={() => { setStatus(undefined); setPage(0); }}>Xóa lọc</Button>
    </div>

    {refunds.error && <Alert type="error" showIcon message={refunds.error} style={{ marginBottom: 16 }} />}

    <Table
      rowKey="id"
      loading={refunds.loading}
      dataSource={refunds.data?.items || []}
      scroll={{ x: 960 }}
      pagination={{
        current: page + 1,
        pageSize: size,
        total: refunds.data?.total || 0,
        showSizeChanger: true,
        pageSizeOptions: [10, 20, 50],
        onChange: (nextPage, nextSize) => {
          setPage(nextSize === size ? nextPage - 1 : 0);
          setSize(nextSize);
        },
      }}
      columns={[
        {
          title: 'Mã hoàn',
          dataIndex: 'refundCode',
          render: (code, record) => <Typography.Text strong>{code || `#${record.id}`}</Typography.Text>,
        },
        { title: 'Đơn hàng', dataIndex: 'orderId', render: (id) => `#${id}` },
        { title: 'Số tiền', dataIndex: 'amount', render: money },
        { title: 'Lý do', dataIndex: 'reason', render: refundReasonLabel },
        {
          title: 'Trạng thái',
          dataIndex: 'status',
          render: (value) => <StatusTag meta={refundStatusMeta} value={value} />,
        },
        { title: 'Mã giao dịch hoàn', dataIndex: 'gatewayRef', render: (value) => value || '—' },
        { title: 'Yêu cầu lúc', dataIndex: 'requestedAt', render: formatDateTime },
        {
          title: 'Thao tác',
          render: (_, record) => <Space>
            <Button size="small" icon={<EyeOutlined />} loading={loadingDetail} onClick={() => openDetail(record.id)}>
              Chi tiết
            </Button>
            <Button
              size="small"
              type="primary"
              icon={<CheckOutlined />}
              disabled={record.status !== 'PENDING'}
              onClick={() => openComplete(record)}
            >
              Xác nhận hoàn
            </Button>
          </Space>,
        },
      ]}
    />

    <Modal
      title={detail ? `Yêu cầu hoàn tiền ${detail.refundCode || `#${detail.id}`}` : 'Chi tiết hoàn tiền'}
      open={Boolean(detail)}
      width={720}
      onCancel={() => setDetail(null)}
      footer={<Space>
        <Button onClick={() => setDetail(null)}>Đóng</Button>
        {detail?.status === 'PENDING' && (
          <Button type="primary" icon={<CheckOutlined />} onClick={() => openComplete(detail)}>
            Xác nhận đã hoàn tiền
          </Button>
        )}
      </Space>}
    >
      {loadingDetail && <Spin />}
      {detail && <>
        <Descriptions bordered size="small" column={{ xs: 1, sm: 2 }} style={{ marginBottom: 16 }} items={[
          { key: 'code', label: 'Mã hoàn tiền', children: detail.refundCode || `#${detail.id}` },
          { key: 'order', label: 'Đơn hàng', children: `#${detail.orderId}` },
          { key: 'amount', label: 'Số tiền hoàn', children: money(detail.amount) },
          { key: 'status', label: 'Trạng thái', children: <StatusTag meta={refundStatusMeta} value={detail.status} /> },
          { key: 'reason', label: 'Lý do', span: 2, children: refundReasonLabel(detail.reason) },
          { key: 'gatewayRef', label: 'Mã giao dịch hoàn', children: detail.gatewayRef || 'Chưa có' },
          { key: 'requestedAt', label: 'Yêu cầu lúc', children: formatDateTime(detail.requestedAt) },
          { key: 'processedAt', label: 'Hoàn tất lúc', children: detail.processedAt ? formatDateTime(detail.processedAt) : 'Chưa xử lý' },
          { key: 'processedBy', label: 'Người xử lý', children: detail.processedBy ? `Admin #${detail.processedBy}` : '—' },
        ]} />
        {detail.payment && <Descriptions bordered size="small" title="Giao dịch thanh toán gốc" column={{ xs: 1, sm: 2 }} items={[
          { key: 'payId', label: 'Payment ID', children: `#${detail.payment.id}` },
          { key: 'txnRef', label: 'Mã tham chiếu', children: detail.payment.txnRef },
          { key: 'gatewayTxnNo', label: 'Mã VNPay', children: detail.payment.gatewayTxnNo || '—' },
          { key: 'paidAt', label: 'Thanh toán lúc', children: formatDateTime(detail.payment.paidAt) },
        ]} />}
      </>}
    </Modal>

    <Modal
      title={completeTarget ? `Xác nhận hoàn ${money(completeTarget.amount)}` : 'Xác nhận hoàn tiền'}
      open={Boolean(completeTarget)}
      onOk={() => form.submit()}
      okText="Xác nhận hoàn tiền"
      cancelText="Quay lại"
      confirmLoading={completing}
      onCancel={() => {
        if (!completing) {
          setCompleteTarget(null);
          form.resetFields();
        }
      }}
    >
      {completeTarget && <Alert
        type="info"
        showIcon
        style={{ marginBottom: 16 }}
        message={`Đơn #${completeTarget.orderId} · ${completeTarget.refundCode || `#${completeTarget.id}`}`}
        description="Chỉ xác nhận sau khi lệnh hoàn tiền qua VNPay hoặc chuyển khoản ngân hàng cho khách đã hoàn tất."
      />}
      <Form form={form} layout="vertical" onFinish={submitComplete}>
        <Form.Item
          name="gatewayRef"
          label="Mã giao dịch hoàn tiền (VNPay / ngân hàng)"
          rules={[
            { required: true, whitespace: true, message: 'Vui lòng nhập mã giao dịch hoàn tiền' },
            { max: 100, message: 'Tối đa 100 ký tự' },
          ]}
        >
          <Input maxLength={100} placeholder="VD: VNPAY-REF-20261201-001" />
        </Form.Item>
      </Form>
    </Modal>
  </main>;
}
