import type { Page } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI, series } from "./fixture";
import type { Detail, LibraryEntry } from "../../src/catalog/contracts";

export async function homeFixture(page: Page) {
  await mockAPI(page);
  const stories = Array.from({ length: 10 }, (_, index): Detail => ({
    ...series,
    sid: `series:home-${index}`,
    slug: `home-${index}`,
    title: `História ${index}`,
    audio: index % 2 === 0 ? "dubbed" : "original",
    status: index % 2 === 0 ? "ongoing" : "completed",
    poster: `/__test__/poster-${index}.svg`,
    tags: [index % 2 === 0 ? "Romance" : "Vingança"],
    episode_count: 4,
    discovered_at: `2026-10-${String(15 - index).padStart(2, "0")}T00:00:00Z`,
    episodes: Array.from({ length: 4 }, (_, i) => ({
      sid: `episode:home-${index}:${i + 1}`,
      uid: `${index}-${i}`,
      number: i + 1,
      title: `Episódio ${i + 1}`,
      source_url: series.source_url,
      playable: true,
    })),
  }));
  const library: LibraryEntry[] = [0, 1, 2, 6].map((index) => ({
    series: stories[index],
    followed: index === 6,
    episode_sid:
      index === 6
        ? ""
        : stories[index].episodes[index === 0 ? 2 : index === 1 ? 1 : 3].sid,
    episode_number: index === 0 ? 3 : index === 1 ? 2 : index === 2 ? 4 : 0,
    position: index === 0 ? 1 : 100,
    duration: 100,
    completed: index !== 0,
    updated_at: `2026-10-15T0${9 - index}:00:00Z`,
  }));
  await page.route("**/api/library", (route) =>
    route.fulfill({ json: library }),
  );
  await page.route("**/api/catalog?**", (route) => {
    const p = new URL(route.request().url()).searchParams;
    const items = stories.filter(
      (item) =>
        (!p.get("audio") || item.audio === p.get("audio")) &&
        (!p.get("status") || item.status === p.get("status")) &&
        (!p.get("genre") || item.tags.includes(p.get("genre")!)) &&
        (!p.get("q") || item.title.includes(p.get("q")!)),
    );
    return route.fulfill({
      json: { items, total: items.length, page: 1, page_size: 24 },
    });
  });
  await page.route("**/api/series/**", (route) =>
    route.fulfill({
      json: stories.find((item) =>
        route.request().url().endsWith(encodeURIComponent(item.sid)),
      ),
    }),
  );
  await page.route("**/__test__/poster-*.svg", (route) => {
    const number = Number(
      route
        .request()
        .url()
        .match(/poster-(\d+)/)?.[1] ?? 0,
    );
    return route.fulfill({
      contentType: "image/svg+xml",
      body: `<svg xmlns="http://www.w3.org/2000/svg" width="300" height="400"><defs><linearGradient id="g" x2="1" y2="1"><stop stop-color="${number % 2 ? "#584931" : "#5e263c"}"/><stop offset="1" stop-color="#191922"/></linearGradient></defs><rect width="300" height="400" fill="url(#g)"/><circle cx="210" cy="120" r="100" fill="#fff" opacity=".05"/><text x="28" y="350" font-family="serif" font-size="110" fill="#ffffff" opacity=".5">${number + 1}</text></svg>`,
    });
  });
  const clip = await readFile(
    new URL("../playback/testdata/clip.mp4", import.meta.url),
  );
  await page.route("**/__test__/clip.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.goto("/");
  await page.evaluate(
    async ({ stories, video }) => {
      const path = "/src/offline/database.ts";
      const { put } = await import(path);
      const bytes = Uint8Array.from(atob(video), (character) =>
        character.charCodeAt(0),
      );
      for (const [index, number, pinned] of [
        [4, 2, true],
        [4, 3, true],
        [5, 1, false],
      ] as const) {
        const story = stories[index];
        const episode = story.episodes[number - 1];
        await put({
          sid: episode.sid,
          detail: story,
          episode,
          pinned,
          updated: Date.now(),
          bytes: bytes.length,
          main: "video.mp4",
          subtitle: "",
          hls: false,
          files: { "video.mp4": new Blob([bytes], { type: "video/mp4" }) },
        });
      }
    },
    { stories, video: clip.toString("base64") },
  );
}
