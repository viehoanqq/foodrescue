export const orderStatusMeta = {
  PENDING_PAYMENT: { label: 'Chờ thanh toán', color: 'gold' },
  CONFIRMED: { label: 'Chờ nhận', color: 'green' },
  COMPLETED: { label: 'Đã hoàn thành', color: 'blue' },
  CANCELLED: { label: 'Đã hủy', color: 'red' },
  EXPIRED: { label: 'Hết hạn', color: 'default' },
  NO_SHOW: { label: 'Không đến nhận', color: 'volcano' },
};

export const orderPaymentStatusMeta = {
  UNPAID: { label: 'Chưa thanh toán', color: 'default' },
  PAID: { label: 'Đã thanh toán', color: 'green' },
  REFUND_PENDING: { label: 'Chờ hoàn tiền', color: 'orange' },
  REFUNDED: { label: 'Đã hoàn tiền', color: 'purple' },
};

export const paymentTxStatusMeta = {
  PENDING: { label: 'Chờ kết quả', color: 'gold' },
  SUCCESS: { label: 'Thành công', color: 'green' },
  FAILED: { label: 'Thất bại', color: 'red' },
};

export const payoutStatusMeta = {
  PENDING: { label: 'Chờ chi trả', color: 'gold' },
  PAID: { label: 'Đã chi trả', color: 'green' },
  CANCELLED: { label: 'Đã hủy', color: 'red' },
};

export const refundStatusMeta = {
  PENDING: { label: 'Chờ hoàn tiền', color: 'gold' },
  COMPLETED: { label: 'Đã hoàn tiền', color: 'green' },
};

const refundReasonLabels = {
  ADMIN_CANCELLED: 'Quản trị viên hủy đơn',
  STORE_CANCELLED: 'Cửa hàng hủy đơn',
  CUSTOMER_CANCELLED: 'Khách hàng hủy đơn',
  LATE_PAYMENT: 'Thanh toán sau khi đơn hết hạn',
  BATCH_CANCELLED: 'Túi giải cứu bị hủy',
};

export function refundReasonLabel(reason) {
  return refundReasonLabels[reason] || reason || '—';
}

export function financeErrorMessage(error, fallback = 'Thao tác tài chính thất bại') {
  const code = error?.code;
  if (code === 'PAYOUT_ORDER_ALREADY_USED') {
    return 'Không có đơn hàng đủ điều kiện chưa chi trả trong khoảng ngày đã chọn (hoặc các đơn đã thuộc kỳ chi trả khác).';
  }
  if (code === 'PAYMENT_INTENT_INVALID') {
    return 'Cửa hàng chưa có đầy đủ thông tin tài khoản ngân hàng hợp lệ để nhận chi trả.';
  }
  if (code === 'IDEMPOTENCY_CONFLICT') {
    return 'Yêu cầu bị trùng khóa hoặc xung đột với dữ liệu giao dịch đã tạo.';
  }
  if (code === 'PAYMENT_ALREADY_FINAL') {
    return 'Bản ghi đã ở trạng thái kết thúc, không thể thay đổi thêm.';
  }
  return error?.message || fallback;
}
