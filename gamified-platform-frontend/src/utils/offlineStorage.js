// IndexedDB Storage Layer for Rural Education Offline Learning Mode

const DB_NAME = 'EduQuestOfflineDB';
const DB_VERSION = 2;

const STORES = {
  LESSONS: 'offline_lessons',
  SYNC_QUEUE: 'offline_sync_queue',
  COURSES: 'offline_courses',
  PROFILE: 'offline_profile',
  PROGRESS: 'offline_progress',
  RECOMMENDATIONS: 'offline_recommendations'
};

const openDB = () => {
  return new Promise((resolve, reject) => {
    if (!window.indexedDB) {
      console.warn('IndexedDB not supported in this browser environment');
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
    };

    request.onsuccess = (event) => resolve(event.target.result);
    request.onerror = (event) => reject(event.target.error);
  });
};

export const offlineStorage = {
  // Lessons
  async saveLessonBundle(bundle) {
    const db = await openDB();
    if (!db) return false;
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.LESSONS, 'readwrite');
      const store = tx.objectStore(STORES.LESSONS);
      const lessonData = {
        lessonId: bundle.lesson?.lessonId || bundle.lessonId,
        bundle: bundle,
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
      const store = tx.objectStore(STORES.LESSONS);
      const req = store.getAll();
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = (e) => reject(e.target.error);
    });
  },

  async getDownloadedLesson(lessonId) {
    const db = await openDB();
    if (!db) return null;
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.LESSONS, 'readonly');
      const store = tx.objectStore(STORES.LESSONS);
      const req = store.get(Number(lessonId));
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
      const store = tx.objectStore(STORES.LESSONS);
      const req = store.delete(Number(lessonId));
      req.onsuccess = () => {
        window.dispatchEvent(new Event('offlinelessonschanged'));
        resolve(true);
      };
      req.onerror = (e) => reject(e.target.error);
    });
  },

  // Sync Queue
  async enqueueSyncItem(item) {
    const db = await openDB();
    if (!db) return false;
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.SYNC_QUEUE, 'readwrite');
      const store = tx.objectStore(STORES.SYNC_QUEUE);
      const syncRecord = {
        clientSyncId: item.clientSyncId || ('sync_' + Date.now() + '_' + Math.random().toString(36).substr(2, 6)),
        lessonId: Number(item.lessonId),
        score: Number(item.score || 0),
        xpEarned: Number(item.xpEarned || 0),
        coinsEarned: Number(item.coinsEarned || 0),
        totalQuestions: Number(item.totalQuestions || 0),
        correctAnswers: Number(item.correctAnswers || 0),
        timeSpentSeconds: Number(item.timeSpentSeconds || 60),
        completedAtIso: item.completedAtIso || new Date().toISOString(),
        queuedAt: Date.now()
      };
      const req = store.put(syncRecord);
      req.onsuccess = () => {
        window.dispatchEvent(new Event('syncqueuechanged'));
        resolve(syncRecord);
      };
      req.onerror = (e) => reject(e.target.error);
    });
  },

  async getSyncQueue() {
    const db = await openDB();
    if (!db) return [];
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORES.SYNC_QUEUE, 'readonly');
      const store = tx.objectStore(STORES.SYNC_QUEUE);
      const req = store.getAll();
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = (e) => reject(e.target.error);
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

  // Profile Cache
  async cacheProfile(profile) {
    if (!profile || !profile.email) return;
    const db = await openDB();
    if (!db) return;
    const tx = db.transaction(STORES.PROFILE, 'readwrite');
    tx.objectStore(STORES.PROFILE).put(profile);
  },

  async getCachedProfile(email) {
    const db = await openDB();
    if (!db || !email) return null;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.PROFILE, 'readonly');
      const req = tx.objectStore(STORES.PROFILE).get(email);
      req.onsuccess = () => resolve(req.result || null);
      req.onerror = () => resolve(null);
    });
  },

  // Courses Cache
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

  // Progress Cache
  async cacheProgress(progressList) {
    if (!Array.isArray(progressList)) return;
    const db = await openDB();
    if (!db) return;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.PROGRESS, 'readwrite');
      const store = tx.objectStore(STORES.PROGRESS);
      progressList.forEach(p => {
        const lid = p?.lesson?.lessonId || p?.lessonId;
        if (lid) {
          store.put({
            lessonId: Number(lid),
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
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.PROGRESS, 'readonly');
      const req = tx.objectStore(STORES.PROGRESS).getAll();
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = () => resolve([]);
    });
  },

  // Recommendations Cache
  async cacheRecommendations(recommendations) {
    if (!Array.isArray(recommendations)) return;
    const db = await openDB();
    if (!db) return;
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.RECOMMENDATIONS, 'readwrite');
      tx.objectStore(STORES.RECOMMENDATIONS).put({
        cacheKey: 'latest',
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
    return new Promise((resolve) => {
      const tx = db.transaction(STORES.RECOMMENDATIONS, 'readonly');
      const req = tx.objectStore(STORES.RECOMMENDATIONS).get('latest');
      req.onsuccess = () => resolve(req.result?.items || []);
      req.onerror = () => resolve([]);
    });
  },

  // Clear all
  async clearAllOfflineData() {
    const db = await openDB();
    if (!db) return;
    const tx = db.transaction([STORES.LESSONS, STORES.COURSES], 'readwrite');
    tx.objectStore(STORES.LESSONS).clear();
    tx.objectStore(STORES.COURSES).clear();
    window.dispatchEvent(new Event('offlinelessonschanged'));
  }
};
