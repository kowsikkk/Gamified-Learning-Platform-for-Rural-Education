import api from '../services/api';
import { offlineStorage } from './offlineStorage';
import { audioEngine } from './audioEngine';

class SyncEngine {
  constructor() {
    this.isOnline = navigator.onLine;
    this.isSyncing = false;
    this.init();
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

    // Check periodically if online and have pending items
    setInterval(() => {
      if (this.isOnline && !this.isSyncing) {
        this.syncNow(true); // silent check
      }
    }, 30000);
  }

  async syncNow(silent = false) {
    if (this.isSyncing || !navigator.onLine) return { synced: 0, status: 'offline' };

    const token = localStorage.getItem('token');
    const userStr = localStorage.getItem('user');
    if (!token || !userStr) return { synced: 0, status: 'unauthenticated' };

    try {
      const queue = await offlineStorage.getSyncQueue();
      if (!queue || queue.length === 0) return { synced: 0, status: 'empty' };

      this.isSyncing = true;
      window.dispatchEvent(new CustomEvent('syncstatuschanged', { detail: { syncing: true } }));

      const payload = {
        items: queue.map(q => ({
          clientSyncId: q.clientSyncId,
          lessonId: q.lessonId,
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
      const syncResult = res.data.data;

      // Remove synced items from queue
      const syncedIds = queue.map(q => q.clientSyncId);
      await offlineStorage.removeSyncItems(syncedIds);

      // Cache updated student profile
      if (syncResult && syncResult.student) {
        await offlineStorage.cacheProfile(syncResult.student);
      }

      if (!silent) {
        audioEngine.playCoin();
      }

      window.dispatchEvent(new CustomEvent('synccompleted', { detail: syncResult }));
      return { synced: queue.length, status: 'success', data: syncResult };
    } catch (err) {
      console.warn('Background sync attempt failed:', err);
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
