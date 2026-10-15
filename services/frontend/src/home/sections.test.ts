import { expect, test } from "vitest";
import {
  continuing,
  offlineSeries,
  homeGenres,
  recentHistory,
} from "./sections";
import type { LibraryEntry } from "../catalog/contracts";
import type { Entry } from "../offline/database";
import { detail } from "../../e2e/catalog/fixture";
const entry = (
  sid: string,
  number: number,
  completed: boolean,
  date: string,
): LibraryEntry => ({
  series: { ...detail, sid, episode_count: 4 },
  episode_sid: `episode:${sid}:${number}`,
  episode_number: number,
  position: 20,
  duration: 100,
  completed,
  updated_at: date,
  followed: false,
});
test("continue shelves use the latest entry and omit entirely completed series", () => {
  const values = continuing([
    entry("one", 1, false, "2026-10-14"),
    entry("one", 2, true, "2026-10-15"),
    entry("two", 1, false, "2026-10-14"),
    entry("two", 4, true, "2026-10-15"),
    entry("three", 3, false, "2026-10-16"),
  ]);
  expect(values.map((value) => value.series.sid)).toEqual(["three", "one"]);
  expect(values[1].episode_number).toBe(2);
});
test("history keeps finished stories, deduplicates recent progress and omits follow-only", () => {
  expect(
    recentHistory([
      entry("one", 1, false, "2026-10-14"),
      entry("one", 4, true, "2026-10-15"),
      {
        ...entry("two", 0, false, "2026-10-16"),
        episode_sid: "",
        followed: true,
      },
    ]).map((value) => value.episode_number),
  ).toEqual([4]);
});
test("offline series group complete indexed bundles and separate pinned files", () => {
  const saved = (number: number, pinned: boolean): Entry => ({
    sid: `episode:${number}`,
    detail,
    episode: { ...detail.episodes[0], number },
    pinned,
    updated: number,
    bytes: 1024,
    main: "video.mp4",
    subtitle: "",
    hls: false,
  });
  const values = [saved(3, true), saved(2, true), saved(4, false)];
  expect(
    offlineSeries(values, true).map((value) => [
      value.count,
      value.entry.episode.number,
    ]),
  ).toEqual([[2, 2]]);
  expect(offlineSeries(values, false)[0].count).toBe(1);
  expect(homeGenres(["Vingança", "Romance", "Drama", "Outro"])).toEqual([
    "Romance",
    "Vingança",
    "Drama",
  ]);
});
test("near-finished episodes advance, while unstarted followed stories stay out", () => {
  const nearlyFinished = {
    ...entry("one", 3, false, "2026-10-15"),
    position: 95,
  };
  const done = {
    ...nearlyFinished,
    series: { ...nearlyFinished.series, sid: "two" },
    episode_number: 4,
  };
  const unstarted = {
    ...entry("three", 1, false, "2026-10-16"),
    episode_sid: "",
    followed: true,
  };
  expect(continuing([done, unstarted, nearlyFinished])).toEqual([
    { ...nearlyFinished, completed: true },
  ]);
});
