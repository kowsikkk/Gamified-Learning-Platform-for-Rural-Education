import api from './api';

const qs = (studentId) => (studentId ? `?studentId=${encodeURIComponent(studentId)}` : '');

export const getChildren      = () => api.get('/parent/children');
export const getChild         = (studentId) => api.get(`/parent/child${qs(studentId)}`);
export const getChildProgress = (studentId) => api.get(`/parent/child/progress${qs(studentId)}`);
export const getChildXp       = (studentId) => api.get(`/parent/child/xp${qs(studentId)}`);
export const getChildBadges   = (studentId) => api.get(`/parent/child/badges${qs(studentId)}`);
export const getChildMastery  = (studentId) => api.get(`/parent/child/mastery${qs(studentId)}`);
