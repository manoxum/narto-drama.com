import { expect, test } from "vitest";
import { resumeEpisode } from "./resumeEpisode";
import type { LibraryEntry } from "../catalog/contracts";
import { detail } from "../../e2e/catalog/fixture";
test("episodes awaiting public renewal remain selectable when HTML has no playable media", () => {
  const episodes = detail.episodes.map((episode) => ({
    ...episode,
    playable: false,
  }));
  expect(resumeEpisode(episodes)?.number).toBe(1);
  expect(resumeEpisode([])).toBeUndefined();
});
test("resumption matches history and moves past completed or unavailable episodes", () => {
  const episodes = [1, 2, 3, 4].map((number) => ({
    ...detail.episodes[0],
    sid: `episode:${number}`,
    number,
    playable: number !== 3,
  }));
  const entry: LibraryEntry = {
    series: detail,
    followed: false,
    episode_sid: "episode:2",
    episode_number: 2,
    position: 20,
    duration: 100,
    completed: false,
    updated_at: "2026-10-15",
  };
  expect(resumeEpisode(episodes, entry)?.number).toBe(2);
  expect(resumeEpisode(episodes, { ...entry, completed: true })?.number).toBe(
    4,
  );
  expect(resumeEpisode(episodes, { ...entry, position: 96 })?.number).toBe(4);
  expect(
    resumeEpisode(episodes, {
      ...entry,
      completed: true,
      episode_sid: "episode:4",
      episode_number: 4,
    })?.number,
  ).toBe(4);
  expect(resumeEpisode(episodes)?.number).toBe(1);
});
