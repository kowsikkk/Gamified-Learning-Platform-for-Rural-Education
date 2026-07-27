import api from './api';

export const getChild = () => api.get('/parent/child');
export const getChildProgress = () => api.get('/parent/child/progress');
export const getChildXp = () => api.get('/parent/child/xp');
export const getChildBadges = () => api.get('/parent/child/badges');
