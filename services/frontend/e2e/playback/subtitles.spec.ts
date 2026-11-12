import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { detail, mockAPI } from "../catalog/fixture";

test("legendas carregam, ligam/desligam e conservam a escolha entre episódios", async ({
  page,
}) => {
  await mockAPI(page);
  const clip = await readFile(new URL("./testdata/clip.mp4", import.meta.url));
  await page.route("**/__test__/clip.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.route("**/__test__/subtitles.vtt", (route) =>
    route.fulfill({
      contentType: "text/vtt",
      body: "WEBVTT\n\n00:00.000 --> 00:59.000\nLegenda de teste\n",
    }),
  );
  await page.route("**/api/episodes/**/stream", (route) =>
    route.fulfill({
      json: {
        url: "/__test__/clip.mp4",
        subtitle: "/__test__/subtitles.vtt",
        hls: false,
      },
    }),
  );
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  const video = page.locator("video");
  const toggle = page.getByRole("button", { name: "Legendas", exact: true });
  await expect(toggle).toBeEnabled();
  await expect
    .poll(() =>
      video.evaluate(
        (v) => (v as HTMLVideoElement).textTracks[0]?.activeCues?.length ?? 0,
      ),
    )
    .toBeGreaterThan(0);
  await toggle.click();
  await expect(toggle).toHaveAttribute("aria-pressed", "false");
  await expect
    .poll(() =>
      video.evaluate((v) => (v as HTMLVideoElement).textTracks[0]?.mode),
    )
    .toBe("disabled");
  await page
    .getByRole("button", { name: "Próximo episódio", exact: true })
    .click();
  await expect
    .poll(() =>
      video.evaluate((v) => (v as HTMLVideoElement).textTracks[0]?.mode),
    )
    .toBe("disabled");
  await expect(toggle).toHaveAttribute("aria-pressed", "false");
  await toggle.click();
  await expect
    .poll(() =>
      video.evaluate((v) => (v as HTMLVideoElement).textTracks[0]?.mode),
    )
    .toBe("showing");
  await expect
    .poll(() =>
      video.evaluate(
        (v) => (v as HTMLVideoElement).textTracks[0]?.activeCues?.length ?? 0,
      ),
    )
    .toBeGreaterThan(0);
});

test("um vídeo guardado antigo recebe só a legenda e conserva-a sem rede", async ({
  page,
  context,
}) => {
  await mockAPI(page);
  const clip = await readFile(new URL("./testdata/clip.mp4", import.meta.url));
  let lookups = 0;
  await page.route("**/api/episodes/**/subtitles", (route) => {
    lookups++;
    return route.fulfill({ json: { subtitle: "/__test__/repair.vtt" } });
  });
  await page.route("**/__test__/repair.vtt", (route) =>
    route.fulfill({
      contentType: "text/vtt",
      body: "WEBVTT\n\n00:00.000 --> 00:59.000\nLegenda recuperada\n",
    }),
  );
  await page.goto("/");
  await page.evaluate(
    async ({ clip, detail }) => {
      const db = await new Promise<IDBDatabase>((resolve, reject) => {
        const request = indexedDB.open("narto-offline", 2);
        request.onupgradeneeded = () => {
          for (const name of ["entries", "bundles", "watched"])
            if (!request.result.objectStoreNames.contains(name))
              request.result.createObjectStore(name, { keyPath: "sid" });
        };
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error);
      });
      const bytes = Uint8Array.from(atob(clip), (v) => v.charCodeAt(0));
      const entry = {
        sid: detail.episodes[0].sid,
        detail,
        episode: detail.episodes[0],
        pinned: true,
        updated: 123456,
        watchedAt: 123456,
        bytes: bytes.length,
        main: "video.mp4",
        subtitle: "",
        hls: false,
      };
      await new Promise<void>((resolve, reject) => {
        const tx = db.transaction(["entries", "bundles"], "readwrite");
        tx.objectStore("entries").put(entry);
        tx.objectStore("bundles").put({
          ...entry,
          files: { "video.mp4": new Blob([bytes], { type: "video/mp4" }) },
        });
        tx.oncomplete = () => resolve();
        tx.onerror = () => reject(tx.error);
      });
      db.close();
    },
    { clip: clip.toString("base64"), detail },
  );
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  const video = page.locator("video");
  await expect
    .poll(() =>
      video.evaluate(
        (v) => (v as HTMLVideoElement).textTracks[0]?.activeCues?.length ?? 0,
      ),
    )
    .toBeGreaterThan(0);
  await expect
    .poll(() =>
      page.evaluate(async () => {
        const db = await new Promise<IDBDatabase>((resolve) => {
          const r = indexedDB.open("narto-offline", 2);
          r.onsuccess = () => resolve(r.result);
        });
        return new Promise<string>((resolve) => {
          const r = db
            .transaction("entries")
            .objectStore("entries")
            .get("episode:mafia:1");
          r.onsuccess = () => {
            const e = r.result;
            db.close();
            resolve(
              JSON.stringify([e.subtitle, e.pinned, e.updated, e.watchedAt]),
            );
          };
        });
      }),
    )
    .toBe(JSON.stringify(["subtitle.vtt", true, 123456, 123456]));
  const before = lookups;
  await context.setOffline(true);
  // Re-materialize the stored bundle through the same public entry point as playback.
  expect(
    await page.evaluate(async () => {
      const module = "/src/offline/localStream.ts";
      const { localStream } = await import(module);
      const local = await localStream("episode:mafia:1");
      try {
        return [
          local.stream.url.startsWith("blob:"),
          local.stream.subtitle.startsWith("blob:"),
          (await (await fetch(local.stream.subtitle)).text()).includes(
            "Legenda recuperada",
          ),
        ];
      } finally {
        local.release();
      }
    }),
  ).toEqual([true, true, true]);
  expect(lookups).toBe(before);
  expect(
    await video.evaluate((v) => (v as HTMLVideoElement).currentSrc),
  ).toMatch(/^blob:/);
});
