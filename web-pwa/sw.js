const CACHE_NAME = "creaslive-pwa-v22";
const SHELL_ASSETS = [
  "./",
  "./index.html",
  "./styles.css",
  "./app.js",
  "./i18n.js",
  "./engine.js",
  "./tournaments.js",
  "./charts.js",
  "./storage.js",
  "./modals.js",
  "./firebase-config.js",
  "./manifest.json",
  "./icons/apple-touch-icon.png",
  "./icons/icon-192.png",
  "./icons/icon-512.png",
  "./images/img_match_pitch.jpg",
  "./images/img_stadium_stream.jpg",
  "./images/img_profile_banner.jpg",
  "./images/img_six_emblem.jpg",
  "./fonts/barlow_condensed.ttf",
  "./fonts/plus_jakarta_sans.ttf",
  "./fonts/jetbrains_mono.ttf"
];

const STATIC_EXT_RX = /\.(?:png|jpg|jpeg|webp|svg|ttf|woff2?)$/i;

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(SHELL_ASSETS))
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((key) => key !== CACHE_NAME)
          .map((key) => caches.delete(key))
      )
    )
  );
  self.clients.claim();
});

self.addEventListener("fetch", (event) => {
  const req = event.request;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin || req.method !== "GET") {
    return;
  }

  // Static media & fonts: Cache-First for instant load
  if (STATIC_EXT_RX.test(url.pathname)) {
    event.respondWith(
      caches.match(req).then((cached) => {
        if (cached) return cached;
        return fetch(req).then((res) => {
          if (res && res.ok) {
            const copy = res.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(req, copy));
          }
          return res;
        });
      })
    );
    return;
  }

  // App shell (HTML/JS/CSS/manifest): Network-First so pushed updates show immediately, offline fallback to cache
  event.respondWith(
    fetch(req)
      .then((res) => {
        if (res && res.ok) {
          const copy = res.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(req, copy));
        }
        return res;
      })
      .catch(() => caches.match(req).then((cached) => cached || caches.match("./index.html")))
  );
});
