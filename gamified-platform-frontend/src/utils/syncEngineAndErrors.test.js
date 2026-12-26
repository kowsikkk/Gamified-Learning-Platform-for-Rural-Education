import React from 'react';
import { render, screen, fireEvent, act } from '@testing-library/react';
import { classifyApiError, ERROR_TYPES } from './errorMessages';
import { setLanguage } from './i18n';
import BackendStatusBanner from '../components/BackendStatusBanner';
import { READINESS_STATUS, backendReadiness } from './backendReadiness';
import { syncEngine } from './syncEngine';

const mockUseBackendReadiness = jest.fn();
jest.mock('../context/BackendReadinessContext', () => ({
  useBackendReadiness: () => mockUseBackendReadiness()
}));

const mockApiPost = jest.fn();
jest.mock('../services/api', () => ({
  __esModule: true,
  default: { post: (...args) => mockApiPost(...args) }
}));

const mockGetSyncQueue = jest.fn();
const mockUpdateSyncItemStatus = jest.fn();
const mockRemoveSyncItems = jest.fn();
const mockCacheProfile = jest.fn();
jest.mock('./offlineStorage', () => ({
  offlineStorage: {
    getSyncQueue: (...args) => mockGetSyncQueue(...args),
    updateSyncItemStatus: (...args) => mockUpdateSyncItemStatus(...args),
    removeSyncItems: (...args) => mockRemoveSyncItems(...args),
    cacheProfile: (...args) => mockCacheProfile(...args)
  }
}));

beforeEach(() => {
  localStorage.clear();
  jest.clearAllMocks();
  setLanguage('en');
});

describe('classifyApiError', () => {
  test('distinguishes 502/503/504, timeout, network, invalid credentials, 401, 403, validation, and HTML', () => {
    expect(classifyApiError({ response: { status: 502, data: {} } }).type).toBe(ERROR_TYPES.BACKEND_STARTING);
    expect(classifyApiError({ response: { status: 503, data: {} } }).type).toBe(ERROR_TYPES.BACKEND_STARTING);
    expect(classifyApiError({ response: { status: 504, data: {} } }).type).toBe(ERROR_TYPES.BACKEND_STARTING);
    expect(classifyApiError({ code: 'ECONNABORTED', message: 'timeout' }).type).toBe(ERROR_TYPES.TIMEOUT);

    const networkErr = classifyApiError({ message: 'Network Error' });
    expect(networkErr.type).toBe(ERROR_TYPES.NETWORK);
    expect(networkErr.message.toLowerCase()).not.toContain('cors');

    expect(classifyApiError({ response: { status: 401, data: { message: 'Invalid password' } } }, { isLoginRequest: true }).type)
      .toBe(ERROR_TYPES.INVALID_CREDENTIALS);
    expect(classifyApiError({ response: { status: 401, data: {} } }, { isLoginRequest: false }).type)
      .toBe(ERROR_TYPES.UNAUTHORIZED);
    expect(classifyApiError({ response: { status: 403, data: {} } }).type).toBe(ERROR_TYPES.FORBIDDEN);
    expect(classifyApiError({ response: { status: 400, data: { message: 'Bad input' } } }).type).toBe(ERROR_TYPES.VALIDATION);
    expect(classifyApiError({ response: { status: 200, data: '<!DOCTYPE html><html><body>Starting</body></html>' } }).type)
      .toBe(ERROR_TYPES.HTML_RESPONSE);
  });
});

