export const formatVnd = (value) => `${Number(value || 0).toLocaleString('vi-VN')} đ`;

export const formatDateTime = (value) => (value ? String(value).replace('T', ' ').slice(0, 16) : 'Chưa có');
