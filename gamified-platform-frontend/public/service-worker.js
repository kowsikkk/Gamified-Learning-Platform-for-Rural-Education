// Progressive Web App Service Worker (v3) for EduQuest Rural Education Platform
// Cache Policy:
// - App Shell / Navigation: Network-first with /index.html offline fallback.
// - Static Assets (.js, .css, images, icons): Cache-first with background freshness.
// - Health, readiness, auth, and protected APIs: ALWAYS bypass Service Worker cache.
//   Offline student data lives strictly in user-scoped IndexedDB (untouched on cache upgrades).

const CACHE_NAME = 'eduquest-pwa-v3';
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
  '/leaderboard',
  '/health'
];

const isApiOrHealthRequest = (url) => {
  try {
    const parsed = new URL(url);
    return API_PATH_PREFIXES.some((prefix) => parsed.pathname.startsWith(prefix));
  } catch {
    return true;
  }
};

const isCacheableHtmlShell = (response) => {
  if (!response || response.status !== 200 || response.type !== 'basic') {
    return false;
  }
  const contentType = response.headers.get('content-type') || '';
  if (!contentType.toLowerCase().includes('text/html')) {
    return false;
  }
  return true;
};

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => cache.addAll(STATIC_ASSETS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  // Only delete outdated Cache Storage entries; never touch IndexedDB user data.
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.map((key) => (key !== CACHE_NAME ? caches.delete(key) : null))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') {
    return;
  }

  let parsedUrl;
  try {
    parsedUrl = new URL(request.url);
  } catch {
    return;
  }

  // Always bypass Service Worker cache for cross-origin calls (e.g., Render backend) and API/health endpoints.
  if (parsedUrl.origin !== self.location.origin || isApiOrHealthRequest(request.url)) {
    return;
  }

  // SPA Navigation: Network-first so updates deploy cleanly, falling back to cached app shell when offline.
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (isCacheableHtmlShell(response)) {
            const copy = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put('/index.html', copy));
          }
          return response;
        })
        .catch(() => caches.match('/index.html'))
    );
    return;
  }

  // Static assets: Cache-first for low-bandwidth rural networks.
  event.respondWith(
    caches.match(request).then((cachedResponse) => {
      if (cachedResponse) {
        return cachedResponse;
      }
      return fetch(request).then((networkResponse) => {
        if (!networkResponse || networkResponse.status !== 200 || networkResponse.type !== 'basic') {
          return networkResponse;
        }
        const cacheControl = (networkResponse.headers.get('cache-control') || '').toLowerCase();
        if (cacheControl.includes('no-store')) {
          return networkResponse;
        }
        const responseToCache = networkResponse.clone();
        caches.open(CACHE_NAME).then((cache) => cache.put(request, responseToCache));
        return networkResponse;
      });
    })
  );
});
