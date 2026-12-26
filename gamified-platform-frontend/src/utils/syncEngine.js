import api from '../services/api';
import { offlineStorage } from './offlineStorage';
import { audioEngine } from './audioEngine';
import { backendReadiness, READINESS_STATUS } from './backendReadiness';

const ACKNOWLEDGED_STATUSES = new Set(['SYNCED', 'DUPLICATE_IGNORED', 'CONFLICT_SERVER_WON']);
const BASE_BACKOFF_MS = 5000;
const MAX_BACKOFF_MS = 5 * 60 * 1000;

const getActiveOwnerEmail = () => (localStorage.getItem('userEmail') || '').trim().toLowerCase();

class SyncEngine {
  constructor() {
    this.isOnline = typeof navigator !== 'undefined' ? navigator.onLine : true;
    this.isSyncing = false;
    this.intervalId = null;
    this.unsubscribeReadiness = null;
    this.lastReadinessStatus = READINESS_STATUS.IDLE;
    if (typeof window !== 'undefined') {
      this.init();
    }
  }

  init() {
    window.addEventListener('online', () => {
      this.isOnline = true;
      window.dispatchEvent(new Event('networkstatuschanged'));
      // Only sync once backend readiness confirms the server & database are UP.
      if (backendReadiness.getState().status === READINESS_STATUS.READY) {
        this.syncNow(true);
      }
    });

    window.addEventListener('offline', () => {
      this.isOnline = false;
      window.dispatchEvent(new Event('networkstatuschanged'));
    });

    // Automatically trigger safe pending sync once backend transitions to READY.
    this.unsubscribeReadiness = backendReadiness.subscribe((state) => {
      const prev = this.lastReadinessStatus;
      this.lastReadinessStatus = state.status;
      if (state.status === READINESS_STATUS.READY && prev !== READINESS_STATUS.READY) {
        this.syncNow(true);
      }
    });

    // Gentle retry timer for items waiting on exponential backoff ONLY while online, visible, and backend READY.
    this.intervalId = setInterval(() => {
      if (typeof document !== 'undefined' && document.hidden) return;
      if (!this.isOnline || this.isSyncing) return;
      if (backendReadiness.getState().status !== READINESS_STATUS.READY) return;
      this.syncNow(true);
    }, 30000);
  }

