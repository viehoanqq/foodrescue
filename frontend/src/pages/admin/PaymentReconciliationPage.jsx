import { useCallback, useRef, useState } from 'react';
import { Alert, Button, Descriptions, InputNumber, Modal, Select, Space, Table, Tag } from 'antd';
import { financeApi } from '../../services/financeApi';
import { useApiResource } from '../../hooks/useApiResource';
import { toast } from '../../components/feedback';
import { money } from '../../demo/data';
import { paymentTxStatusMeta } from '../../utils/financeMeta';

const formatTime = value => value ? new Date(value).toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' }) : 'Chưa có';

const labels = {
  WAITING: 'Chờ đến hạn đối soát', IN_PROGRESS: 'Đang truy vấn VNPay', RETRY: 'Chờ truy vấn lại',
  MANUAL_REVIEW: 'Cần kiểm tra thủ công', RESOLVED: 'Đã có kết quả',
};

export default function PaymentReconciliationPage() {
  const [mode, setMode] = useState('ALL');
  const [page, setPage] = useState(0);
  const [paymentId, setPaymentId] = useState(null);
  const [detail, setDetail] = useState(null);
  const [busy, setBusy] = useState(false);
  const locked = useRef(false);
  const load = useCallback(() => {
    if (mode === 'REVIEW') return financeApi.paymentReviews({ page, size: 20 });
    return financeApi.payments({ page, size: 20, ...(mode === 'ALL' ? {} : { status: mode }) });
  }, [mode, page]);
  const list = useApiResource(load);

  async function inspect(id, query = false) {
    if (!id || locked.current) return;
    locked.current = true;
    setBusy(true);
    try {
      const value = query ? await financeApi.reconcilePayment(id) : await financeApi.paymentReconciliation(id);
      setDetail(value);
      setPaymentId(id);
      if (query) {
        list.reload();
        toast.info(value.queried ? 'Đã truy vấn VNPay và cập nhật kết quả'
          : 'Chưa thể truy vấn: giao dịch chưa đến hạn, đang được xử lý hoặc đã có kết quả.');
      }
    } catch (error) { toast.error(error.message); }
    finally { locked.current = false; setBusy(false); }
  }

  return <div className="admin-page"><h1>Đối soát thanh toán</h1>
    <Alert type="info" showIcon message="Xác minh trạng thái tiền từ VNPay"
      description="Giao dịch chưa rõ kết quả tiếp tục được giữ chờ. Truy vấn lại không thực hiện thu tiền hay hoàn tiền. Nếu đã trừ tiền nhưng chưa rõ kết quả, cần kiểm tra với VNPay trước khi cho khách thanh toán lại." />
    <Space wrap style={{ margin: '20px 0' }}>
      <Select aria-label="Nhóm giao dịch" value={mode} style={{ minWidth: 230 }} onChange={value => { setMode(value); setPage(0); }}
        options={[
          { value: 'ALL', label: 'Tất cả giao dịch' },
          { value: 'PENDING', label: 'Đang chờ thanh toán (PENDING)' },
          { value: 'SUCCESS', label: 'Thanh toán thành công' },
          { value: 'FAILED', label: 'Thanh toán thất bại' },
          { value: 'REVIEW', label: 'Cần kiểm tra thủ công' },
        ]} />
      <Button onClick={list.reload}>Tải lại danh sách</Button>
      <InputNumber aria-label="Mã giao dịch Finance" min={1} precision={0} value={paymentId}
        onChange={setPaymentId} placeholder="Payment ID" />
      <Button loading={busy} disabled={!paymentId} onClick={() => inspect(paymentId)}>Xem lịch sử</Button>
    </Space>
    {list.error && <Alert type="error" message={list.error} />}
    <Table rowKey={row => row.paymentId || row.id} loading={list.loading} dataSource={list.data?.items || []}
      scroll={{ x: 720 }} pagination={{ current: page + 1, pageSize: 20, total: list.data?.total || 0,
        showSizeChanger: false, onChange: value => setPage(value - 1) }} columns={[
        { title: 'Payment', render: (_, row) => row.paymentId || row.id },
        { title: 'Đơn hàng', dataIndex: 'orderId' },
        { title: 'Số tiền', dataIndex: 'amount', render: money },
        { title: 'Trạng thái tiền', dataIndex: 'status', render: value => {
          const meta = paymentTxStatusMeta[value];
          return <Tag color={meta?.color}>{meta?.label || value || '—'}</Tag>;
        } },
        { title: 'Số lần truy vấn', dataIndex: 'attempts' },
        { title: 'Kết quả gần nhất', dataIndex: 'lastCode' },
        { title: 'Chi tiết', render: (_, row) => <Button disabled={busy} onClick={() => inspect(row.paymentId || row.id)}>Xem</Button> },
      ]} />
    <Modal
      title={detail ? `Chi tiết đối soát giao dịch #${detail.paymentId}` : 'Chi tiết đối soát giao dịch'}
      open={Boolean(detail)}
      width={850}
      onCancel={() => setDetail(null)}
      footer={<Button onClick={() => setDetail(null)}>Đóng</Button>}
    >
      {detail && <>
        <Descriptions bordered size="small" column={{ xs: 1, sm: 2 }} items={[
        { key: 'order', label: 'Đơn hàng', children: detail.orderId },
        { key: 'payment', label: 'Trạng thái tiền', children: detail.paymentStatus },
        { key: 'state', label: 'Đối soát', children: labels[detail.reconciliationState] || detail.reconciliationState },
        { key: 'attempts', label: 'Số lần truy vấn', children: detail.attempts },
        { key: 'last', label: 'Kết quả gần nhất', children: detail.lastCode || 'Chưa truy vấn' },
        { key: 'next', label: 'Lần truy vấn sớm nhất', children: detail.nextAttemptAt ? formatTime(detail.nextAttemptAt) : 'Không có lịch tự động' },
        ]} />
        <Button type="primary" loading={busy} disabled={detail.paymentStatus !== 'PENDING'}
          onClick={() => inspect(detail.paymentId, true)}>Truy vấn lại VNPay</Button>
        <p>Hệ thống áp dụng thời gian chờ giữa các lần truy vấn. Chỉ kết quả đã xác minh mới được cập nhật; không đánh dấu thất bại bằng tay.</p>
        <Table rowKey="requestId" size="small" dataSource={detail.history} scroll={{ x: 700 }} pagination={false} columns={[
          { title: 'Thời điểm', dataIndex: 'requestedAt', render: formatTime }, { title: 'Kết quả', dataIndex: 'outcome' },
          { title: 'Mã xử lý', dataIndex: 'resultCode' }, { title: 'Trạng thái VNPay', dataIndex: 'gatewayStatus' },
          { title: 'Người yêu cầu', dataIndex: 'actorId', render: value => value || 'Tự động' },
        ]} />
      </>}
    </Modal>
  </div>;
}
