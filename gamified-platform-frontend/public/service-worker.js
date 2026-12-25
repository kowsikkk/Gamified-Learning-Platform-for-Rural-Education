// Progressive Web App Service Worker (v2) for EduQuest Rural Education Platform
// Cache Policy:
// - App Shell / Navigation: Network-first with /index.html offline fallback.
// - Static Assets (.js, .css, images, icons): Cache-first with background freshness.
// - Dynamic & Sensitive APIs (/student/, /teacher/, /parent/, /admin/, /notifications/, /api/, /login, /leaderboard):
//   NEVER cached by Service Worker (offline student data lives strictly in user-scoped IndexedDB).

const CACHE_NAME = 'eduquest-pwa-v2';
const STATIC_ASSETS = [
  '/',
  '/index.html',
  '/manifest.json',
  '/favicon.ico',
  '/logo192.png',
  '/logo512.png'
];

const API_PATH_PREFIXES = [
  '/student/',
  '/teacher/',
  '/parent/',
  '/admin/',
  '/notifications',
  '/api/',
  '/login',
  '/leaderboard'
];

const isApiRequest = (url) => {
  try {
    const parsed = new URL(url);
    return API_PATH_PREFIXES.some((prefix) => parsed.pathname.startsWith(prefix));
  } catch {
    return false;
  }
};

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => cache.addAll(STATIC_ASSETS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.map((key) => (key !== CACHE_NAME ? caches.delete(key) : null))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET' || isApiRequest(event.request.url)) {
    return;
  }

  // SPA Navigation: Network-first so app updates deploy cleanly, falling back to cached shell when offline
  if (event.request.mode === 'navigate') {
    event.respondWith(
      fetch(event.request)
        .then((response) => {
          if (response && response.status === 200 && response.type === 'basic') {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put('/index.html', copy));
          }
          return response;
        })
        .catch(() => caches.match('/index.html'))
    );
    return;
  }

  // Static assets: Cache-first for low-bandwidth rural networks
  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin) {
    return;
  }

  event.respondWith(
    caches.match(event.request).then((cachedResponse) => {
      if (cachedResponse) {
        return cachedResponse;
      }
      return fetch(event.request).then((networkResponse) => {
        if (!networkResponse || networkResponse.status !== 200 || networkResponse.type !== 'basic') {
          return networkResponse;
        }
        const responseToCache = networkResponse.clone();
        caches.open(CACHE_NAME).then((cache) => cache.put(event.request, responseToCache));
        return networkResponse;
      });
    })
  );
});
