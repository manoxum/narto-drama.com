import { afterEach, expect, test, vi } from "vitest";
import { nextEpisodes, wifiAllowed } from "./network";
afterEach(() => vi.unstubAllGlobals());
test("preloading never treats cellular or unknown networks as Wi-Fi", () => {
  vi.stubGlobal("navigator", {
    onLine: true,
    connection: { type: "cellular" },
  });
  expect(wifiAllowed(true)).toBe(false);
  for (const type of ["none", "bluetooth", "wimax"]) {
    vi.stubGlobal("navigator", { onLine: true, connection: { type } });
    expect(wifiAllowed(true)).toBe(false);
  }
  vi.stubGlobal("navigator", { onLine: true });
  expect(wifiAllowed(false)).toBe(false);
  expect(wifiAllowed(true)).toBe(true);
  vi.stubGlobal("navigator", { onLine: false, connection: { type: "wifi" } });
  expect(wifiAllowed(true)).toBe(false);
});
test("only the next five playable episodes are prepared", () => {
  const episodes = Array.from({ length: 12 }, (_, i) => ({
    number: 12 - i,
    playable: i !== 7,
  }));
  expect(nextEpisodes(episodes, 3).map((e) => e.number)).toEqual([
    4, 6, 7, 8, 9,
  ]);
});
