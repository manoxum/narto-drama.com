import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

test("HLS usa MSE quando o suporte nativo apenas anuncia maybe e falha", async ({
  page,
}) => {
  await mockAPI(page);
  await page.addInitScript(() => {
    const original = HTMLMediaElement.prototype.canPlayType;
    HTMLMediaElement.prototype.canPlayType = function (type: string) {
      return type.includes("mpegurl") ? "maybe" : original.call(this, type);
    };
  });
  await page.route("**/api/episodes/**/stream", (route) =>
    route.fulfill({
      json: {
        url: "/__hls__/index.m3u8",
        subtitle: "",
        hls: true,
        expires_at: "2099-01-01T00:00:00Z",
      },
    }),
  );
  let manifests = 0;
  await page.route("**/__hls__/*", async (route) => {
    // A browser may advertise HLS yet its native media path cannot handle this source.
    if (route.request().resourceType() === "media") {
      await route.fulfill({ status: 415, body: "Native HLS unsupported" });
      return;
    }
    const name = new URL(route.request().url()).pathname.split("/").at(-1)!;
    if (name === "index.m3u8") manifests++;
    const allowed = [
      "index.m3u8",
      "segment0.mpegts",
      "segment1.mpegts",
      "segment2.mpegts",
      "segment3.mpegts",
    ];
    if (!allowed.includes(name)) {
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
  expect(manifests).toBeGreaterThan(0);
  await expect(page.getByRole("alert")).not.toBeVisible();
});
