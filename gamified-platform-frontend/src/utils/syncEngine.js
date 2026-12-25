import api from '../services/api';
import { offlineStorage } from './offlineStorage';
import { audioEngine } from './audioEngine';

const ACKNOWLEDGED_STATUSES = new Set(['SYNCED', 'DUPLICATE_IGNORED', 'CONFLICT_SERVER_WON']);
const BASE_BACKOFF_MS = 5000;
const MAX_BACKOFF_MS = 5 * 60 * 1000;

class SyncEngine {
  constructor() {
    this.isOnline = typeof navigator !== 'undefined' ? navigator.onLine : true;
    this.isSyncing = false;
    this.intervalId = null;
    if (typeof window !== 'undefined') {
      this.init();
    }
  }

  init() {
    window.addEventListener('online', () => {
      this.isOnline = true;
      window.dispatchEvent(new Event('networkstatuschanged'));
      this.syncNow();
    });

    window.addEventListener('offline', () => {
      this.isOnline = false;
      window.dispatchEvent(new Event('networkstatuschanged'));
    });

    // Periodic check honors per-item exponential backoff timestamps
    this.intervalId = setInterval(() => {
      if (this.isOnline && !this.isSyncing) {
        this.syncNow(true);
      }
    }, 30000);
  }

  async syncNow(silent = false, forceRetry = false) {
    if (this.isSyncing || !navigator.onLine) return { synced: 0, status: 'offline' };

    const token = localStorage.getItem('token');
    const role = localStorage.getItem('role');
    if (!token || role !== 'STUDENT') return { synced: 0, status: 'unauthenticated' };

    try {
      const queue = await offlineStorage.getSyncQueue();
      if (!queue || queue.length === 0) return { synced: 0, status: 'empty' };

      const now = Date.now();
      const eligible = forceRetry
        ? queue
        : queue.filter(q => !q.nextRetryAt || q.nextRetryAt <= now);
      if (eligible.length === 0) return { synced: 0, status: 'backoff' };

      this.isSyncing = true;
      window.dispatchEvent(new CustomEvent('syncstatuschanged', { detail: { syncing: true } }));

      const payload = {
        items: eligible.map(q => ({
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
      const syncResult = res.data?.data || {};
      const statuses = syncResult.itemStatuses || {};

      // Remove ONLY explicitly acknowledged items; retain failed/retryable ones with backoff metadata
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
            lastError: st === 'ERROR_ANSWERS_REQUIRED'
              ? 'Submitted answers are required for server verification.'
              : `Sync returned status: ${st || 'UNKNOWN'}`,
            nextRetryAt: Date.now() + delayMs
          });
        }
      }

      if (acknowledgedIds.length > 0) {
        await offlineStorage.removeSyncItems(acknowledgedIds);
      }

      if (syncResult.student) {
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
      // Preserve queue on transient network error or 401 expiration; schedule exponential backoff
      const queue = await offlineStorage.getSyncQueue().catch(() => []);
      for (const item of queue) {
        const retryCount = (item.retryCount || 0) + 1;
        const delayMs = Math.min(MAX_BACKOFF_MS, BASE_BACKOFF_MS * Math.pow(2, retryCount - 1));
        await offlineStorage.updateSyncItemStatus(item.clientSyncId, {
          retryCount,
          lastStatus: err.response?.status === 401 ? 'AUTH_EXPIRED' : 'NETWORK_ERROR',
          lastError: err.message || 'Sync request failed',
          nextRetryAt: Date.now() + delayMs
        });
      }
      return { synced: 0, status: 'error', error: err };
    } finally {
      this.isSyncing = false;
      window.dispatchEvent(new CustomEvent('syncstatuschanged', { detail: { syncing: false } }));
    }
  }

  async queueProgress(progressItem) {
    const record = await offlineStorage.enqueueSyncItem(progressItem);
    if (navigator.onLine) {
      this.syncNow(true);
    }
    return record;
  }
}

export const syncEngine = new SyncEngine();