describe('BackendStatusBanner (EN & TA)', () => {
  test('renders startup banner with attempt count in English and Tamil', () => {
    mockUseBackendReadiness.mockReturnValue({
      status: READINESS_STATUS.WAKING,
      attempt: 3,
      retryConnection: jest.fn()
    });

    const { rerender } = render(<BackendStatusBanner />);
    expect(screen.getByText('Starting server. Please wait...')).toBeInTheDocument();
    expect(screen.getByText(/attempt 3/i)).toBeInTheDocument();

    act(() => {
      setLanguage('ta');
    });
    rerender(<BackendStatusBanner />);
    expect(screen.getByText(/சேவையகம் தொடங்கப்படுகிறது/i)).toBeInTheDocument();
    expect(screen.getByText(/முயற்சி 3/i)).toBeInTheDocument();
  });

  test('renders database connecting state and hides when ready', () => {
    mockUseBackendReadiness.mockReturnValue({
      status: READINESS_STATUS.DATABASE_INITIALIZING,
      attempt: 4,
      retryConnection: jest.fn()
    });
    const { rerender, container } = render(<BackendStatusBanner />);
    expect(screen.getByText('Server is running. Connecting to the database...')).toBeInTheDocument();

    mockUseBackendReadiness.mockReturnValue({
      status: READINESS_STATUS.READY,
      attempt: 4,
      retryConnection: jest.fn()
    });
    rerender(<BackendStatusBanner />);
    expect(container.firstChild).toBeNull();
  });

  test('renders unavailable state with working Retry Connection button', () => {
    const retryConnection = jest.fn();
    mockUseBackendReadiness.mockReturnValue({
      status: READINESS_STATUS.UNAVAILABLE,
      attempt: 20,
      retryConnection
    });
    render(<BackendStatusBanner />);
    expect(screen.getByText('Backend temporarily unavailable. Please try again.')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Retry Connection' }));
    expect(retryConnection).toHaveBeenCalledTimes(1);
  });
});

describe('syncEngine readiness gating, deduplication & account isolation', () => {
  test('blocks sync until backend readiness is READY', async () => {
    localStorage.setItem('token', 'tok');
    localStorage.setItem('role', 'STUDENT');
    localStorage.setItem('userEmail', 'student1@edu.in');
    backendReadiness.state.status = READINESS_STATUS.WAKING;

    const res = await syncEngine.syncNow(true);
    expect(res.status).toBe('backend_not_ready');
    expect(mockApiPost).not.toHaveBeenCalled();
  });

  test('prevents overlapping concurrent syncs during async queue loading', async () => {
    localStorage.setItem('token', 'tok');
    localStorage.setItem('role', 'STUDENT');
    localStorage.setItem('userEmail', 'student1@edu.in');
    backendReadiness.state.status = READINESS_STATUS.READY;

    let resolveQueue;
    mockGetSyncQueue.mockImplementation(
      () => new Promise((resolve) => { resolveQueue = resolve; })
    );
    mockApiPost.mockResolvedValue({
      data: {
        data: {
          itemStatuses: { 'sync-1': 'SYNCED' },
          student: { email: 'student1@edu.in', xp: 120 }
        }
      }
    });

    const p1 = syncEngine.syncNow(true);
    const p2 = syncEngine.syncNow(true);

    resolveQueue([
      { clientSyncId: 'sync-1', ownerEmail: 'student1@edu.in', lessonId: 10, answers: [{ questionId: 1, selectedAnswer: 'A' }] },
      { clientSyncId: 'sync-other', ownerEmail: 'other@edu.in', lessonId: 11, answers: [{ questionId: 2, selectedAnswer: 'B' }] }
    ]);

    const [r1, r2] = await Promise.all([p1, p2]);
    expect(r2.status).toBe('busy');
    expect(r1.synced).toBe(1);
    expect(mockApiPost).toHaveBeenCalledTimes(1);
    expect(mockApiPost.mock.calls[0][1].items.map((i) => i.clientSyncId)).toEqual(['sync-1']);
    expect(mockRemoveSyncItems).toHaveBeenCalledWith(['sync-1']);
  });

  test('retains queue items without burning retryCount on 401 auth expiration', async () => {
    localStorage.setItem('token', 'tok');
    localStorage.setItem('role', 'STUDENT');
    localStorage.setItem('userEmail', 'student1@edu.in');
    backendReadiness.state.status = READINESS_STATUS.READY;

    mockGetSyncQueue.mockResolvedValue([
      { clientSyncId: 'sync-401', ownerEmail: 'student1@edu.in', lessonId: 10, retryCount: 0, answers: [{ questionId: 1, selectedAnswer: 'A' }] }
    ]);
    mockApiPost.mockRejectedValue({ response: { status: 401 } });

    const res = await syncEngine.syncNow(true);
    expect(res.status).toBe('error');
    expect(mockRemoveSyncItems).not.toHaveBeenCalled();
    expect(mockUpdateSyncItemStatus).toHaveBeenCalledWith('sync-401', expect.objectContaining({
      lastStatus: 'AUTH_EXPIRED',
      nextRetryAt: 0
    }));
  });
});
