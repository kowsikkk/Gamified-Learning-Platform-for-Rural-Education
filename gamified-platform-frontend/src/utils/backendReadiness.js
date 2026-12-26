// Production-safe backend wake-up and database readiness manager for EduQuest.
// Uses a separate unauthenticated fetch client (no JWT headers, no custom headers, no-store).

import { getApiBaseUrl } from './apiConfig';

export const READINESS_CONFIG = {
  INITIAL_RETRY_DELAY_MS: 3000,
  BACKOFF_MULTIPLIER: 1.5,
  MAX_RETRY_DELAY_MS: 15000,
  PROBE_TIMEOUT_MS: 15000,
  MAX_STARTUP_WAIT_MS: 6 * 60 * 1000, // 6 minutes
  READINESS_FRESHNESS_MS: 4 * 60 * 1000 // 4 minutes
};

export const READINESS_STATUS = {
  IDLE: 'idle',
  OFFLINE: 'offline',
  WAKING: 'waking',
  DATABASE_INITIALIZING: 'database-initializing',
  READY: 'ready',
  UNAVAILABLE: 'unavailable'
};

export const computeRetryDelay = (attemptNumber, config = READINESS_CONFIG) => {
  const safeAttempt = Math.max(1, Number(attemptNumber) || 1);
  const raw = config.INITIAL_RETRY_DELAY_MS * Math.pow(config.BACKOFF_MULTIPLIER, safeAttempt - 1);
  return Math.min(config.MAX_RETRY_DELAY_MS, Math.round(raw));
};

const getBaseUrl = getApiBaseUrl;

const isJsonResponse = (response) => {
  const contentType = response?.headers?.get?.('content-type') || '';
  return contentType.toLowerCase().includes('application/json');
};

const parseStrictJson = async (response) => {
  if (!isJsonResponse(response)) {
    const err = new Error('INVALID_NON_JSON_RESPONSE');
    err.code = 'INVALID_NON_JSON_RESPONSE';
    throw err;
  }
  const text = await response.text();
  if (!text || /^\s*</.test(text)) {
    const err = new Error('INVALID_HTML_RESPONSE');
    err.code = 'INVALID_HTML_RESPONSE';
    throw err;
  }
  try {
    return JSON.parse(text);
  } catch {
    const err = new Error('INVALID_JSON_RESPONSE');
    err.code = 'INVALID_JSON_RESPONSE';
    throw err;
  }
};

export const isValidLivenessPayload = (data) =>
  Boolean(data && typeof data === 'object' && data.status === 'UP');

export const isValidReadinessPayload = (data) =>
  Boolean(
    data &&
    typeof data === 'object' &&
    data.status === 'UP' &&
    data.database === 'UP'
  );

const isDeviceOnline = () => {
  if (typeof navigator === 'undefined') return true;
  return navigator.onLine !== false;
};

export class BackendReadinessManager {
  constructor(options = {}) {
    this.config = { ...READINESS_CONFIG, ...(options.config || {}) };
    this.fetchImpl = options.fetchImpl || ((...args) => fetch(...args));
    this.now = options.now || (() => Date.now());
    this.setTimer = options.setTimer || ((fn, ms) => setTimeout(fn, ms));
    this.clearTimer = options.clearTimer || ((id) => clearTimeout(id));
    this.isOnlineFn = options.isOnline || isDeviceOnline;
    this.getBaseUrl = options.getBaseUrl || getBaseUrl;

    this.state = {
      status: this.isOnlineFn() ? READINESS_STATUS.IDLE : READINESS_STATUS.OFFLINE,
      attempt: 0,
      lastReadyAt: null,
      lastCheckedAt: null,
      lastError: null,
      phase: 'liveness' // 'liveness' | 'readiness'
    };

    this.listeners = new Set();
    this.inFlightPromise = null;
    this.activeAbortController = null;
    this.retryTimerId = null;
    this.cancelWaitResolver = null;
    this.cancelled = false;
    this.runId = 0;
    this.startupStartedAt = null;
    this.livenessConfirmed = false;
  }

  getState() {
    return { ...this.state };
  }

  subscribe(listener) {
    this.listeners.add(listener);
    listener(this.getState());
    return () => {
      this.listeners.delete(listener);
    };
  }

