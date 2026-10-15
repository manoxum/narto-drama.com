import { expect, test } from "vitest";
import { expiredPreload, watchedRetentionMs } from "./retentionPolicy";
test("only completed temporary downloads expire at forty-eight hours", () => {
  const entry = { pinned: false, watchedAt: 1000 };
  const deadline = entry.watchedAt + watchedRetentionMs;
  expect(expiredPreload(entry, deadline - 1)).toBe(false);
  expect(expiredPreload(entry, deadline)).toBe(true);
  expect(expiredPreload({ ...entry, pinned: true }, deadline + 1)).toBe(false);
  expect(expiredPreload({ pinned: false }, deadline + 1)).toBe(false);
  expect(expiredPreload(entry, 0)).toBe(false);
});
