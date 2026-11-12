import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

test("o controlo também liga e desliga faixas de legenda integradas no vídeo", async ({
  page,
}) => {
  await mockAPI(page);
  const clip = await readFile(new URL("./testdata/clip.mp4", import.meta.url));
  await page.route("**/__test__/clip.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  const video = page.locator("video");
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).readyState))
    .toBeGreaterThan(0);
  await video.evaluate((v) => {
    const track = (v as HTMLVideoElement).addTextTrack(
      "subtitles",
      "Português",
      "pt",
    );
    track.addCue(new VTTCue(0, 59, "Legenda integrada"));
  });
  const toggle = page.getByRole("button", { name: "Legendas", exact: true });
  await expect(toggle).toBeEnabled();
  await expect
    .poll(() =>
      video.evaluate((v) => (v as HTMLVideoElement).textTracks[0].mode),
    )
    .toBe("showing");
  await toggle.click();
  await expect
    .poll(() =>
      video.evaluate((v) => (v as HTMLVideoElement).textTracks[0].mode),
    )
    .toBe("disabled");
  await toggle.click();
  await expect
    .poll(() =>
      video.evaluate((v) => (v as HTMLVideoElement).textTracks[0].mode),
    )
    .toBe("showing");
});

test("HLS opaco de multi_resolutions renderiza via MSE mesmo com suporte nativo maybe", async ({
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
        url: "/__hls__/e/m/public-720",
        subtitle: "",
        hls: true,
        expires_at: "2099-01-01T00:00:00Z",
      },
    }),
  );
  let manifests = 0;
  await page.route("**/__hls__/**", async (route) => {
    // A browser may advertise HLS yet its native media path cannot handle this source.
    if (route.request().resourceType() === "media") {
      await route.fulfill({ status: 415, body: "Native HLS unsupported" });
      return;
    }
    const resource = new URL(route.request().url()).pathname.split("/").at(-1)!;
    const name = resource === "public-720" ? "index.m3u8" : resource;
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
  await expect
    .poll(() =>
      page.locator("video").evaluate((v) => (v as HTMLVideoElement).videoWidth),
    )
    .toBeGreaterThan(0);
  await expect
    .poll(() =>
      page
        .locator("video")
        .evaluate(
          (v) =>
            (v as HTMLVideoElement).getVideoPlaybackQuality().totalVideoFrames,
        ),
    )
    .toBeGreaterThan(0);
  expect(manifests).toBeGreaterThan(0);
  await expect(page.getByRole("alert")).not.toBeVisible();
});