  async syncNow(silent = false, forceRetry = false) {
    if (this.isSyncing) {
      return { synced: 0, status: 'busy' };
    }
    if (typeof navigator !== 'undefined' && !navigator.onLine) {
      return { synced: 0, status: 'offline' };
    }
    if (backendReadiness.getState().status !== READINESS_STATUS.READY) {
      return { synced: 0, status: 'backend_not_ready' };
    }

    const token = localStorage.getItem('token');
    const role = localStorage.getItem('role');
    const activeOwnerEmail = getActiveOwnerEmail();
    if (!token || role !== 'STUDENT' || !activeOwnerEmail) {
      return { synced: 0, status: 'unauthenticated' };
    }

    // Lock synchronously BEFORE any await to prevent overlapping sync races during queue loading.
    this.isSyncing = true;
    let eligible = [];
    let dispatchedStatus = false;

    try {
      const queue = await offlineStorage.getSyncQueue();
      if (!queue || queue.length === 0) {
        return { synced: 0, status: 'empty' };
      }

      // Enforce strict account scoping before sending any record.
      const ownerScoped = queue.filter(
        (q) => !q.ownerEmail || q.ownerEmail.trim().toLowerCase() === activeOwnerEmail
      );
      if (ownerScoped.length === 0) {
        return { synced: 0, status: 'empty' };
      }

      const now = Date.now();
      eligible = forceRetry
        ? ownerScoped
        : ownerScoped.filter((q) => !q.nextRetryAt || q.nextRetryAt <= now);

      if (eligible.length === 0) {
        return { synced: 0, status: 'backoff' };
      }

      dispatchedStatus = true;
      window.dispatchEvent(new CustomEvent('syncstatuschanged', { detail: { syncing: true } }));

      const payload = {
        items: eligible.map((q) => ({
          clientSyncId: q.clientSyncId,
          lessonId: q.lessonId,
          contentVersion: q.contentVersion,
          answers: q.answers || [],
          score: q.score,
          xpEarned: q.xpEarned,
          coinsEarned: q.coinsEarned,
          totalQuestions: q.totalQuestions,
          correctAnswers: q.correctAnswers,
          timeSpentSeconds: q.timeSpentSeconds,
          completedAtIso: q.completedAtIso
        }))
      };

      const res = await api.post('/student/syncProgress', payload);

      // Guard against account switch or logout while sync request was in flight.
      const currentOwnerAfter = getActiveOwnerEmail();
      const currentRoleAfter = localStorage.getItem('role');
      if (currentRoleAfter !== 'STUDENT' || currentOwnerAfter !== activeOwnerEmail) {
        return { synced: 0, status: 'account_changed' };
      }

      const syncResult = res.data?.data || {};
      const statuses = syncResult.itemStatuses || {};

      // Remove ONLY explicitly acknowledged items; retain failed/retryable ones with backoff metadata.
      const acknowledgedIds = [];
      for (const item of eligible) {
        const st = statuses[item.clientSyncId];
        if (ACKNOWLEDGED_STATUSES.has(st)) {
          acknowledgedIds.push(item.clientSyncId);
        } else {
          const retryCount = (item.retryCount || 0) + 1;
          const delayMs = Math.min(MAX_BACKOFF_MS, BASE_BACKOFF_MS * Math.pow(2, retryCount - 1));
          await offlineStorage.updateSyncItemStatus(item.clientSyncId, {
            retryCount,
            lastStatus: st || 'ERROR_RETRYABLE',
            lastError:
              st === 'ERROR_ANSWERS_REQUIRED'
                ? 'Submitted answers are required for server verification.'
                : `Sync returned status: ${st || 'UNKNOWN'}`,
            nextRetryAt: Date.now() + delayMs
          });
        }
      }

      if (acknowledgedIds.length > 0) {
        await offlineStorage.removeSyncItems(acknowledgedIds);
      }

      if (
        syncResult.student &&
        (!syncResult.student.email ||
          syncResult.student.email.trim().toLowerCase() === activeOwnerEmail)
      ) {
        await offlineStorage.cacheProfile(syncResult.student);
      }

      if (!silent && acknowledgedIds.length > 0) {
        audioEngine.playCoin();
      }

      window.dispatchEvent(new CustomEvent('synccompleted', { detail: syncResult }));
      return {
        synced: acknowledgedIds.length,
        retained: eligible.length - acknowledgedIds.length,
        status: acknowledgedIds.length === eligible.length ? 'success' : 'partial',
        data: syncResult
      };
    } catch (err) {
      const isAuthExpired = err?.response?.status === 401;
      for (const item of eligible) {
        if (isAuthExpired) {
          // Do not burn retry count or lose queued progress on token expiry.
          await offlineStorage.updateSyncItemStatus(item.clientSyncId, {
            lastStatus: 'AUTH_EXPIRED',
            lastError: 'Session expired. Log back in to finish syncing.',
            nextRetryAt: 0
          });
        } else {
          const retryCount = (item.retryCount || 0) + 1;
          const delayMs = Math.min(MAX_BACKOFF_MS, BASE_BACKOFF_MS * Math.pow(2, retryCount - 1));
          await offlineStorage.updateSyncItemStatus(item.clientSyncId, {
            retryCount,
            lastStatus: 'NETWORK_ERROR',
            lastError: err?.classified?.message || err?.message || 'Sync request failed',
            nextRetryAt: Date.now() + delayMs
          });
        }
      }
      return { synced: 0, status: 'error', error: err };
    } finally {
      this.isSyncing = false;
      if (dispatchedStatus) {
        window.dispatchEvent(new CustomEvent('syncstatuschanged', { detail: { syncing: false } }));
      }
    }
  }

  async queueProgress(progressItem) {
    const record = await offlineStorage.enqueueSyncItem(progressItem);
    if (
      (typeof navigator === 'undefined' || navigator.onLine) &&
      backendReadiness.getState().status === READINESS_STATUS.READY
    ) {
      this.syncNow(true);
    }
    return record;
  }

  destroy() {
    if (this.intervalId) {
      clearInterval(this.intervalId);
      this.intervalId = null;
    }
    if (this.unsubscribeReadiness) {
      this.unsubscribeReadiness();
      this.unsubscribeReadiness = null;
    }
  }
}

export const syncEngine = new SyncEngine();
