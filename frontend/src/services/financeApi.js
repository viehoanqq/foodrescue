import { api, TOKEN_KEY } from './axios';

// Keep keys across reloads and ambiguous network failures. Only rotate after a definitive FAILED result.
export function requestKey(scope) {
  const storageKey = `fr_request:${scope}`;
  let key = sessionStorage.getItem(storageKey);
  if (!key) {
    key = crypto.randomUUID();
    sessionStorage.setItem(storageKey, key);
  }
  return key;
}

export function clearRequestKey(scope) {
  sessionStorage.removeItem(`fr_request:${scope}`);
}

export function hasRequestKey(scope) {
  return Boolean(sessionStorage.getItem(`fr_request:${scope}`));
}

export const financeApi = {
  payments: (params) => api.get('/admin/finance/payments', { params }),
  paymentReviews: (params) => api.get('/admin/finance/payment-reconciliation', { params }),
  paymentReconciliation: (id) => api.get(`/admin/finance/payments/${id}/reconciliation`),
  reconcilePayment: (id) => api.post(`/admin/finance/payments/${id}/reconcile`),
  paymentLink: (orderId, key) => api.post('/payments/vnpay-url', { orderId }, {
    headers: { 'Idempotency-Key': key },
  }),
  simulatePayment: (orderId, method, key) => {
    const token = localStorage.getItem(TOKEN_KEY);
    return api.post('/payments/simulate', { orderId, method }, {
      headers: {
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        'Idempotency-Key': key,
      },
    });
  },
  // The signed return URL works even when the browser session has expired.
  result: (params) => api.get('/payments/vnpay/return', { params, skipAuth: true }),
  storeRevenue: (params) => api.get('/store/revenue', { params }),
  storeStatement: (params) => api.get('/store/statement', { params }),
  storePayouts: (params) => api.get('/store/payouts', { params }),
  storePayout: (id) => api.get(`/store/payouts/${id}`),
  requestStorePayout: (from, to, key) => api.post('/store/payouts/request', { from, to }, {
    headers: { 'Idempotency-Key': key },
  }),
  adminDashboard: (params) => api.get('/admin/dashboard', { params }),
  reconciliation: () => api.get('/admin/finance'),
  adminRefunds: (params) => api.get('/admin/refunds', { params }),
  adminRefund: (id) => api.get(`/admin/refunds/${id}`),
  completeAdminRefund: (id, gatewayRef) => api.post(`/admin/refunds/${id}/complete`, { gatewayRef }),
  adminPayouts: (params) => api.get('/admin/payouts', { params }),
  adminPayout: (id) => api.get(`/admin/payouts/${id}`),
  createAdminPayout: (payload, key) => api.post('/admin/payouts', payload, {
    headers: { 'Idempotency-Key': key },
  }),
  markAdminPayoutPaid: (id, transferRef) => api.post(`/admin/payouts/${id}/paid`, { transferRef }),
  cancelAdminPayout: (id) => api.post(`/admin/payouts/${id}/cancel`),
};
