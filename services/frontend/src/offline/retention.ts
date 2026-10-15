import { database, entries } from "./database";

/** Persist completion locally even when the server cannot save progress. */
export async function markWatched(sid: string, now = Date.now()) {
  const db = await database();
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(["watched", "entries", "bundles"], "readwrite");
    const watched = tx.objectStore("watched").get(sid);
    watched.onsuccess = () => {
      if (watched.result?.watchedAt) return;
      const watchedAt = watched.result?.watchedAt ?? now;
      tx.objectStore("watched").put({ sid, watchedAt });
      for (const name of ["entries", "bundles"]) {
        const request = tx.objectStore(name).get(sid);
        request.onsuccess = () => {
          if (request.result)
            tx.objectStore(name).put({ ...request.result, watchedAt });
        };
      }
    };
    tx.oncomplete = () => resolve();
    tx.onabort = () => reject(tx.error);
    tx.onerror = () => reject(tx.error);
  });
}
export function installRetention() {
  const clean = () => void entries().catch(() => {});
  clean();
  const timer = window.setInterval(clean, 60_000);
  window.addEventListener("focus", clean);
  document.addEventListener("visibilitychange", clean);
  return () => {
    clearInterval(timer);
    window.removeEventListener("focus", clean);
    document.removeEventListener("visibilitychange", clean);
  };
}
