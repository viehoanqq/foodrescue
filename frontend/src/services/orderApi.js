import { api } from './axios';

export function notifyCartChanged() {
  window.dispatchEvent(new Event('foodrescue:cart-changed'));
}

export const orderApi = {
  cart: () => api.get('/cart'),
  addItem: (batchId, quantity) => api.post('/cart/items', { batchId, quantity }),
  updateItem: (batchId, quantity) => api.put(`/cart/items/${batchId}`, { quantity }),
  removeItem: (batchId) => api.delete(`/cart/items/${batchId}`),
  create: (key) => api.post('/orders', undefined, { headers: { 'Idempotency-Key': key } }),
  list: (params) => api.get('/orders', { params }),
  detail: (id) => api.get(`/orders/${id}`),
  cancel: (id) => api.post(`/orders/${id}/cancel`),
};
