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
  updateDocuments: (id, uploaded) => api.patch(`/application-requests/${id}/documents`, null, {
    params: { uploaded },
  }),
};

export const institutionAPI = {
  getAll: () => api.get('/institutions'),
  getDirectory: (params) => api.get('/institutions/directory', { params }),
  getNsfas: () => api.get('/institutions/nsfas'),
};

export const adminInstitutionAPI = {
  getCycles: (archived = false) => api.get('/admin/application-cycles', { params: { archived } }),
  createInstitution: (data) => api.post('/admin/institutions', data),
  updateInstitution: (id, data) => api.put(`/admin/institutions/${id}`, data),
  getInstitutionHistory: (id) => api.get(`/admin/institutions/${id}/history`),
  createCycle: (data) => api.post('/admin/application-cycles', data),
  updateCycle: (id, data) => api.put(`/admin/application-cycles/${id}`, data),
  archiveCycle: (id) => api.delete(`/admin/application-cycles/${id}`),
  getCycleHistory: (id) => api.get(`/admin/application-cycles/${id}/history`),
};

export const adminStudentAPI = {
  getAll: () => api.get('/admin/students'),
  delete: (id) => api.delete(`/admin/students/${id}`),
};

export default api;
