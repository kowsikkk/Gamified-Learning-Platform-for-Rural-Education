import api from './api';

export const getTeacherAnalytics = () => api.get('/teacher/analytics');
export const getParentAnalytics = (studentId) =>
  api.get(`/parent/analytics${studentId ? `?studentId=${encodeURIComponent(studentId)}` : ''}`);
export const getAdminAnalytics = () => api.get('/admin/analytics');
export const verifyCertificate = (code) => api.get(`/api/public/verify-certificate/${encodeURIComponent(code)}`);
