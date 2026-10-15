/* global self, caches, URL, fetch, Response */
const VERSION = "narto-shell-__NARTO_VERSION__";
const FILES = "__NARTO_FILES__";
self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(VERSION)
      .then((cache) => cache.addAll(FILES))
      .then(() => self.skipWaiting()),
  );
});
self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key.startsWith("narto-shell-") && key !== VERSION)
            .map((key) => caches.delete(key)),
        ),
      )
      .then(() => self.clients.claim()),
  );
});
self.addEventListener("fetch", (event) => {
  const request = event.request,
    url = new URL(request.url);
  if (
    request.method !== "GET" ||
    url.origin !== self.location.origin ||
    url.pathname.startsWith("/api/media/")
  )
    return;
  const publicMetadata = /^\/api\/(catalog|series\/|tags|facets)/.test(
    url.pathname,
  );
  if (url.pathname.startsWith("/api/") && !publicMetadata) return;
  event.respondWith(
    (async () => {
      const cache = await caches.open(VERSION);
      if (url.pathname.startsWith("/assets/")) {
        const cached = await cache.match(request);
        if (cached) return cached;
      }
      try {
        const response = await fetch(request);
        if (response.ok) await cache.put(request, response.clone());
        return response;
      } catch {
        const cached = await cache.match(request);
        if (cached) return cached;
        if (request.mode === "navigate") {
          const shell = await cache.match("/");
          if (shell) return shell;
        }
        return new Response("Sem ligação", { status: 503 });
      }
    })(),
  );
});
