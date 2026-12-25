// IndexedDB Storage Layer (v3) for EduQuest Rural Education Offline Learning Mode
// Supports user-scoped caching on shared devices, downloadable bundles, stories,
// unfinished attempt drafts, storage quota inspection, and persistent sync queue.

const DB_NAME = 'EduQuestOfflineDB';
const DB_VERSION = 3;

const STORES = {
  LESSONS: 'offline_lessons',
  SYNC_QUEUE: 'offline_sync_queue',
  COURSES: 'offline_courses',
  PROFILE: 'offline_profile',
  PROGRESS: 'offline_progress',
  RECOMMENDATIONS: 'offline_recommendations',
  DRAFTS: 'offline_drafts',
  STORIES: 'offline_stories'
};

const getCurrentOwnerKey = () => {
  const email = localStorage.getItem('userEmail');
  return email ? email.trim().toLowerCase() : 'anonymous';
};

const openDB = () => {
  return new Promise((resolve, reject) => {
    if (!window.indexedDB) {
      resolve(null);
      return;
    }

    const request = indexedDB.open(DB_NAME, DB_VERSION);

    request.onupgradeneeded = (event) => {
      const db = event.target.result;
      if (!db.objectStoreNames.contains(STORES.LESSONS)) {
        db.createObjectStore(STORES.LESSONS, { keyPath: 'lessonId' });
      }
      if (!db.objectStoreNames.contains(STORES.SYNC_QUEUE)) {
        db.createObjectStore(STORES.SYNC_QUEUE, { keyPath: 'clientSyncId' });
      }
      if (!db.objectStoreNames.contains(STORES.COURSES)) {
        db.createObjectStore(STORES.COURSES, { keyPath: 'courseId' });
      }
      if (!db.objectStoreNames.contains(STORES.PROFILE)) {
        db.createObjectStore(STORES.PROFILE, { keyPath: 'email' });
      }
      if (!db.objectStoreNames.contains(STORES.PROGRESS)) {
        db.createObjectStore(STORES.PROGRESS, { keyPath: 'lessonId' });
      }
      if (!db.objectStoreNames.contains(STORES.RECOMMENDATIONS)) {
        db.createObjectStore(STORES.RECOMMENDATIONS, { keyPath: 'cacheKey' });
      }
      if (!db.objectStoreNames.contains(STORES.DRAFTS)) {
        db.createObjectStore(STORES.DRAFTS, { keyPath: 'draftKey' });
      }
      if (!db.objectStoreNames.contains(STORES.STORIES)) {
        db.createObjectStore(STORES.STORIES, { keyPath: 'storyKey' });
      }
    };

    request.onsuccess = (event) => resolve(event.target.result);
    request.onerror = (event) => reject(event.target.error);
  });
};

