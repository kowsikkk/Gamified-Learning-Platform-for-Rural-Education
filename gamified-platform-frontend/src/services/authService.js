import api from './api';

export const login = (email, password, role) =>
  api.post('/login', { email, password, role });

export const registerStudent = (data) =>
  api.post('/student/register', data);