  _emit(patch) {
    this.state = { ...this.state, ...patch };
    const snapshot = this.getState();
    this.listeners.forEach((listener) => {
      try {
        listener(snapshot);
      } catch {
        // Ignore subscriber errors so readiness lifecycle remains stable.
      }
    });
  }

  isFresh() {
    if (this.state.status !== READINESS_STATUS.READY || !this.state.lastReadyAt) {
      return false;
    }
    return this.now() - this.state.lastReadyAt < this.config.READINESS_FRESHNESS_MS;
  }

  async _probeUrl(path, validator, parentSignal) {
    const controller = new AbortController();
    this.activeAbortController = controller;

    let timedOut = false;
    const timeoutId = this.setTimer(() => {
      timedOut = true;
      controller.abort();
    }, this.config.PROBE_TIMEOUT_MS);

    const onParentAbort = () => controller.abort();
    if (parentSignal) {
      if (parentSignal.aborted) {
        controller.abort();
      } else {
        parentSignal.addEventListener('abort', onParentAbort, { once: true });
      }
    }

    try {
      const url = `${this.getBaseUrl()}${path}`;
      const response = await this.fetchImpl(url, {
        method: 'GET',
        cache: 'no-store',
        credentials: 'omit',
        signal: controller.signal
      });

      const data = await parseStrictJson(response);

      if (!response.ok) {
        const err = new Error(`HTTP_${response.status}`);
        err.code = `HTTP_${response.status}`;
        err.httpStatus = response.status;
        err.payload = data;
        throw err;
      }

      if (!validator(data)) {
        const err = new Error('INVALID_HEALTH_PAYLOAD');
        err.code = 'INVALID_HEALTH_PAYLOAD';
        err.payload = data;
        throw err;
      }

      return data;
    } catch (err) {
      if (timedOut) {
        const timeoutErr = new Error('PROBE_TIMEOUT');
        timeoutErr.code = 'PROBE_TIMEOUT';
        throw timeoutErr;
      }
      throw err;
    } finally {
      this.clearTimer(timeoutId);
      if (parentSignal) {
        parentSignal.removeEventListener('abort', onParentAbort);
      }
      if (this.activeAbortController === controller) {
        this.activeAbortController = null;
      }
    }
  }

  _wait(delayMs) {
    return new Promise((resolve) => {
      let settled = false;
      const finish = () => {
        if (settled) return;
        settled = true;
        this.retryTimerId = null;
        if (this.cancelWaitResolver === finish) {
          this.cancelWaitResolver = null;
        }
        resolve();
      };
      this.cancelWaitResolver = finish;
      this.retryTimerId = this.setTimer(finish, delayMs);
    });
  }

  _isRunCancelled(runId) {
    return this.cancelled || runId !== this.runId;
  }

