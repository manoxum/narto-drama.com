import { describe, expect, it } from "vitest";
import { EpisodeSwipe } from "./episodeSwipe";

describe("episode swipe", () => {
  it.each([
    [0, -90, 1],
    [10, 90, -1],
    [0, -55, 0],
    [0, 0, 0],
    [90, -70, 0],
    [50, -60, 0],
  ])("maps displacement %s/%s to %s", (x, y, expected) => {
    const swipe = new EpisodeSwipe();
    swipe.begin({ x: 100, y: 200 });
    expect(swipe.end({ x: 100 + x, y: 200 + y })).toBe(expected);
    expect(swipe.end({ x: 100 + x, y: 200 + y })).toBe(0);
  });

  it("locks horizontal gestures and cancels interrupted touches", () => {
    const swipe = new EpisodeSwipe();
    swipe.begin({ x: 0, y: 0 });
    expect(swipe.move({ x: 30, y: 5 })).toBe(false);
    expect(swipe.end({ x: 30, y: -100 })).toBe(0);
    swipe.begin({ x: 0, y: 0 });
    expect(swipe.move({ x: 0, y: -70 })).toBe(true);
    swipe.cancel();
    expect(swipe.end({ x: 0, y: -100 })).toBe(0);
  });
});
