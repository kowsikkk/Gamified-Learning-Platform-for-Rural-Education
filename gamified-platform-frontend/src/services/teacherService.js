import api from './api';

export const createCourse = (data) => api.post('/teacher/course', data);
export const getCourses = () => api.get('/teacher/courses');
export const updateCourse = (id, data) => api.put(`/teacher/course/${id}`, data);
export const deleteCourse = (id) => api.delete(`/teacher/course/${id}`);
export const createLesson = (data) => api.post('/teacher/lesson', data);
export const createQuiz = (data) => api.post('/teacher/quiz', data);
export const getStudents = () => api.get('/teacher/students');
export const getStudentProgress = (id) => api.get(`/teacher/student/${id}/progress`);
export const getStudentAdaptive = (id) => api.get(`/teacher/student/${id}/adaptive`);
export const getStudentClusters = (k = 3) => api.get(`/teacher/analytics/clusters?k=${encodeURIComponent(k)}`);