  startWarmup({ force = false } = {}) {
    if (!this.isOnlineFn()) {
      this.cancel();
      this._emit({ status: READINESS_STATUS.OFFLINE, lastError: null });
      return Promise.resolve(this.getState());
    }

    if (!force && this.isFresh()) {
      return Promise.resolve(this.getState());
    }

    if (this.inFlightPromise) {
      return this.inFlightPromise;
    }

    this.cancelled = false;
    this.runId += 1;
    const runId = this.runId;
    this.livenessConfirmed = false;
    this.startupStartedAt = this.now();

    const run = async () => {
      let attempt = 0;

      while (!this._isRunCancelled(runId)) {
        if (!this.isOnlineFn()) {
          this._emit({ status: READINESS_STATUS.OFFLINE, lastError: null });
          return this.getState();
        }

        attempt += 1;
        this._emit({
          status: this.livenessConfirmed
            ? READINESS_STATUS.DATABASE_INITIALIZING
            : READINESS_STATUS.WAKING,
          attempt,
          phase: this.livenessConfirmed ? 'readiness' : 'liveness',
          lastCheckedAt: this.now(),
          ...(attempt === 1 ? { lastError: null } : {})
        });

        try {
          if (!this.livenessConfirmed) {
            await this._probeUrl('/api/public/health', isValidLivenessPayload);
            if (this._isRunCancelled(runId)) return this.getState();
            this.livenessConfirmed = true;
            this._emit({
              status: READINESS_STATUS.DATABASE_INITIALIZING,
              attempt,
              phase: 'readiness',
              lastError: null
            });
          }

          await this._probeUrl('/api/public/health/ready', isValidReadinessPayload);
          if (this._isRunCancelled(runId)) return this.getState();

          const readyAt = this.now();
          this._emit({
            status: READINESS_STATUS.READY,
            attempt,
            lastReadyAt: readyAt,
            lastCheckedAt: readyAt,
            lastError: null,
            phase: 'ready'
          });
          return this.getState();
        } catch (err) {
          if (this._isRunCancelled(runId)) {
            return this.getState();
          }

          if (!this.isOnlineFn()) {
            this._emit({ status: READINESS_STATUS.OFFLINE, lastError: null });
            return this.getState();
          }

          // If liveness previously passed but readiness now hits 502/504/network/HTML, re-check liveness too.
          if (
            this.livenessConfirmed &&
            err.httpStatus !== 503
          ) {
            this.livenessConfirmed = false;
          }

          const elapsed = this.now() - this.startupStartedAt;
          if (elapsed >= this.config.MAX_STARTUP_WAIT_MS) {
            this._emit({
              status: READINESS_STATUS.UNAVAILABLE,
              attempt,
              lastCheckedAt: this.now(),
              lastError: err.code || err.message || 'BACKEND_UNAVAILABLE'
            });
            return this.getState();
          }

          const delayMs = computeRetryDelay(attempt, this.config);
          const remainingMs = this.config.MAX_STARTUP_WAIT_MS - elapsed;
          const waitMs = Math.max(0, Math.min(delayMs, remainingMs));

          this._emit({
            status: this.livenessConfirmed
              ? READINESS_STATUS.DATABASE_INITIALIZING
              : READINESS_STATUS.WAKING,
            attempt,
            lastCheckedAt: this.now(),
            lastError: err.code || err.message || 'PROBE_FAILED'
          });

          await this._wait(waitMs);
        }
      }

      return this.getState();
    };

    const promise = run().finally(() => {
      if (this.inFlightPromise === promise) {
        this.inFlightPromise = null;
      }
    });
    this.inFlightPromise = promise;
    return promise;
  }

  retryNow() {
    this.cancel();
    return this.startWarmup({ force: true });
  }

  recheckIfStale() {
    if (!this.isOnlineFn()) {
      if (this.state.status !== READINESS_STATUS.OFFLINE) {
        this._emit({ status: READINESS_STATUS.OFFLINE });
      }
      return Promise.resolve(this.getState());
    }
    if (this.inFlightPromise) {
      return this.inFlightPromise;
    }
    if (this.state.status === READINESS_STATUS.READY && this.isFresh()) {
      return Promise.resolve(this.getState());
    }
    if (
      this.state.status === READINESS_STATUS.READY ||
      this.state.status === READINESS_STATUS.IDLE ||
      this.state.status === READINESS_STATUS.OFFLINE
    ) {
      return this.startWarmup({ force: true });
    }
    return Promise.resolve(this.getState());
  }

  markUnavailableAndRecheck() {
    if (!this.isOnlineFn()) {
      this.cancel();
      this._emit({ status: READINESS_STATUS.OFFLINE });
      return Promise.resolve(this.getState());
    }
    if (this.inFlightPromise) {
      return this.inFlightPromise;
    }
    return this.startWarmup({ force: true });
  }

  handleOffline() {
    this.cancel();
    this._emit({ status: READINESS_STATUS.OFFLINE, lastError: null });
  }

  handleOnline() {
    if (this.state.status === READINESS_STATUS.OFFLINE || !this.isFresh()) {
      return this.startWarmup({ force: true });
    }
    return Promise.resolve(this.getState());
  }

  cancel() {
    this.cancelled = true;
    this.runId += 1;
    if (this.retryTimerId !== null) {
      this.clearTimer(this.retryTimerId);
      this.retryTimerId = null;
    }
    if (this.cancelWaitResolver) {
      const resolveWait = this.cancelWaitResolver;
      this.cancelWaitResolver = null;
      resolveWait();
    }
    if (this.activeAbortController) {
      try {
        this.activeAbortController.abort();
      } catch {
        // Ignore abort errors
      }
      this.activeAbortController = null;
    }
    this.inFlightPromise = null;
  }
}

export const backendReadiness = new BackendReadinessManager();
