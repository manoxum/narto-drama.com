import { afterEach, expect, test, vi } from "vitest";
import { download } from "./download";
import { detail } from "../../e2e/catalog/fixture";

const mocks = vi.hoisted(() => ({ request: vi.fn(), put: vi.fn() }));
vi.mock("../catalog/api", () => ({ request: mocks.request }));
vi.mock("./database", () => ({
  bundle: async () => undefined,
  reserve: async () => {},
  put: mocks.put,
}));
afterEach(() => {
  vi.unstubAllGlobals();
  vi.clearAllMocks();
});

test("a reopened preload can replace an aborted transfer without requiring another toggle", async () => {
  const asset = {
    uid: "fixture",
    state: "ready",
    main: "video.mp4",
    bytes: 3,
    subtitle: "",
    hls: false,
    parts: [{ name: "video.mp4", mime: "video/mp4", size: 3 }],
  };
  mocks.request
    .mockImplementationOnce(
      (_path: string, options: { signal: AbortSignal }) =>
        new Promise((_resolve, reject) => {
          options.signal.addEventListener(
            "abort",
            () => reject(new DOMException("Cancelled", "AbortError")),
            { once: true },
          );
        }),
    )
    .mockResolvedValue(asset);
  vi.stubGlobal("fetch", async () => new Response("abc"));
  const controller = new AbortController();
  const first = download(
    detail,
    detail.episodes[0],
    false,
    controller.signal,
  ).catch((error) => error);
  await vi.waitFor(() => expect(mocks.request).toHaveBeenCalledOnce());
  controller.abort();
  const reopened = download(
    detail,
    detail.episodes[0],
    false,
    new AbortController().signal,
  );
  await expect(reopened).resolves.toBeUndefined();
  expect((await first).name).toBe("AbortError");
  expect(mocks.request).toHaveBeenCalledTimes(2);
  expect(mocks.put).toHaveBeenCalledOnce();
});
