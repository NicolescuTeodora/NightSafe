// Service worker: makes NightSafe installable and keeps the app shell available offline.
// Pages and scripts are fetched from the network first, so changes show up right away.
// API calls and the live WebSocket are never cached (they carry personal data).

const CACHE = "nightsafe-v4";
const SHELL = [
  "/login.html", "/index.html", "/profil.html", "/urmarire.html", "/admin.html", "/locuri-nesigure.html",
  "/css/style.css",
  "/js/common.js", "/js/login.js", "/js/app.js", "/js/profil.js", "/js/urmarire.js", "/js/admin.js",
  "/js/locuri-nesigure.js",
  "/icons/icon-192.png", "/icons/apple-touch-icon.png"
];

self.addEventListener("install", event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL)));
  self.skipWaiting();
});

self.addEventListener("activate", event => {
  event.waitUntil(caches.keys().then(keys =>
    Promise.all(keys.filter(key => key !== CACHE).map(key => caches.delete(key)))));
  self.clients.claim();
});

self.addEventListener("fetch", event => {
  const url = new URL(event.request.url);
  const isOwnStaticFile = url.origin === location.origin && event.request.method === "GET"
    && !url.pathname.startsWith("/api/") && !url.pathname.startsWith("/ws/");
  if (!isOwnStaticFile) return;

  event.respondWith(
    fetch(event.request)
      .then(response => {
        if (response.ok) {
          const copy = response.clone();
          caches.open(CACHE).then(cache => cache.put(event.request, copy));
        }
        return response;
      })
      .catch(() => caches.match(event.request).then(cached => cached || offlinePage()))
  );
});

function offlinePage() {
  return new Response(
    "<!DOCTYPE html><meta charset='utf-8'><meta name='viewport' content='width=device-width'>"
    + "<body style='font-family:system-ui;padding:40px;text-align:center'>"
    + "<h2>NightSafe</h2><p>Nu ai conexiune la internet.</p><p>În caz de urgență sună la <a href='tel:112'>112</a>.</p>",
    { headers: { "Content-Type": "text/html; charset=utf-8" } });
}