export const offlineStorage = {
  // ── Lessons ───────────────────────────────────────────────
  async saveLessonBundle(bundle) {
    const db = await openDB();
    if (!db) return false;
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.LESSONS, 'readwrite');
      const store = tx.objectStore(STORES.LESSONS);
      const lessonData = {
        lessonId: Number(bundle.lesson?.lessonId || bundle.lessonId),
        bundle,
        contentVersion: bundle.contentVersion || bundle.bundleVersion || '2.0.0',
        downloadedAt: Date.now()
      };
      const req = store.put(lessonData);
      req.onsuccess = () => {
        window.dispatchEvent(new Event('offlinelessonschanged'));
        resolve(true);
      };
      req.onerror = (e) => reject(e.target.error);
    });
  },

  async getDownloadedLessons() {
    const db = await openDB();
    if (!db) return [];
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.LESSONS, 'readonly');
      const req = tx.objectStore(STORES.LESSONS).getAll();
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = (e) => reject(e.target.error);
    });
  },

  async getDownloadedLesson(lessonId) {
    const db = await openDB();
    if (!db) return null;
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.LESSONS, 'readonly');
      const req = tx.objectStore(STORES.LESSONS).get(Number(lessonId));
      req.onsuccess = () => resolve(req.result ? req.result.bundle : null);
      req.onerror = (e) => reject(e.target.error);
    });
  },

  async isLessonDownloaded(lessonId) {
    const lesson = await this.getDownloadedLesson(lessonId);
    return !!lesson;
  },

  async deleteDownloadedLesson(lessonId) {
    const db = await openDB();
    if (!db) return false;
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.LESSONS, 'readwrite');
      const req = tx.objectStore(STORES.LESSONS).delete(Number(lessonId));
      req.onsuccess = () => {
        window.dispatchEvent(new Event('offlinelessonschanged'));
        resolve(true);
      };
      req.onerror = (e) => reject(e.target.error);
    });
  },

  // ── Persistent Sync Queue (user-scoped on shared devices) ─
  async enqueueSyncItem(item) {
    const db = await openDB();
    if (!db) return false;
    const ownerEmail = getCurrentOwnerKey();
    const clientSyncId = item.clientSyncId || (
      typeof crypto !== 'undefined' && crypto.randomUUID
        ? crypto.randomUUID()
        : `sync_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`
    );
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.SYNC_QUEUE, 'readwrite');
      const store = tx.objectStore(STORES.SYNC_QUEUE);
      const syncRecord = {
        clientSyncId,
        ownerEmail,
        lessonId: Number(item.lessonId),
        contentVersion: item.contentVersion || null,
        answers: Array.isArray(item.answers) ? item.answers : [],
        score: Number(item.score || 0),
        xpEarned: Number(item.xpEarned || 0),
        coinsEarned: Number(item.coinsEarned || 0),
        totalQuestions: Number(item.totalQuestions || 0),
        correctAnswers: Number(item.correctAnswers || 0),
        timeSpentSeconds: Number(item.timeSpentSeconds || 30),
        completedAtIso: item.completedAtIso || new Date().toISOString(),
        queuedAt: Date.now(),
        retryCount: 0,
        nextRetryAt: 0,
        lastStatus: 'PENDING',
        lastError: null
      };
      const req = store.put(syncRecord);
      req.onsuccess = () => {
        window.dispatchEvent(new Event('syncqueuechanged'));
        resolve(syncRecord);
      };
      req.onerror = (e) => reject(e.target.error);
    });
  },

  async getSyncQueue(includeAllOwners = false) {
    const db = await openDB();
    if (!db) return [];
    const ownerEmail = getCurrentOwnerKey();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.SYNC_QUEUE, 'readonly');
      const req = tx.objectStore(STORES.SYNC_QUEUE).getAll();
      req.onsuccess = () => {
        const all = req.result || [];
        if (includeAllOwners) return resolve(all);
        resolve(all.filter(item => !item.ownerEmail || item.ownerEmail === ownerEmail));
      };
      req.onerror = (e) => reject(e.target.error);
    });
  },

  async updateSyncItemStatus(clientSyncId, patch) {
    const db = await openDB();
    if (!db || !clientSyncId) return false;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.SYNC_QUEUE, 'readwrite');
      const store = tx.objectStore(STORES.SYNC_QUEUE);
      const getReq = store.get(clientSyncId);
      getReq.onsuccess = () => {
        const existing = getReq.result;
        if (!existing) return resolve(false);
        store.put({ ...existing, ...patch });
      };
      tx.oncomplete = () => {
        window.dispatchEvent(new Event('syncqueuechanged'));
        resolve(true);
      };
      tx.onerror = () => resolve(false);
    });
  },

  async removeSyncItems(clientSyncIds) {
    const db = await openDB();
    if (!db || !clientSyncIds || clientSyncIds.length === 0) return true;
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.SYNC_QUEUE, 'readwrite');
      const store = tx.objectStore(STORES.SYNC_QUEUE);
      clientSyncIds.forEach(id => store.delete(id));
      tx.oncomplete = () => {
        window.dispatchEvent(new Event('syncqueuechanged'));
        resolve(true);
      };
      tx.onerror = (e) => reject(e.target.error);
    });
  },

  // ── Profile Cache (strictly keyed by lowercase email) ─────
  async cacheProfile(profile) {
    if (!profile || !profile.email) return;
    const db = await openDB();
    if (!db) return;
    const tx = db.transaction(STORES.PROFILE, 'readwrite');
    tx.objectStore(STORES.PROFILE).put({ ...profile, email: profile.email.toLowerCase() });
  },

  async getCachedProfile(email) {
    const db = await openDB();
    if (!db || !email) return null;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.PROFILE, 'readonly');
      const req = tx.objectStore(STORES.PROFILE).get(email.toLowerCase());
      req.onsuccess = () => resolve(req.result || null);
      req.onerror = () => resolve(null);
    });
  },

  // ── Courses Cache ─────────────────────────────────────────
  async cacheCourses(courses) {
    if (!courses) return;
    const db = await openDB();
    if (!db) return;
    const tx = db.transaction(STORES.COURSES, 'readwrite');
    const store = tx.objectStore(STORES.COURSES);
    courses.forEach(c => store.put(c));
  },

  async getCachedCourses() {
    const db = await openDB();
    if (!db) return [];
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.COURSES, 'readonly');
      const req = tx.objectStore(STORES.COURSES).getAll();
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = () => resolve([]);
    });
  },

  // ── Progress Cache (user-scoped filter on read) ───────────
  async cacheProgress(progressList) {
    if (!Array.isArray(progressList)) return;
    const db = await openDB();
    if (!db) return;
    const ownerEmail = getCurrentOwnerKey();
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.PROGRESS, 'readwrite');
      const store = tx.objectStore(STORES.PROGRESS);
      progressList.forEach(p => {
        const lid = p?.lesson?.lessonId || p?.lessonId;
        if (lid) {
          store.put({
            lessonId: Number(lid),
            ownerEmail,
            status: p.status,
            score: p.score,
            bestScore: p.bestScore,
            completedAt: p.completedAt,
            lesson: p.lesson
          });
        }
      });
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => resolve(false);
    });
  },

  async getCachedProgress() {
    const db = await openDB();
    if (!db) return [];
    const ownerEmail = getCurrentOwnerKey();
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.PROGRESS, 'readonly');
      const req = tx.objectStore(STORES.PROGRESS).getAll();
      req.onsuccess = () => resolve((req.result || []).filter(p => !p.ownerEmail || p.ownerEmail === ownerEmail));
      req.onerror = () => resolve([]);
    });
  },

  // ── Recommendations Cache (user-scoped) ───────────────────
  async cacheRecommendations(recommendations) {
    if (!Array.isArray(recommendations)) return;
    const db = await openDB();
    if (!db) return;
    const cacheKey = `latest:${getCurrentOwnerKey()}`;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.RECOMMENDATIONS, 'readwrite');
      tx.objectStore(STORES.RECOMMENDATIONS).put({
        cacheKey,
        items: recommendations,
        cachedAt: Date.now()
      });
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => resolve(false);
    });
  },

  async getCachedRecommendations() {
    const db = await openDB();
    if (!db) return [];
    const cacheKey = `latest:${getCurrentOwnerKey()}`;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.RECOMMENDATIONS, 'readonly');
      const req = tx.objectStore(STORES.RECOMMENDATIONS).get(cacheKey);
      req.onsuccess = () => resolve(req.result?.items || []);
      req.onerror = () => resolve([]);
    });
  },

  // ── Unfinished Game Attempt Drafts (user-scoped) ──────────
  async saveDraftAttempt(lessonId, draft) {
    const db = await openDB();
    if (!db) return false;
    const draftKey = `${getCurrentOwnerKey()}:${lessonId}`;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.DRAFTS, 'readwrite');
      tx.objectStore(STORES.DRAFTS).put({ draftKey, lessonId: Number(lessonId), draft, updatedAt: Date.now() });
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => resolve(false);
    });
  },

  async getDraftAttempt(lessonId) {
    const db = await openDB();
    if (!db) return null;
    const draftKey = `${getCurrentOwnerKey()}:${lessonId}`;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.DRAFTS, 'readonly');
      const req = tx.objectStore(STORES.DRAFTS).get(draftKey);
      req.onsuccess = () => resolve(req.result?.draft || null);
      req.onerror = () => resolve(null);
    });
  },

  async clearDraftAttempt(lessonId) {
    const db = await openDB();
    if (!db) return false;
    const draftKey = `${getCurrentOwnerKey()}:${lessonId}`;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.DRAFTS, 'readwrite');
      tx.objectStore(STORES.DRAFTS).delete(draftKey);
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => resolve(false);
    });
  },

  // ── Offline AI Stories ────────────────────────────────────
  async saveOfflineStory(lessonId, language, story) {
    const db = await openDB();
    if (!db || !story) return false;
    const storyKey = `${lessonId}:${language || 'en'}`;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.STORIES, 'readwrite');
      tx.objectStore(STORES.STORIES).put({ storyKey, lessonId: Number(lessonId), language: language || 'en', story, savedAt: Date.now() });
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => resolve(false);
    });
  },

  async getOfflineStory(lessonId, language = 'en') {
    const db = await openDB();
    if (!db) return null;
    const storyKey = `${lessonId}:${language}`;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.STORIES, 'readonly');
      const req = tx.objectStore(STORES.STORIES).get(storyKey);
      req.onsuccess = () => resolve(req.result?.story || null);
      req.onerror = () => resolve(null);
    });
  },

  // ── Storage Quota Inspection ──────────────────────────────
  async getStorageEstimate() {
    if (navigator.storage && navigator.storage.estimate) {
      try {
        const est = await navigator.storage.estimate();
        return {
          usageBytes: est.usage || 0,
          quotaBytes: est.quota || 0,
          usageMb: Math.round(((est.usage || 0) / (1024 * 1024)) * 100) / 100,
          quotaMb: Math.round(((est.quota || 0) / (1024 * 1024)) * 100) / 100
        };
      } catch {
        return null;
      }
    }
    return null;
  },

  // Clears downloaded content bundles without discarding pending unsynced student attempts.
  async clearAllOfflineData() {
    const db = await openDB();
    if (!db) return;
    const tx = db.transaction([STORES.LESSONS, STORES.COURSES, STORES.STORIES], 'readwrite');
    tx.objectStore(STORES.LESSONS).clear();
    tx.objectStore(STORES.COURSES).clear();
    tx.objectStore(STORES.STORIES).clear();
    window.dispatchEvent(new Event('offlinelessonschanged'));
  }
};
