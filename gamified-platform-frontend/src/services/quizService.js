import api from './api';

export const submitQuizAnswer = (quizId, answer) =>
  api.post(`/student/quiz/${quizId}/submit`, { answer });

export const completeLesson = (lessonId) =>
  api.post(`/student/lesson/${lessonId}/complete`);
