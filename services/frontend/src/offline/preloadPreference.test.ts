import { afterEach, expect, test, vi } from "vitest";
import {
  readPreloadPreference,
  savePreloadPreference,
} from "./preloadPreference";
afterEach(() => vi.unstubAllGlobals());
test("preloading remembers explicit enable and disable choices", () => {
  const values = new Map<string, string>();
  vi.stubGlobal("localStorage", {
    getItem: (key: string) => values.get(key) ?? null,
    setItem: (key: string, value: string) => values.set(key, value),
  });
  expect(readPreloadPreference()).toBe(true);
  savePreloadPreference(false);
  expect(readPreloadPreference()).toBe(false);
  savePreloadPreference(true);
  expect(readPreloadPreference()).toBe(true);
});
test("blocked storage cannot prevent playback or preference changes in memory", () => {
  vi.stubGlobal("localStorage", {
    getItem: () => {
      throw new Error("Blocked");
    },
    setItem: () => {
      throw new Error("Blocked");
    },
  });
  expect(readPreloadPreference()).toBe(true);
  expect(() => savePreloadPreference(false)).not.toThrow();
});
