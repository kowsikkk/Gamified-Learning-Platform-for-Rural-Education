import api from './api';

const adminService = {
  getDashboard:     () => api.get('/admin/dashboard'),

  getStudents:      () => api.get('/admin/students'),
  getStudent:       (id) => api.get(`/admin/students/${id}`),
  updateStudent:    (id, data) => api.put(`/admin/students/${id}`, data),
  deleteStudent:    (id) => api.delete(`/admin/students/${id}`),

  getTeachers:      () => api.get('/admin/teachers'),
  createTeacher:    (data) => api.post('/admin/teacher', data),
  updateTeacher:    (id, data) => api.put(`/admin/teacher/${id}`, data),
  deleteTeacher:    (id) => api.delete(`/admin/teacher/${id}`),

  getParents:       () => api.get('/admin/parents'),

  getCourses:       () => api.get('/admin/courses'),
  deleteCourse:     (id) => api.delete(`/admin/courses/${id}`),

  getLessons:       () => api.get('/admin/lessons'),
  deleteLesson:     (id) => api.delete(`/admin/lessons/${id}`),

  getQuizzes:       () => api.get('/admin/quizzes'),
  deleteQuiz:       (id) => api.delete(`/admin/quizzes/${id}`),

  getBadges:        () => api.get('/admin/badges'),
  createBadge:      (data) => api.post('/admin/badges', data),
  updateBadge:      (id, data) => api.put(`/admin/badges/${id}`, data),
  deleteBadge:      (id) => api.delete(`/admin/badges/${id}`),

  getVillageReport: () => api.get('/admin/reports/villages'),
  getCourseReport:  () => api.get('/admin/reports/courses'),
};

export default adminService;
