import { api } from './axios';

const OTP_EMAIL_TIMEOUT_MS = 45_000;

export const identityApi = {
  login: (credentials) => api.post('/auth/login', credentials),
  register: (details) => api.post('/auth/register', details),
  sendRegistrationOtp: (email) => api.post('/auth/register/otp', { email }, { timeout: OTP_EMAIL_TIMEOUT_MS }),
  sendForgotPasswordOtp: (email) => api.post('/auth/forgot-password/otp', { email }, { timeout: OTP_EMAIL_TIMEOUT_MS }),
  resetForgotPassword: (details) => api.post('/auth/forgot-password/reset', details),
  googleLogin: (idToken) => api.post('/auth/google', { idToken }),
  linkGoogle: (idToken, password) => api.post('/me/google', { idToken, password }),
  me: () => api.get('/me'),
  updateProfile: (details) => api.put('/me', details),
  changePassword: (details) => api.put('/me/password', details),
  users: (params) => api.get('/admin/users', { params }),
  auditLogs: (params) => api.get('/admin/audit-logs', { params }),
  setUserLocked: (id, locked) => api.post(`/admin/users/${id}/${locked ? 'lock' : 'unlock'}`),
  resetPassword: (id) => api.post(`/admin/users/${id}/reset-password`),
};
