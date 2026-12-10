export const formatVnd = (value) => `${Number(value || 0).toLocaleString('vi-VN')} đ`;

export const formatDateTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 16) : 'Chưa có');

export const formatReviewDateTime = (value) => {
  if (!value) return '';
  const timestamp = String(value);
  const hasTimezone = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(timestamp);
  const date = new Date(hasTimezone ? timestamp : `${timestamp}Z`);
  if (Number.isNaN(date.getTime())) return timestamp;
  return new Intl.DateTimeFormat('vi-VN', {
    timeZone: 'Asia/Ho_Chi_Minh',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(date);
};
