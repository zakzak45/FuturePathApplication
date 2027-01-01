import axios from 'axios';
import { clearSession, getStoredUser, isSessionExpired } from '../utils/auth';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  timeout: 20000,
});

api.interceptors.request.use((config) => {
  const accessToken = sessionStorage.getItem('authToken');
  if (accessToken) {
    const user = getStoredUser();
    if (user && isSessionExpired(user)) {
      clearSession();
      if (!window.location.pathname.startsWith('/login')) {
        window.location.assign('/login');
      }
      return Promise.reject(Object.assign(
        new Error('Your session has expired. Please sign in again.'),
        { code: 'SESSION_EXPIRED' },
      ));
    }
    config.headers.Authorization = `Bearer ${accessToken}`;
  }
  return config;
});

api.interceptors.response.use(undefined, (error) => {
  const url = error.config?.url || '';
  const isAuthAttempt = url.includes('/auth/login')
    || url.includes('/auth/admin/login')
    || url.includes('/auth/register')
    || url.includes('/auth/forgot-password')
    || url.includes('/auth/reset-password')
    || url.includes('/auth/verify-email')
    || url.includes('/auth/resend-verification');
  if (error.response?.status === 401 && !isAuthAttempt && sessionStorage.getItem('authToken')) {
    clearSession();
    if (!window.location.pathname.startsWith('/login')) {
      window.location.assign('/login');
    }
  }
  return Promise.reject(error);
});

export const studentAPI = {
  getById: (id) => api.get(`/students/${id}`),
  update: (id, data) => api.put(`/students/${id}`, data),
};

export const authAPI = {
  login: (credentials) => api.post('/auth/login', credentials),
  adminLogin: (credentials) => api.post('/auth/admin/login', credentials),
  register: (profile) => api.post('/auth/register', profile),
  forgotPassword: (email) => api.post('/auth/forgot-password', { email }),
  resetPassword: (token, newPassword) => api.post('/auth/reset-password', { token, newPassword }),
  verifyEmail: (token) => api.post('/auth/verify-email', { token }),
  resendVerification: (email) => api.post('/auth/resend-verification', { email }),
  logout: () => api.post('/auth/logout'),
  twoFactorStatus: () => api.get('/auth/2fa/status'),
  setupTwoFactor: () => api.post('/auth/2fa/setup'),
  verifyTwoFactor: (code) => api.post('/auth/2fa/verify', { code }),
  disableTwoFactor: (code) => api.post('/auth/2fa/disable', { code }),
};

export const studentDocumentAPI = {
  getAll: () => api.get('/student-documents'),
  getByStudentId: (studentId) => api.get(`/students/${studentId}/documents`),
  upload: (studentId, formData) => api.post(`/students/${studentId}/documents`, formData),
  download: (documentId) => api.get(`/student-documents/${documentId}/download`, {
    responseType: 'blob',
  }),
};

export const applicationRequestAPI = {
  getAll: () => api.get('/application-requests'),
  getByStudentId: (studentId) => api.get(`/application-requests/student/${studentId}`),
  create: (data) => api.post('/application-requests', data),
  updateStatus: (id, status, adminNotes) => api.patch(`/application-requests/${id}/status`, null, {
    params: { status, adminNotes },
  }),
  sendStudentUpdate: (id, message) => api.patch(`/application-requests/${id}/message`, { message }),
  assignAdmin: (id, adminName) => api.patch(`/application-requests/${id}/assign-admin`, { adminName }),
  updatePayment: (id, received) => api.patch(`/application-requests/${id}/payment`, null, {
    params: { received },
  }),
  updateDocuments: (id, uploaded) => api.patch(`/application-requests/${id}/documents`, null, {
    params: { uploaded },
  }),
};

export const institutionAPI = {
  getAll: () => api.get('/institutions'),
  getByType: (type) => api.get(`/institutions/type/${type}`),
  getAvailable: (studentId) => api.get('/institutions/available', {
    params: studentId ? { studentId } : {},
  }),
  getUpcoming: (studentId) => api.get('/institutions/upcoming', {
    params: studentId ? { studentId } : {},
  }),
  getOpportunities: (params) => api.get('/institutions/opportunities', { params }),
  getApplications: (id) => api.get(`/institutions/${id}/applications`),
  create: (data) => api.post('/institutions', data),
  update: (id, data) => api.put(`/institutions/${id}`, data),
};

export const followAPI = {
  getAll: () => api.get('/me/follows'),
  follow: (data) => api.post('/me/follows', data),
  update: (institutionId, data) => api.put(`/me/follows/${institutionId}`, data),
  unfollow: (institutionId) => api.delete(`/me/follows/${institutionId}`),
  notifications: () => api.get('/me/notifications'),
};

export const unsubscribeAPI = {
  preview: (token) => api.get('/notifications/unsubscribe', { params: { token } }),
  confirm: (token) => api.post('/notifications/unsubscribe', { token }),
};

export const courseAPI = {
  getAll: () => api.get('/courses'),
  create: (data) => api.post('/courses', data),
  update: (id, data) => api.put(`/courses/${id}`, data),
  delete: (id) => api.delete(`/courses/${id}`),
};

export const paymentAPI = {
  createCheckout: (requestId) => api.post(`/payments/checkout/${requestId}`),
};

export const adminStudentAPI = {
  getAll: () => api.get('/admin/students'),
  delete: (id) => api.delete(`/admin/students/${id}`),
};

export const adminAdmissionsAPI = {
  getOpportunities: () => api.get('/admin/admissions/opportunities'),
  getHistory: (institutionId) => api.get('/admin/admissions/history', {
    params: institutionId ? { institutionId } : {},
  }),
  sync: (academicYear) => api.post('/admin/admissions/sync', null, {
    params: academicYear ? { academicYear } : {},
  }),
  import2027Calendar: (entries) => api.post('/admin/admissions/calendar/2027/import', entries),
  getCycles: (institutionId) => api.get('/admin/admissions/cycles', { params: { institutionId } }),
  createCycle: (institutionId, data) => api.post(`/admin/admissions/institutions/${institutionId}/cycles`, data),
  updateCycle: (id, data) => api.put(`/admin/admissions/cycles/${id}`, data),
  verifyCycle: (id, data) => api.post(`/admin/admissions/cycles/${id}/verify`, data || {}),
  correctCycle: (id, data) => api.post(`/admin/admissions/cycles/${id}/correct`, data),
  unverifyCycle: (id, reason) => api.post(`/admin/admissions/cycles/${id}/unverify`, { reason }),
  getCycleHistory: (id) => api.get(`/admin/admissions/cycles/${id}/history`),
  getVerificationLog: (institutionId) => api.get('/admin/admissions/verification-log', {
    params: institutionId ? { institutionId } : {},
  }),
  adminInstitutions: () => api.get('/admin/institutions'),
  importRegistry: () => api.post('/admin/institutions/import-registry'),
};

export const bursaryAPI = {
  getAll: () => api.get('/bursaries'),
  create: (data) => api.post('/bursaries', data),
  delete: (id) => api.delete(`/bursaries/${id}`),
};

export default api;
