import React, { createContext, useContext, useState, useEffect, useCallback, useRef } from 'react';
import { backendReadiness, READINESS_STATUS } from '../utils/backendReadiness';

const BackendReadinessContext = createContext({
  status: READINESS_STATUS.IDLE,
  attempt: 0,
  lastReadyAt: null,
  lastCheckedAt: null,
  lastError: null,
  isOnline: true,
  isReady: false,
  isWaking: false,
  isDatabaseInitializing: false,
  isUnavailable: false,
  isBackendBusy: false,
  retryConnection: () => Promise.resolve(),
  ensureReady: () => Promise.resolve(),
  triggerRecheck: () => Promise.resolve()
});

const ACTIVITY_THROTTLE_MS = 10000;

export const BackendReadinessProvider = ({ children }) => {
  const [state, setState] = useState(() => backendReadiness.getState());
  const lastActivityCheckRef = useRef(0);

  useEffect(() => {
    const unsubscribe = backendReadiness.subscribe((next) => {
      setState(next);
    });

    if (typeof navigator === 'undefined' || navigator.onLine !== false) {
      backendReadiness.startWarmup();
    } else {
      backendReadiness.handleOffline();
    }

    const onOnline = () => backendReadiness.handleOnline();
    const onOffline = () => backendReadiness.handleOffline();
    const onBackendUnavailable = () => backendReadiness.markUnavailableAndRecheck();

    const onUserActivity = () => {
      if (typeof document !== 'undefined' && document.hidden) return;
      const now = Date.now();
      if (now - lastActivityCheckRef.current < ACTIVITY_THROTTLE_MS) return;
      lastActivityCheckRef.current = now;
      backendReadiness.recheckIfStale();
    };

    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    window.addEventListener('backend-unavailable', onBackendUnavailable);
    window.addEventListener('pointerdown', onUserActivity, { passive: true });
    window.addEventListener('keydown', onUserActivity, { passive: true });
    window.addEventListener('submit', onUserActivity, { passive: true });

    return () => {
      unsubscribe();
      backendReadiness.cancel();
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      window.removeEventListener('backend-unavailable', onBackendUnavailable);
      window.removeEventListener('pointerdown', onUserActivity);
      window.removeEventListener('keydown', onUserActivity);
      window.removeEventListener('submit', onUserActivity);
    };
  }, []);

  const retryConnection = useCallback(() => backendReadiness.retryNow(), []);
  const ensureReady = useCallback(() => backendReadiness.recheckIfStale(), []);
  const triggerRecheck = useCallback(() => backendReadiness.markUnavailableAndRecheck(), []);

  const isOnline = state.status !== READINESS_STATUS.OFFLINE;
  const isReady = state.status === READINESS_STATUS.READY;
  const isWaking = state.status === READINESS_STATUS.WAKING;
  const isDatabaseInitializing = state.status === READINESS_STATUS.DATABASE_INITIALIZING;
  const isUnavailable = state.status === READINESS_STATUS.UNAVAILABLE;
  const isBackendBusy = isWaking || isDatabaseInitializing || isUnavailable;

  return (
    <BackendReadinessContext.Provider
      value={{
        ...state,
        isOnline,
        isReady,
        isWaking,
        isDatabaseInitializing,
        isUnavailable,
        isBackendBusy,
        retryConnection,
        ensureReady,
        triggerRecheck
      }}
    >
      {children}
    </BackendReadinessContext.Provider>
  );
};

export const useBackendReadiness = () => useContext(BackendReadinessContext);
