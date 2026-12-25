import axios from 'axios';

// Use explicit env var when configured; otherwise use same-origin relative URLs
// (works seamlessly with CRA dev proxy AND Nginx reverse proxy in Docker).
const BASE_URL = process.env.REACT_APP_API_BASE_URL || '';

// Timeout set to 90s to accommodate Render Free cold starts without auto-retrying non-idempotent requests.
const api = axios.create({
  baseURL: BASE_URL,
  timeout: 90000
});

const AUTH_KEYS = [
  'token',
  'role',
  'name',
  'userEmail',
  'userAvatar',
  'userProfileFrame',
  'userTheme',
  'userXp',
  'userCoins',
  'userLevel'
];

export const clearAuthSession = () => {
  AUTH_KEYS.forEach((k) => localStorage.removeItem(k));
};

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (res) => res,
  (err) => {
    if (err.response?.status === 401) {
      // Preserve language/theme/sound preferences and IndexedDB offline sync queue on token expiration.
      clearAuthSession();
      window.dispatchEvent(new Event('auth-expired'));
      if (window.location.pathname !== '/login') {
        window.location.href = '/login?expired=1';
      }
    }
    return Promise.reject(err);
  }
);

export default api;
