import axios from 'axios';
import { classifyApiError, ERROR_TYPES } from '../utils/errorMessages';
import { API_BASE_URL } from '../utils/apiConfig';

// Use explicit env var when configured; otherwise use same-origin relative URLs
// (works seamlessly with CRA dev proxy AND Nginx reverse proxy in Docker).
const BASE_URL = API_BASE_URL;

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

const isLoginUrl = (url = '') => {
  const normalized = String(url).split('?')[0];
  return normalized === '/login' || normalized.endsWith('/login');
};

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (res) => res,
  (err) => {
    const loginRequest = isLoginUrl(err?.config?.url);
    const classified = classifyApiError(err, { isLoginRequest: loginRequest });
    err.classified = classified;

    // Never clear auth state on startup/502/503/504, timeout, network, or HTML startup responses.
    if (classified.isBackendUnavailable) {
      if (typeof navigator === 'undefined' || navigator.onLine !== false) {
        window.dispatchEvent(new CustomEvent('backend-unavailable', { detail: classified }));
      }
      return Promise.reject(err);
    }

    // Preserve invalid-credential login errors without resetting existing auth state or redirecting.
    if (classified.type === ERROR_TYPES.UNAUTHORIZED && !loginRequest) {
      const hasToken = Boolean(localStorage.getItem('token'));
      if (hasToken) {
        // Preserve language/theme/sound preferences and IndexedDB offline sync queue on token expiration.
        clearAuthSession();
        window.dispatchEvent(new Event('auth-expired'));
        if (window.location.pathname !== '/login') {
          window.location.href = '/login?expired=1';
        }
      }
    }

    return Promise.reject(err);
  }
);

export default api;
