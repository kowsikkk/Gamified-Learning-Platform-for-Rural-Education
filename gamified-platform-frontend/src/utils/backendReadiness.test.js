import {
  BackendReadinessManager,
  READINESS_CONFIG,
  READINESS_STATUS,
  computeRetryDelay
} from './backendReadiness';
import { getApiBaseUrl, normalizeApiBaseUrl } from './apiConfig';

const jsonResponse = (body, status = 200) => ({
  ok: status >= 200 && status < 300,
  status,
  headers: {
    get: (name) => (name.toLowerCase() === 'content-type' ? 'application/json;charset=UTF-8' : null)
  },
  text: async () => JSON.stringify(body)
});

const htmlResponse = (html = '<html><body>Starting up on Render...</body></html>', status = 200) => ({
  ok: status >= 200 && status < 300,
  status,
  headers: {
    get: (name) => (name.toLowerCase() === 'content-type' ? 'text/html; charset=utf-8' : null)
  },
  text: async () => html
});

describe('computeRetryDelay', () => {
  test('applies exponential backoff starting at 3s with 1.5x multiplier capped at 15s', () => {
    expect(computeRetryDelay(1)).toBe(3000);
    expect(computeRetryDelay(2)).toBe(4500);
    expect(computeRetryDelay(3)).toBe(6750);
    expect(computeRetryDelay(4)).toBe(10125);
    expect(computeRetryDelay(5)).toBe(15000);
    expect(computeRetryDelay(10)).toBe(15000);
  });
});

