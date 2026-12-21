import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
});

api.interceptors.request.use((config) => {
  const accessToken = sessionStorage.getItem('authToken');
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }
  return config;
});

api.interceptors.response.use(undefined, (error) => {
  if (error.response?.status === 401 && sessionStorage.getItem('authToken')) {
    sessionStorage.removeItem('authToken');
    localStorage.removeItem('user');
    window.location.assign('/login');
  }
  return Promise.reject(error);
});

export const studentAPI = {
  getById: (id) => api.get(`/students/${id}`),
};

export const authAPI = {
  login: (credentials) => api.post('/auth/login', credentials),
  adminLogin: (credentials) => api.post('/auth/admin/login', credentials),
  register: (profile) => api.post('/auth/register', profile),
  forgotPassword: (email) => api.post('/auth/forgot-password', { email }),
  resetPassword: (token, newPassword) => api.post('/auth/reset-password', { token, newPassword }),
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
  create: (data) => api.post('/institutions', data),
  update: (id, data) => api.put(`/institutions/${id}`, data),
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

export const bursaryAPI = {
  getAll: () => api.get('/bursaries'),
  create: (data) => api.post('/bursaries', data),
  delete: (id) => api.delete(`/bursaries/${id}`),
};

export default api;
