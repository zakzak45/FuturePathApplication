import axios from 'axios';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

export const studentAPI = {
  getById: (id) => api.get(`/students/${id}`),
};

export const authAPI = {
  login: (credentials) => api.post('/auth/login', credentials),
  register: (profile) => api.post('/auth/register', profile),
};

export const applicationRequestAPI = {
  getAll: () => api.get('/application-requests'),
  getByStudentId: (studentId) => api.get(`/application-requests/student/${studentId}`),
  create: (data) => api.post('/application-requests', data),
  updateStatus: (id, status, adminNotes) => api.patch(`/application-requests/${id}/status`, null, {
    params: { status, adminNotes },
  }),
  assignAdmin: (id, adminName) => api.patch(`/application-requests/${id}/assign-admin`, { adminName }),
  updatePayment: (id, received) => api.patch(`/application-requests/${id}/payment`, null, {
    params: { received },
  }),
  updateDocuments: (id, uploaded) => api.patch(`/application-requests/${id}/documents`, null, {
    params: { uploaded },
  }),
};

export const institutionAPI = {
  getByType: (type) => api.get(`/institutions/type/${type}`),
};

export default api;