describe('BackendReadinessManager', () => {
  test('checks liveness first, then readiness, without JWT or custom headers', async () => {
    localStorage.setItem('token', 'should-not-be-sent');
    const calls = [];
    const fetchImpl = jest.fn(async (url, opts) => {
      calls.push({ url, opts });
      if (url.endsWith('/api/public/health')) {
        return jsonResponse({ status: 'UP' }, 200);
      }
      if (url.endsWith('/api/public/health/ready')) {
        return jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200);
      }
      throw new Error('Unexpected URL: ' + url);
    });

    const mgr = new BackendReadinessManager({
      fetchImpl,
      getBaseUrl: () => 'https://eduquest-backend-86if.onrender.com',
      isOnline: () => true
    });

    const finalState = await mgr.startWarmup();

    expect(finalState.status).toBe(READINESS_STATUS.READY);
    expect(calls).toHaveLength(2);
    expect(calls[0].url).toBe('https://eduquest-backend-86if.onrender.com/api/public/health');
    expect(calls[1].url).toBe('https://eduquest-backend-86if.onrender.com/api/public/health/ready');
    expect(calls[0].opts.credentials).toBe('omit');
    expect(calls[0].opts.cache).toBe('no-store');
    expect(calls[0].opts.headers).toBeUndefined();
    localStorage.removeItem('token');
  });

  test('recovers across 502, HTML startup page, and 503 database-initializing responses', async () => {
    let clock = 0;
    const delays = [];
    const statusesSeen = [];
    let callCount = 0;

    const fetchImpl = jest.fn(async (url) => {
      callCount += 1;
      if (url.endsWith('/api/public/health')) {
        if (callCount === 1) return jsonResponse({ error: 'Bad Gateway' }, 502);
        if (callCount === 2) return htmlResponse('<!doctype html><html><body>Waking...</body></html>', 200);
        return jsonResponse({ status: 'UP' }, 200);
      }
      if (url.endsWith('/api/public/health/ready')) {
        if (callCount === 4) {
          return jsonResponse({ status: 'DOWN', service: 'EduQuest', database: 'DOWN' }, 503);
        }
        return jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200);
      }
      throw new Error('Unexpected URL');
    });

    const mgr = new BackendReadinessManager({
      fetchImpl,
      config: { PROBE_TIMEOUT_MS: 14999 },
      now: () => clock,
      setTimer: (fn, ms) => {
        if (ms === 14999) return 999;
        delays.push(ms);
        clock += ms;
        const id = delays.length;
        Promise.resolve().then(fn);
        return id;
      },
      clearTimer: () => {},
      getBaseUrl: () => '',
      isOnline: () => true
    });

    mgr.subscribe((s) => statusesSeen.push(s.status));
    const finalState = await mgr.startWarmup();

    expect(finalState.status).toBe(READINESS_STATUS.READY);
    expect(finalState.attempt).toBe(4);
    expect(statusesSeen).toContain(READINESS_STATUS.WAKING);
    expect(statusesSeen).toContain(READINESS_STATUS.DATABASE_INITIALIZING);
    expect(delays).toEqual([3000, 4500, 6750]);
  });

  test('transitions to unavailable after 6-minute deadline and supports manual retry', async () => {
    let clock = 0;
    let shouldSucceed = false;

    const fetchImpl = jest.fn(async (url) => {
      if (shouldSucceed) {
        if (url.endsWith('/api/public/health')) return jsonResponse({ status: 'UP' }, 200);
        return jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200);
      }
      return jsonResponse({ error: 'Unavailable' }, 504);
    });

    const mgr = new BackendReadinessManager({
      fetchImpl,
      config: { PROBE_TIMEOUT_MS: 14999 },
      now: () => clock,
      setTimer: (fn, ms) => {
        if (ms === 14999) return 999;
        clock += ms;
        Promise.resolve().then(fn);
        return 1;
      },
      clearTimer: () => {},
      getBaseUrl: () => '',
      isOnline: () => true
    });

    const expired = await mgr.startWarmup();
    expect(expired.status).toBe(READINESS_STATUS.UNAVAILABLE);
    expect(clock).toBeGreaterThanOrEqual(READINESS_CONFIG.MAX_STARTUP_WAIT_MS);

    shouldSucceed = true;
    const recovered = await mgr.retryNow();
    expect(recovered.status).toBe(READINESS_STATUS.READY);
    expect(recovered.attempt).toBe(1);
  });

  test('deduplicates concurrent warm-up calls into one active probe sequence', async () => {
    let resolveHealth;
    const fetchImpl = jest.fn(
      (url) =>
        new Promise((resolve) => {
          if (url.endsWith('/api/public/health')) {
            resolveHealth = () => resolve(jsonResponse({ status: 'UP' }, 200));
          } else {
            resolve(jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200));
          }
        })
    );

    const mgr = new BackendReadinessManager({
      fetchImpl,
      getBaseUrl: () => '',
      isOnline: () => true
    });

    const p1 = mgr.startWarmup();
    const p2 = mgr.startWarmup();
    const p3 = mgr.recheckIfStale();

    expect(p1).toBe(p2);
    expect(p2).toBe(p3);
    expect(fetchImpl).toHaveBeenCalledTimes(1);

    resolveHealth();
    const results = await Promise.all([p1, p2, p3]);
    expect(results.every((r) => r.status === READINESS_STATUS.READY)).toBe(true);
    expect(fetchImpl).toHaveBeenCalledTimes(2);
  });

  test('cancels active fetch and retry timers cleanly', async () => {
    const cleared = [];
    let aborted = false;
    const fetchImpl = jest.fn(
      (_url, opts) =>
        new Promise((_resolve, reject) => {
          opts.signal.addEventListener('abort', () => {
            aborted = true;
            reject(new Error('Aborted'));
          });
        })
    );

    const mgr = new BackendReadinessManager({
      fetchImpl,
      setTimer: () => 42,
      clearTimer: (id) => cleared.push(id),
      getBaseUrl: () => '',
      isOnline: () => true
    });

    const promise = mgr.startWarmup();
    mgr.cancel();
    await promise;

    expect(aborted).toBe(true);
    expect(cleared).toContain(42);
  });

  test('rechecks only when readiness freshness window (4 minutes) expires', async () => {
    let clock = 1000;
    const fetchImpl = jest.fn(async (url) => {
      if (url.endsWith('/api/public/health')) return jsonResponse({ status: 'UP' }, 200);
      return jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200);
    });

    const mgr = new BackendReadinessManager({
      fetchImpl,
      now: () => clock,
      getBaseUrl: () => '',
      isOnline: () => true
    });

    await mgr.startWarmup();
    expect(fetchImpl).toHaveBeenCalledTimes(2);

    // Within 4-minute freshness window: no new probes
    clock += READINESS_CONFIG.READINESS_FRESHNESS_MS - 1000;
    await mgr.recheckIfStale();
    expect(fetchImpl).toHaveBeenCalledTimes(2);

    // Past 4-minute freshness window: triggers fresh probe
    clock += 2000;
    await mgr.recheckIfStale();
    expect(fetchImpl).toHaveBeenCalledTimes(4);
  });

  test('stays offline without making network calls when device has no connectivity', async () => {
    const fetchImpl = jest.fn();
    const mgr = new BackendReadinessManager({
      fetchImpl,
      isOnline: () => false
    });

    const state = await mgr.startWarmup();
    expect(state.status).toBe(READINESS_STATUS.OFFLINE);
    expect(fetchImpl).not.toHaveBeenCalled();
  });

  test('resolves REACT_APP_API_BASE_URL directly without injecting mocked getBaseUrl', async () => {
    const prevEnv = process.env.REACT_APP_API_BASE_URL;
    process.env.REACT_APP_API_BASE_URL = '  https://eduquest-backend-86if.onrender.com///  ';
    try {
      expect(getApiBaseUrl()).toBe('https://eduquest-backend-86if.onrender.com');
      expect(normalizeApiBaseUrl('  https://example.com/api/ ')).toBe('https://example.com/api');

      const requestedUrls = [];
      const fetchImpl = jest.fn(async (url) => {
        requestedUrls.push(url);
        if (url.endsWith('/api/public/health')) {
          return jsonResponse({ status: 'UP' }, 200);
        }
        return jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200);
      });

      const mgr = new BackendReadinessManager({
        fetchImpl,
        isOnline: () => true
      });

      const finalState = await mgr.startWarmup();
      expect(finalState.status).toBe(READINESS_STATUS.READY);
      expect(requestedUrls).toEqual([
        'https://eduquest-backend-86if.onrender.com/api/public/health',
        'https://eduquest-backend-86if.onrender.com/api/public/health/ready'
      ]);
    } finally {
      if (prevEnv === undefined) {
        delete process.env.REACT_APP_API_BASE_URL;
      } else {
        process.env.REACT_APP_API_BASE_URL = prevEnv;
      }
    }
  });

  test('uses same-origin relative URLs when REACT_APP_API_BASE_URL is unset', async () => {
    const prevEnv = process.env.REACT_APP_API_BASE_URL;
    delete process.env.REACT_APP_API_BASE_URL;
    try {
      expect(getApiBaseUrl()).toBe('');

      const requestedUrls = [];
      const fetchImpl = jest.fn(async (url) => {
        requestedUrls.push(url);
        if (url === '/api/public/health') {
          return jsonResponse({ status: 'UP' }, 200);
        }
        return jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200);
      });

      const mgr = new BackendReadinessManager({
        fetchImpl,
        isOnline: () => true
      });

      const finalState = await mgr.startWarmup();
      expect(finalState.status).toBe(READINESS_STATUS.READY);
      expect(requestedUrls).toEqual(['/api/public/health', '/api/public/health/ready']);
    } finally {
      if (prevEnv === undefined) {
        delete process.env.REACT_APP_API_BASE_URL;
      } else {
        process.env.REACT_APP_API_BASE_URL = prevEnv;
      }
    }
  });

  test('does not count HTTP 200 HTML response as ready and transitions to unavailable at deadline', async () => {
    let clock = 0;
    const fetchImpl = jest.fn(async () =>
      htmlResponse('<!doctype html><html lang="en"><head></head><body><div id="root"></div></body></html>', 200)
    );

    const mgr = new BackendReadinessManager({
      fetchImpl,
      config: { PROBE_TIMEOUT_MS: 14999, MAX_STARTUP_WAIT_MS: 10000 },
      now: () => clock,
      setTimer: (fn, ms) => {
        if (ms === 14999) return 999;
        clock += ms;
        Promise.resolve().then(fn);
        return 1;
      },
      clearTimer: () => {},
      isOnline: () => true
    });

    const finalState = await mgr.startWarmup();
    expect(finalState.status).toBe(READINESS_STATUS.UNAVAILABLE);
    expect(finalState.lastError).toBe('INVALID_NON_JSON_RESPONSE');
    expect(finalState.lastReadyAt).toBeNull();
  });

  test('prevents stale cancelled run from overlapping a new run after immediate retryNow/remount', async () => {
    const abortRejectors = [];
    const seenUrls = [];
    let callCount = 0;

    const fetchImpl = jest.fn((url, opts) => {
      callCount += 1;
      const myCall = callCount;
      seenUrls.push({ myCall, url });
      if (myCall === 1) {
        return new Promise((_resolve, reject) => {
          opts.signal.addEventListener('abort', () => {
            abortRejectors.push(() => reject(new Error('Aborted')));
          });
        });
      }
      if (url.endsWith('/api/public/health')) {
        return Promise.resolve(jsonResponse({ status: 'UP' }, 200));
      }
      return Promise.resolve(jsonResponse({ status: 'UP', service: 'EduQuest', database: 'UP' }, 200));
    });

    const mgr = new BackendReadinessManager({
      fetchImpl,
      getBaseUrl: () => 'https://eduquest-backend-86if.onrender.com',
      isOnline: () => true
    });

    const firstPromise = mgr.startWarmup();
    const secondPromise = mgr.retryNow();

    // Flush the abort rejection from the first cancelled run AFTER the second run started.
    abortRejectors.forEach((fn) => fn());

    const [firstResult, secondResult] = await Promise.all([firstPromise, secondPromise]);
    expect(secondResult.status).toBe(READINESS_STATUS.READY);
    // The stale cancelled run exited immediately while the second run was waking, without overlapping retries.
    expect([READINESS_STATUS.WAKING, READINESS_STATUS.DATABASE_INITIALIZING, READINESS_STATUS.READY]).toContain(firstResult.status);
    // Only 1 cancelled liveness call + 1 new liveness call + 1 readiness call (no duplicate loop).
    expect(fetchImpl).toHaveBeenCalledTimes(3);
  });

  test('resolves pending retry wait promise immediately when cancelled', async () => {
    const cleared = [];
    let attempt = 0;
    let notifyWaitScheduled;
    const waitScheduled = new Promise((resolve) => {
      notifyWaitScheduled = resolve;
    });

    const fetchImpl = jest.fn(async () => {
      attempt += 1;
      return jsonResponse({ error: 'Starting' }, 502);
    });

    const mgr = new BackendReadinessManager({
      fetchImpl,
      config: { PROBE_TIMEOUT_MS: 14999, INITIAL_RETRY_DELAY_MS: 60000 },
      setTimer: (_fn, ms) => {
        if (ms === 14999) return 10;
        notifyWaitScheduled();
        return 77;
      },
      clearTimer: (id) => cleared.push(id),
      getBaseUrl: () => '',
      isOnline: () => true
    });

    const warmupPromise = mgr.startWarmup();
    await waitScheduled;
    expect(attempt).toBe(1);

    mgr.cancel();
    await warmupPromise; // Must resolve promptly without hanging
    expect(cleared).toContain(77);
  });
});
