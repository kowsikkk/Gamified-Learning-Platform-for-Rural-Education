import api from './api';

export const getProfile = () => api.get('/student/profile');
export const getCourses = () => api.get('/student/courses');
export const getLessons = (courseId) => api.get(`/student/lessons/${courseId}`);
export const getQuiz = (lessonId) => api.get(`/student/quiz/${lessonId}`);
export const submitQuiz = (data) => api.post('/student/quiz/submit', data);
export const getProgress = () => api.get('/student/progress');
export const getBadges = () => api.get('/student/badges');
export const getLeaderboard = () => api.get('/leaderboard');
export const getLeaderboardPaged = (page = 0, size = 20) => api.get(`/leaderboard/paged?page=${page}&size=${size}`);

// Feature 1 & 16: Offline Learning & Sync
export const downloadLesson = (lessonId) => api.get(`/student/downloadLesson/${lessonId}`);
export const syncProgress = (data) => api.post('/student/syncProgress', data);
export const syncRewards = (data) => api.post('/student/syncRewards', data);

// Feature 2: Achievements
export const getAchievements = () => api.get('/student/achievements');

// Feature 3: Daily Streak
export const getStreak = () => api.get('/student/streak');
export const claimStreakBonus = () => api.post('/student/streak/claim');

// Feature 4: Daily Missions
export const getDailyMissions = () => api.get('/student/missions/daily');
export const claimDailyMission = (id) => api.post(`/student/missions/${id}/claim`);

// Feature 5: Weekly Challenges
export const getWeeklyChallenges = () => api.get('/student/challenges/weekly');
export const claimWeeklyChallenge = (id) => api.post(`/student/challenges/${id}/claim`);

// Feature 6 & 7: Reward Shop & Avatars
export const getShopItems = () => api.get('/student/shop/items');
export const buyShopItem = (itemId) => api.post(`/student/shop/buy/${itemId}`);
export const equipShopItem = (itemId, category) => api.post('/student/shop/equip', { itemId, category });

// Feature 8: Certificates
export const getCertificate = (courseId) => api.get(`/student/certificate/${courseId}`);
export const downloadCertificatePdf = (courseId) => api.get(`/student/certificate/download/${courseId}`, { responseType: 'blob' });
export const downloadCertificatePdfUrl = (courseId) => `/student/certificate/download/${courseId}`;
export const getCertificates = () => api.get('/student/certificates');

// Feature 17 & 18: Game & Learning History
export const getGameHistory = () => api.get('/student/game-history');
export const getGameStats = () => api.get('/student/game-stats');
export const getLearningHistory = () => api.get('/student/learning-history');

// Real Student Analytics & Adaptive Learning Engine
export const getStudentAnalytics = () => api.get('/student/analytics');
export const getAdaptiveOverview = () => api.get('/student/adaptive/overview');
export const getAdaptiveForLesson = (lessonId) => api.get(`/student/adaptive/${lessonId}`);
