import api from './api';

// Feature 1: AI Doubt Assistant
export const askAIChat = (data) => api.post('/api/ai/chat', data);
export const getChatHistory = (lessonId) => api.get(`/api/ai/chat/history/${lessonId}`);
export const getStudentChatHistory = (studentId) => api.get(`/api/ai/chat/history/student/${studentId}`);

// Feature 2: AI Personalized Learning Recommendations
export const getStudentRecommendations = () => api.get('/api/recommendation/student');
export const getRecommendationsByStudentId = (studentId) => api.get(`/api/recommendation/student/${studentId}`);

// Feature 3: AI Quiz Generator
export const generateAIQuestions = (data) => api.post('/api/ai/question-generator', data);
export const approveAIQuestions = (data) => api.post('/api/ai/question-generator/approve', data);

// Feature 4: AI Story Mode
export const generateAIStory = (data) => api.post('/api/ai/story', data);

// Safe AI status inspection (never exposes API keys)
export const getAiStatus = () => api.get('/api/ai/status');
