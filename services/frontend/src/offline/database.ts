import { expiredPreload } from "./retentionPolicy";
import type { Detail, Episode } from "../catalog/contracts";
export interface Entry {
  sid: string;
  detail: Detail;
  episode: Episode;
  pinned: boolean;
  updated: number;
  watchedAt?: number;
  bytes: number;
  main: string;
  subtitle: string;
  hls: boolean;
}
export interface Bundle extends Entry {
  files: Record<string, Blob>;
}
let connection: Promise<IDBDatabase> | undefined;
export function database() {
  return (connection ??= new Promise<IDBDatabase>((resolve, reject) => {
    const opening = indexedDB.open("narto-offline", 2);
    opening.onupgradeneeded = () => {
      for (const store of ["entries", "bundles", "watched"])
        if (!opening.result.objectStoreNames.contains(store))
          opening.result.createObjectStore(store, { keyPath: "sid" });
    };
    opening.onsuccess = () => resolve(opening.result);
    opening.onerror = () => {
      connection = undefined;
      reject(opening.error);
    };
  }));
}
async function read<T>(store: string, sid?: string): Promise<T> {
  const db = await database();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(store, "readonly");
    const request = sid
      ? tx.objectStore(store).get(sid)
      : tx.objectStore(store).getAll();
    request.onsuccess = () => resolve(request.result as T);
    request.onerror = () => reject(request.error);
  });
}
export async function entries(now = Date.now()) {
  const all = await read<Entry[]>("entries");
  const expired = all.filter((entry) => expiredPreload(entry, now));
  if (!expired.length) return all;
  await Promise.all(expired.map((entry) => remove(entry.sid, true, now)));
  return read<Entry[]>("entries");
}
export async function offlineEntry(sid: string) {
  const value = await read<Entry | undefined>("entries", sid);
  if (value && expiredPreload(value)) {
    await remove(sid, true, Date.now());
    return read<Entry | undefined>("entries", sid);
  }
  return value;
}
export async function bundle(sid: string) {
  const value = await read<Bundle | undefined>("bundles", sid);
  if (value && expiredPreload(value)) {
    await remove(sid, true, Date.now());
    return read<Bundle | undefined>("bundles", sid);
  }
  return value;
}
export async function put(value: Bundle) {
  const entry: Entry = {
    sid: value.sid,
    detail: value.detail,
    episode: value.episode,
    pinned: value.pinned,
    updated: value.updated,
    watchedAt: value.watchedAt,
    bytes: value.bytes,
    main: value.main,
    subtitle: value.subtitle,
    hls: value.hls,
  };
  const db = await database();
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(["entries", "bundles", "watched"], "readwrite");
    const previous = tx.objectStore("entries").get(value.sid);
    previous.onsuccess = () => {
      const pinned = value.pinned || previous.result?.pinned === true;
      const watched = tx.objectStore("watched").get(value.sid);
      watched.onsuccess = () => {
        const watchedAt =
          watched.result?.watchedAt ??
          previous.result?.watchedAt ??
          value.watchedAt;
        tx.objectStore("entries").put({ ...entry, pinned, watchedAt });
        tx.objectStore("bundles").put({ ...value, pinned, watchedAt });
      };
    };
    tx.oncomplete = () => resolve();
    tx.onabort = () => reject(tx.error);
    tx.onerror = () => reject(tx.error);
  });
  window.dispatchEvent(new Event("narto-downloads"));
}
export async function remove(
  sid: string,
  temporaryOnly = false,
  expiredAt?: number,
) {
  const db = await database();
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(["entries", "bundles"], "readwrite");
    const previous = tx.objectStore("entries").get(sid);
    previous.onsuccess = () => {
      if (temporaryOnly && previous.result?.pinned) return;
      if (
        expiredAt !== undefined &&
        (!previous.result || !expiredPreload(previous.result, expiredAt))
      )
        return;
      tx.objectStore("entries").delete(sid);
      tx.objectStore("bundles").delete(sid);
    };
    tx.oncomplete = () => resolve();
    tx.onabort = () => reject(tx.error);
  });
  window.dispatchEvent(new Event("narto-downloads"));
}
export async function reserve(bytes: number, sid: string) {
  const estimate = await navigator.storage?.estimate();
  const quota = estimate?.quota ?? 1 << 30;
  const limit = Math.min(1 << 30, quota * 0.7);
  const all = (await entries()).filter((e) => e.sid !== sid);
  let used = all.reduce((n, e) => n + e.bytes, 0);
  for (const entry of all
    .filter((e) => !e.pinned)
    .sort((a, b) => a.updated - b.updated)) {
    if (used + bytes <= limit) break;
    await remove(entry.sid, true);
    used -= entry.bytes;
  }
  if (used + bytes > limit || (estimate?.usage ?? 0) + bytes > quota * 0.95)
    throw new Error(
      "Espaço insuficiente. Remove alguns downloads para continuar.",
    );
}
