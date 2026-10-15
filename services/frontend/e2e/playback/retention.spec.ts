import { expect, test } from "@playwright/test";
import { detail, mockAPI } from "../catalog/fixture";

test("pré-carregamentos assistidos expiram após 48h e downloads definitivos permanecem", async ({
  page,
  context,
}) => {
  await mockAPI(page);
  await page.goto("/");
  const result = await page.evaluate(async (detail) => {
    const databasePath = "/src/offline/database.ts";
    const retentionPath = "/src/offline/retention.ts";
    const { put, entries, database } = await import(databasePath);
    const { markWatched } = await import(retentionPath);
    const now = Date.now();
    const ttl = 48 * 60 * 60 * 1000;
    for (let number = 1; number <= 4; number++) {
      const episode = {
        ...detail.episodes[0],
        sid: `retention:${number}`,
        number,
      };
      await put({
        sid: episode.sid,
        detail,
        episode,
        pinned: number === 2,
        updated: now,
        bytes: 7,
        main: "video.mp4",
        subtitle: "",
        hls: false,
        files: { "video.mp4": new Blob(["fixture"]) },
      });
    }
    await markWatched("retention:1", now);
    await markWatched("retention:1", now + 1000);
    await markWatched("retention:2", now);
    await markWatched("retention:3", now + 1000);
    const before = (await entries(now + ttl - 1)).map(
      (entry: { sid: string }) => entry.sid,
    );
    const atDeadline = (await entries(now + ttl)).map(
      (entry: { sid: string }) => entry.sid,
    );
    const third = (await entries(now + ttl)).find(
      (entry: { sid: string }) => entry.sid === "retention:3",
    );
    const db = await database();
    const bundle = await new Promise<object>((resolve) => {
      const request = db
        .transaction("bundles")
        .objectStore("bundles")
        .get("retention:3");
      request.onsuccess = () => resolve(request.result);
    });
    await put({ ...bundle, ...third, pinned: true });
    const after = (await entries(now + ttl + 2000)).map(
      (entry: { sid: string }) => entry.sid,
    );
    const removedFile = await new Promise<boolean>((resolve) => {
      const request = db
        .transaction("bundles")
        .objectStore("bundles")
        .get("retention:1");
      request.onsuccess = () => resolve(!request.result);
    });
    return { before, atDeadline, after, removedFile };
  }, detail);
  expect(result.before).toEqual([
    "retention:1",
    "retention:2",
    "retention:3",
    "retention:4",
  ]);
  expect(result.atDeadline).toEqual([
    "retention:2",
    "retention:3",
    "retention:4",
  ]);
  expect(result.after).toEqual(["retention:2", "retention:3", "retention:4"]);
  expect(result.removedFile).toBe(true);
  await context.setOffline(true);
  await page.evaluate(async () => {
    const path = "/src/offline/retention.ts";
    const { markWatched } = await import(path);
    await markWatched("offline-completion");
    const db = await new Promise<IDBDatabase>((resolve) => {
      const opening = indexedDB.open("narto-offline", 2);
      opening.onsuccess = () => resolve(opening.result);
    });
    const request = db
      .transaction("watched")
      .objectStore("watched")
      .get("offline-completion");
    const value = await new Promise<{ watchedAt: number }>((resolve) => {
      request.onsuccess = () => resolve(request.result);
    });
    if (!value.watchedAt)
      throw new Error("Offline completion was not persisted");
    db.close();
  });
});

test("a migração IndexedDB conserva downloads da versão anterior", async ({
  page,
}) => {
  await page.route("**/", (route) =>
    route.fulfill({
      contentType: "text/html",
      body: "<!doctype html><html></html>",
    }),
  );
  await page.goto("/");
  await page.evaluate(async () => {
    const db = await new Promise<IDBDatabase>((resolve) => {
      const opening = indexedDB.open("narto-offline", 1);
      opening.onupgradeneeded = () => {
        opening.result.createObjectStore("entries", { keyPath: "sid" });
        opening.result.createObjectStore("bundles", { keyPath: "sid" });
      };
      opening.onsuccess = () => resolve(opening.result);
    });
    await new Promise<void>((resolve) => {
      const tx = db.transaction(["entries", "bundles"], "readwrite");
      tx.objectStore("entries").put({ sid: "old-download", pinned: true });
      tx.objectStore("bundles").put({
        sid: "old-download",
        pinned: true,
        files: { "video.mp4": new Blob(["preserved"]) },
      });
      tx.oncomplete = () => resolve();
    });
    db.close();
  });
  await page.unroute("**/");
  await mockAPI(page);
  await page.reload();
  const preserved = await page.evaluate(async () => {
    const path = "/src/offline/database.ts";
    const { bundle, database } = await import(path);
    const value = await bundle("old-download");
    const db = await database();
    return {
      version: db.version,
      pinned: value.pinned,
      data: await value.files["video.mp4"].text(),
    };
  });
  expect(preserved).toEqual({ version: 2, pinned: true, data: "preserved" });
});
