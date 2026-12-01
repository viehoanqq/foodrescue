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
  storeOrders: (params) => api.get('/store/orders', { params }),
  storeOrder: (id) => api.get(`/store/orders/${id}`),
  cancelStoreOrder: (id, reason) => api.post(`/store/orders/${id}/cancel`, reason ? { reason } : undefined),
  pickupLookup: (code) => api.get('/store/pickup/lookup', { params: { code } }),
  pickupHandover: (pickupCode) => api.post('/store/pickup/handover', { pickupCode }),
  adminOrders: (params) => api.get('/admin/orders', { params }),
  adminOrder: (id) => api.get(`/admin/orders/${id}`),
  cancelAdminOrder: (id, reason) => api.post(`/admin/orders/${id}/cancel`, reason ? { reason } : undefined),
};
