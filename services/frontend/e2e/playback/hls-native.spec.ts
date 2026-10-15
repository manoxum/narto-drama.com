import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

test("mantém HLS nativo quando o navegador não oferece MSE", async ({
  page,
}) => {
  await mockAPI(page);
  await page.addInitScript(() => {
    Object.defineProperty(window, "MediaSource", {
      value: undefined,
      configurable: true,
    });
    Object.defineProperty(window, "ManagedMediaSource", {
      value: undefined,
      configurable: true,
    });
    Object.defineProperty(window, "WebKitMediaSource", {
      value: undefined,
      configurable: true,
    });
  });
  await page.route("**/api/episodes/**/stream", (route) =>
    route.fulfill({
      json: {
        url: "/__native_hls__/index.m3u8",
        subtitle: "",
        hls: true,
        expires_at: "2099-01-01T00:00:00Z",
      },
    }),
  );
  await page.route("**/__native_hls__/*", async (route) => {
    const name = new URL(route.request().url()).pathname.split("/").at(-1)!;
    if (
      ![
        "index.m3u8",
        "segment0.mpegts",
        "segment1.mpegts",
        "segment2.mpegts",
        "segment3.mpegts",
      ].includes(name)
    ) {
      await route.abort();
      return;
    }
    await route.fulfill({
      contentType: name.endsWith(".m3u8")
        ? "application/vnd.apple.mpegurl"
        : "video/mp2t",
      body: await readFile(new URL(`./testdata/hls/${name}`, import.meta.url)),
    });
  });
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await expect
    .poll(() =>
      page
        .locator("video")
        .evaluate((v) => (v as HTMLVideoElement).currentTime),
    )
    .toBeGreaterThan(1);
  await expect(page.getByRole("alert")).not.toBeVisible();
});
