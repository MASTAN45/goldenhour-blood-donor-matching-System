// Build-time validation: VITE_API_URL must be set
if (!import.meta.env.VITE_API_URL && import.meta.env.MODE !== 'test') {
  throw new Error(
    'VITE_API_URL environment variable is required for production build.\n' +
    'Set it to your backend API URL (e.g., https://goldenhour-backend.onrender.com/api/v1)'
  );
}
import { ApiError, mapError } from './errors';

const API_URL = import.meta.env.VITE_API_URL;

let accessToken = localStorage.getItem('accessToken');
let refreshToken = localStorage.getItem('refreshToken');
let refreshPromise = null;

export const setTokens = (access, refresh) => {
  accessToken = access;
  refreshToken = refresh;
  if (access) localStorage.setItem('accessToken', access);
  else localStorage.removeItem('accessToken');
  if (refresh) localStorage.setItem('refreshToken', refresh);
  else localStorage.removeItem('refreshToken');
};

export const clearTokens = () => {
  accessToken = null;
  refreshToken = null;
  localStorage.removeItem('accessToken');
  localStorage.removeItem('refreshToken');
};

export const getAccessToken = () => accessToken;
export const getRefreshToken = () => refreshToken;

const tryRefresh = async () => {
  if (refreshPromise) return refreshPromise;
  const refresh = getRefreshToken();
  if (!refresh) return false;
  refreshPromise = (async () => {
    try {
      const res = await fetch(`${API_URL}/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken: refresh }),
      });
      if (!res.ok) return false;
      const data = await res.json();
      setTokens(data.accessToken, data.refreshToken);
      return true;
    } catch {
      return false;
    } finally {
      refreshPromise = null;
    }
  })();
  return refreshPromise;
};

const forceLogout = () => {
  // Guard: only logout once per page load
  if (forceLogout._done) return;
  forceLogout._done = true;
  clearTokens();
  localStorage.removeItem('user');
  sessionStorage.removeItem('jaanu_chat_history');
  window.location.href = '/login?reason=session_ended';
};
forceLogout._done = false;

export const apiClient = async (endpoint, options = {}) => {
  const url = `${API_URL}${endpoint}`;
  const method = options.method || 'GET';
  const headers = { ...options.headers };
  if (options.body) {
    headers['Content-Type'] = headers['Content-Type'] || 'application/json';
  }
  const token = getAccessToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  
  let res;
  let networkError = null;
  
  try {
    res = await fetch(url, { ...options, headers });
  } catch (err) {
    networkError = err;
    if (import.meta.env.DEV) console.error(`API Error: ${method} ${url}`, err);
    throw mapError(null, err, method, url);
  }
  
  if (res.status === 401) {
    const refreshed = await tryRefresh();
    if (refreshed) {
      headers.Authorization = `Bearer ${getAccessToken()}`;
      try {
        res = await fetch(url, { ...options, headers });
      } catch (err) {
        throw mapError(null, err, method, url);
      }
      if (res.status === 401) {
        // Do NOT log out when retry is still 401; surface access problem
        throw mapError(res, null, method, url, { code: 'ACCESS_PROBLEM', message: 'Access problem on this resource. Please contact support.' });
      }
    } else {
      forceLogout();
      throw mapError(res, null, method, url, { code: 'SESSION_EXPIRED', message: 'Your session has ended. Please sign in again.' });
    }
  }
  
  if (res.status === 204) return null;
  
  if (!res.ok) {
    let errorBody = null;
    try {
      errorBody = await res.json();
    } catch {}
    if (import.meta.env.DEV) {
      console.error(`API Error: ${res.status} ${method} ${url}`, errorBody);
    }
    throw mapError(res, null, method, url, errorBody);
  }
  
  if (options.responseType === 'text') {
    return await res.text();
  }

  try {
    return await res.json();
  } catch {
    return null;
  }
};

export const auth = {
  login: (email, password, secondFactor = {}) => {
    const body = { email, password };
    if (secondFactor?.totpCode) body.totpCode = secondFactor.totpCode;
    if (secondFactor?.recoveryCode) body.recoveryCode = secondFactor.recoveryCode;
    return apiClient('/auth/login', { method: 'POST', body: JSON.stringify(body) });
  },
  registerDonor: (data) =>
    apiClient('/auth/register/donor', { method: 'POST', body: JSON.stringify(data) }),
  registerHospital: (data) =>
    apiClient('/auth/register/hospital', { method: 'POST', body: JSON.stringify(data) }),
  logout: () => apiClient('/auth/logout', { method: 'POST' }),
  forgotPassword: (email) =>
    apiClient('/auth/password/forgot', { method: 'POST', body: JSON.stringify({ email }) }),
  validateResetToken: (token) =>
    apiClient('/auth/password/validate-token', { method: 'POST', body: JSON.stringify({ token }) }),
  resetPassword: (token, newPassword) =>
    apiClient('/auth/password/reset', { method: 'POST', body: JSON.stringify({ token, newPassword }) }),
};

export const donor = {
  getMe: () => apiClient('/donors/me'),
  getProfile: () => apiClient('/donors/me/profile'),
  getSettings: () => apiClient('/donors/me/settings'),
  updateSettings: (data) => apiClient('/donors/me/settings', { method: 'PUT', body: JSON.stringify(data) }),
  updateProfile: (data) => apiClient('/donors/me/profile', { method: 'PUT', body: JSON.stringify(data) }),
  updateLocation: (latitude, longitude) => apiClient('/donors/me/location', { method: 'PUT', body: JSON.stringify({ latitude, longitude }) }),
  updateAvailability: (available) => apiClient('/donors/me/availability', { method: 'PUT', body: JSON.stringify({ available }) }),
  updateAlertRadius: (radiusKm) => apiClient('/donors/me/alert-radius', { method: 'PUT', body: JSON.stringify({ radiusKm }) }),
  updateLastDonation: (lastDonationDate) => apiClient('/donors/me/last-donation', { method: 'PUT', body: JSON.stringify({ lastDonationDate }) }),
  updateHealthDeclaration: (accepted) => apiClient('/donors/me/health-declaration', { method: 'PUT', body: JSON.stringify({ accepted }) }),
  getNearbyRequests: () => apiClient('/requests/nearby'),
  getMyResponses: () => apiClient('/donors/me/responses'),
  getDonations: () => apiClient('/donors/me/donations'),
  changePassword: (currentPassword, newPassword) => apiClient('/donors/me/password/change', { method: 'POST', body: JSON.stringify({ currentPassword, newPassword }) }),
  exportData: () => apiClient('/donors/me/export'),
  deleteAccount: (password) => apiClient('/donors/me', { method: 'DELETE', body: JSON.stringify({ password }) }),
};

export const hospitals = {
  nearby: (lat, lng, radiusKm) =>
  apiClient(`/hospitals/nearby?lat=${encodeURIComponent(lat)}&lng=${encodeURIComponent(lng)}&radiusKm=${encodeURIComponent(radiusKm)}`),
  getMe: () => apiClient('/hospitals/me'),
  updateProfile: (data) => apiClient('/hospitals/me/profile', { method: 'PUT', body: JSON.stringify(data) }),
  getStaff: () => apiClient('/hospitals/me/staff'),
  addStaff: (data) => apiClient('/hospitals/me/staff', { method: 'POST', body: JSON.stringify(data) }),
  updateStaffMember: (id, data) => apiClient(`/hospitals/me/staff/${id}`, { method: 'PUT', body: JSON.stringify(data) }),
  deleteStaffMember: (id) => apiClient(`/hospitals/me/staff/${id}`, { method: 'DELETE' }),
  updateStaff: (data) => apiClient('/hospitals/me/staff', { method: 'PUT', body: JSON.stringify(data) }),
  getSettings: () => apiClient('/hospitals/me/settings'),
  updateSettings: (data) => apiClient('/hospitals/me/settings', { method: 'PUT', body: JSON.stringify(data) }),
};

export const requests = {
  create: (data) => apiClient('/requests', { method: 'POST', body: JSON.stringify(data) }),
  getMine: () => apiClient('/requests/mine'),
  mine: () => apiClient('/requests/mine'),
  getTracker: (id) => apiClient(`/requests/${id}`),
  nearby: () => apiClient('/requests/nearby'),
  accept: (id) => apiClient(`/requests/${id}/accept`, { method: 'POST' }),
  decline: (id) => apiClient(`/requests/${id}/decline`, { method: 'POST' }),
  withdraw: (id) => apiClient(`/requests/${id}/withdraw`, { method: 'POST' }),
  getContact: (id) => apiClient(`/requests/${id}/contact`),
  cancel: (id) => apiClient(`/requests/${id}/cancel`, { method: 'PATCH' }),
  confirmDonation: (requestId, responseId) => apiClient(`/requests/${requestId}/responses/${responseId}/confirm-donation`, { method: 'POST' }),
  markNoShow: (requestId, responseId) => apiClient(`/requests/${requestId}/responses/${responseId}/no-show`, { method: 'POST' }),
};

export const admin = {
  getStats: () => apiClient('/admin/stats'),
  getProfile: () => apiClient('/admin/profile'),
  getHospitals: (params) => {
    if (typeof params === 'string' || !params) {
      return apiClient(`/admin/hospitals?status=${params || 'ALL'}`);
    }
    const searchParams = new URLSearchParams();
    if (params.status) searchParams.set('status', params.status);
    if (params.city) searchParams.set('city', params.city);
    if (params.search) searchParams.set('search', params.search);
    if (params.page !== undefined) searchParams.set('page', params.page);
    if (params.size !== undefined) searchParams.set('size', params.size);
    return apiClient(`/admin/hospitals?${searchParams.toString()}`);
  },
  getHospital: (id) => apiClient(`/admin/hospitals/${id}`),
  verifyHospital: (id) => apiClient(`/admin/hospitals/${id}/verify`, { method: 'POST' }),
  rejectHospital: (id, reason) => apiClient(`/admin/hospitals/${id}/reject`, 
    { method: 'POST', body: JSON.stringify({ reason }) }),
  suspendHospital: (id, reason) => apiClient(`/admin/hospitals/${id}/suspend`,
    { method: 'POST', body: JSON.stringify({ reason }) }),
  reactivateHospital: (id) => apiClient(`/admin/hospitals/${id}/reactivate`, { method: 'POST' }),
  updateHospitalNotes: (id, notes) => apiClient(`/admin/hospitals/${id}/notes`,
    { method: 'PUT', body: JSON.stringify({ notes }) }),

  getDonors: (params = {}) => {
    const searchParams = new URLSearchParams();
    if (params.bloodGroup) searchParams.set('bloodGroup', params.bloodGroup);
    if (params.city) searchParams.set('city', params.city);
    if (params.status) searchParams.set('status', params.status);
    if (params.search) searchParams.set('search', params.search);
    if (params.page !== undefined) searchParams.set('page', params.page);
    if (params.size !== undefined) searchParams.set('size', params.size);
    return apiClient(`/admin/donors?${searchParams.toString()}`);
  },
  getDonor: (id) => apiClient(`/admin/donors/${id}`),
  revealDonor: (id, reason) => apiClient(`/admin/donors/${id}/reveal`,
    { method: 'POST', body: JSON.stringify({ reason }) }),
  suspendDonor: (id, reason) => apiClient(`/admin/donors/${id}/suspend`,
    { method: 'POST', body: JSON.stringify({ reason }) }),
  reactivateDonor: (id) => apiClient(`/admin/donors/${id}/reactivate`, { method: 'POST' }),
  updateDonorNotes: (id, notes) => apiClient(`/admin/donors/${id}/notes`,
    { method: 'PUT', body: JSON.stringify({ notes }) }),

  getRequests: (params = {}) => {
    const searchParams = new URLSearchParams();
    if (params.status) searchParams.set('status', params.status);
    if (params.urgency) searchParams.set('urgency', params.urgency);
    if (params.bloodGroup) searchParams.set('bloodGroup', params.bloodGroup);
    if (params.hospitalId) searchParams.set('hospitalId', params.hospitalId);
    if (params.page !== undefined) searchParams.set('page', params.page);
    if (params.size !== undefined) searchParams.set('size', params.size);
    return apiClient(`/admin/requests?${searchParams.toString()}`);
  },
  getRequest: (id) => apiClient(`/admin/requests/${id}`),
  cancelRequest: (id, reason) => apiClient(`/admin/requests/${id}/cancel`,
    { method: 'POST', body: JSON.stringify({ reason }) }),

  getAuditLogs: () => apiClient('/admin/audit'),
  stepUp: (password) => apiClient('/admin/step-up', { method: 'POST', body: JSON.stringify({ password }) }),
  getStepUpStatus: () => apiClient('/admin/step-up/status'),
  get2faStatus: () => apiClient('/admin/2fa/status'),
  begin2faSetup: () => apiClient('/admin/2fa/setup', { method: 'POST' }),
  confirm2faSetup: (code) => apiClient('/admin/2fa/confirm', { method: 'POST', body: JSON.stringify({ code }) }),
  regenerateRecoveryCodes: (code) =>
    apiClient('/admin/2fa/recovery-codes/regenerate', { method: 'POST', body: JSON.stringify({ code }) }),
  disable2fa: (payload) => apiClient('/admin/2fa/disable', { method: 'POST', body: JSON.stringify(payload) }),
  changePassword: (currentPassword, newPassword) => apiClient('/admin/password/change',
    { method: 'POST', body: JSON.stringify({ currentPassword, newPassword }) }),

  // CSV Import
  getImportTemplate: (type) =>
    apiClient(`/admin/import/${type}/template`, { responseType: 'text' }),
  previewImport: (type, csvContent) =>
    apiClient(`/admin/import/${type}/preview`, {
      method: 'POST',
      body: csvContent,
      headers: { 'Content-Type': 'text/plain' }
    }),
  commitImport: (jobId, options) =>
    apiClient(`/admin/import/${jobId}/commit`, {
      method: 'POST',
      body: JSON.stringify(options || {})
    }),
  cancelImport: (jobId) =>
    apiClient(`/admin/import/${jobId}/cancel`, { method: 'POST' }),

  // CSV Export (fixed - uses fetch with auth headers instead of window.open)
  exportCsv: async (type) => {
    const url = `${import.meta.env.VITE_API_URL || '/api/v1'}/admin/export/${type}`;
    const token = localStorage.getItem('accessToken');
    const res = await fetch(url, {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    });
    if (!res.ok) {
      let errorBody = null;
      try {
        errorBody = await res.json();
      } catch {}
      throw mapError(res, null, 'GET', url, errorBody);
    }
    const blob = await res.blob();
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `admin-${type}-${new Date().toISOString().slice(0, 10)}.csv`;
    document.body.appendChild(a);
    a.click();
    URL.revokeObjectURL(a.href);
    a.remove();
  },

  // Email budget and management
  getEmailBudget: () => apiClient('/admin/email/budget'),
  getEmailHealth: () => apiClient('/admin/email/health'),
  getEmailOutbox: (params) => {
    const sp = new URLSearchParams();
    if (params?.status && params.status !== 'ALL') sp.set('status', params.status);
    if (params?.type && params.type !== 'ALL') sp.set('type', params.type);
    if (params?.search) sp.set('search', params.search);
    if (params?.page != null) sp.set('page', params.page);
    if (params?.size != null) sp.set('size', params.size);
    const qs = sp.toString();
    return apiClient(`/admin/email/outbox${qs ? `?${qs}` : ''}`);
  },
  retryEmailOutbox: (id) => apiClient(`/admin/email/${id}/retry`, { method: 'POST' }),
  requeueEmailOutbox: (id) => apiClient(`/admin/email/${id}/requeue`, { method: 'POST' }),
  previewEmail: (type) => apiClient(`/admin/email/preview/${type}`),
  sendTestEmail: (to) => apiClient('/admin/email/test', {
    method: 'POST',
    body: JSON.stringify({ to: to ? to.trim() : '' })
  }),
  getPasswordResetAudits: () => apiClient('/admin/email/password-reset-audits'),

  // Chat / Jaanu
  chatUnanswered: (page = 0, size = 20) =>
    apiClient(`/admin/chat/unanswered?page=${page}&size=${size}`),
  chatResolve: (id) =>
    apiClient(`/admin/chat/unanswered/${id}/resolve`, { method: 'POST' }),
  chatStats: () => apiClient('/admin/chat/stats'),
  chatHealth: () => apiClient('/admin/chat/health'),


  // AI Monitoring and Control
  getAiStatus: () => apiClient('/admin/ai/status'),
  getAiUsageToday: () => apiClient('/admin/ai/usage/today'),
  getAiUsageHistory: (days = 30) => apiClient(`/admin/ai/usage/history?days=${days}`),
  updateAiSettings: (settings) => apiClient('/admin/ai/settings', { 
    method: 'PUT', 
    body: JSON.stringify(settings) 
  }),
  resetAiQuota: () => apiClient('/admin/ai/usage/reset', { method: 'POST' }),};

export const chat = {
  send: (message) =>
    apiClient('/chat', { method: 'POST', body: JSON.stringify({ message }) }),
  feedback: (messageId, helpful, comment) =>
    apiClient('/chat/feedback', { method: 'POST', body: JSON.stringify({ messageId, helpful, comment }) }),
  getFaq: () => apiClient('/faq'),
};

export const geo = {
  reverseGeocode: (lat, lng) => apiClient(`/geo/reverse?lat=${lat}&lon=${lng}`),
  search: (q) => apiClient(`/geo/search?q=${encodeURIComponent(q)}`),
};
