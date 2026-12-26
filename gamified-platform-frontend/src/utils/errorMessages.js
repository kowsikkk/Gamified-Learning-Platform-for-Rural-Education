// Differentiated error classification for EduQuest API requests.
// Avoids labeling every network failure as a CORS issue and distinguishes
// startup/502/503/504 errors from genuine authentication or validation failures.

export const ERROR_TYPES = {
  OFFLINE: 'OFFLINE',
  BACKEND_STARTING: 'BACKEND_STARTING',
  TIMEOUT: 'TIMEOUT',
  NETWORK: 'NETWORK',
  INVALID_CREDENTIALS: 'INVALID_CREDENTIALS',
  UNAUTHORIZED: 'UNAUTHORIZED',
  FORBIDDEN: 'FORBIDDEN',
  VALIDATION: 'VALIDATION',
  HTML_RESPONSE: 'HTML_RESPONSE',
  SERVER_ERROR: 'SERVER_ERROR',
  UNKNOWN: 'UNKNOWN'
};

export const isHtmlResponseData = (data) =>
  typeof data === 'string' && /^\s*<!doctype\s+html|^\s*<html/i.test(data);

export const classifyApiError = (err, options = {}) => {
  const { isLoginRequest = false } = options;

  if (typeof navigator !== 'undefined' && navigator.onLine === false) {
    return {
      type: ERROR_TYPES.OFFLINE,
      status: null,
      isBackendUnavailable: true,
      message: 'You are offline. Showing locally saved learning content where available.'
    };
  }

  const status = err?.response?.status ?? null;
  const data = err?.response?.data;
  const serverMessage =
    data && typeof data === 'object' && typeof data.message === 'string'
      ? data.message
      : null;

  if (isHtmlResponseData(data)) {
    return {
      type: ERROR_TYPES.HTML_RESPONSE,
      status,
      isBackendUnavailable: true,
      message: 'Server is still starting up. Please wait a moment and try again.'
    };
  }

  if (status === 502 || status === 503 || status === 504) {
    return {
      type: ERROR_TYPES.BACKEND_STARTING,
      status,
      isBackendUnavailable: true,
      message:
        status === 503
          ? 'Server or database is temporarily unavailable. Please try again in a moment.'
          : 'Server is starting up or temporarily unreachable. Please wait and try again.'
    };
  }

  if (err?.code === 'ECONNABORTED' || err?.code === 'ETIMEDOUT' || /timeout/i.test(err?.message || '')) {
    return {
      type: ERROR_TYPES.TIMEOUT,
      status,
      isBackendUnavailable: true,
      message: 'The request timed out while waiting for the server. Please try again.'
    };
  }

  if (status === 401) {
    if (isLoginRequest) {
      return {
        type: ERROR_TYPES.INVALID_CREDENTIALS,
        status: 401,
        isBackendUnavailable: false,
        message: serverMessage || 'Invalid email, password, or role. Please check your credentials.'
      };
    }
    return {
      type: ERROR_TYPES.UNAUTHORIZED,
      status: 401,
      isBackendUnavailable: false,
      message: serverMessage || 'Your session has expired. Please log in again.'
    };
  }

  if (status === 403) {
    return {
      type: ERROR_TYPES.FORBIDDEN,
      status: 403,
      isBackendUnavailable: false,
      message: serverMessage || 'You do not have permission to perform this action.'
    };
  }

  if (status === 400 || status === 422) {
    return {
      type: ERROR_TYPES.VALIDATION,
      status,
      isBackendUnavailable: false,
      message: serverMessage || 'Please check the entered information and try again.'
    };
  }

  if (status && status >= 500) {
    return {
      type: ERROR_TYPES.SERVER_ERROR,
      status,
      isBackendUnavailable: false,
      message: serverMessage || 'An unexpected server error occurred. Please try again later.'
    };
  }

  if (!err?.response) {
    return {
      type: ERROR_TYPES.NETWORK,
      status: null,
      isBackendUnavailable: true,
      message: 'Unable to reach the server right now. Check your internet connection or wait while the server wakes up.'
    };
  }

  return {
    type: ERROR_TYPES.UNKNOWN,
    status,
    isBackendUnavailable: false,
    message: serverMessage || err?.message || 'Request failed. Please try again.'
  };
};

export const getFriendlyErrorMessage = (err, fallbackMessage = 'Request failed. Please try again.', options = {}) => {
  const classified = classifyApiError(err, options);
  if (classified.type === ERROR_TYPES.UNKNOWN && fallbackMessage) {
    return fallbackMessage;
  }
  return classified.message || fallbackMessage;
};

export const isBackendUnavailableError = (err) => classifyApiError(err).isBackendUnavailable;
