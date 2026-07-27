import api from './api';

export const getProfile = () => api.get('/student/profile');
export const getCourses = () => api.get('/student/courses');
export const getLessons = (courseId) => api.get(`/student/lessons/${courseId}`);
export const getQuiz = (lessonId) => api.get(`/student/quiz/${lessonId}`);
export const submitQuiz = (data) => api.post('/student/quiz/submit', data);
export const getProgress = () => api.get('/student/progress');
export const getBadges = () => api.get('/student/badges');
export const getLeaderboard = () => api.get('/leaderboard');
