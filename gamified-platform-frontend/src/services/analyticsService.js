import api from './api';

export const getTeacherAnalytics = () => api.get('/teacher/analytics');
export const getParentAnalytics = () => api.get('/parent/analytics');
export const getAdminAnalytics = () => api.get('/admin/analytics');
export const verifyCertificate = (code) => api.get(`/api/public/verify-certificate/${code}`);
