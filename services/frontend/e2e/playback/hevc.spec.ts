import { expect, test, type Worker } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

test.use({ serviceWorkers: "block" });
test("HEVC com áudio mas sem frames nativos recebe descodificação local e conserva a posição", async ({
  page,
}) => {
  test.setTimeout(60000);
  const workers = new Set<Worker>();
  page.on("worker", (worker) => {
    workers.add(worker);
    worker.on("close", () => workers.delete(worker));
  });
  await mockAPI(page);
  await page.route("**/decoder/hevc-decode.wasm", async (route) => {
    await new Promise((resolve) => setTimeout(resolve, 1200));
    await route.continue();
  });
  const clip = await readFile(
    new URL("./testdata/hevc/clip.mp4", import.meta.url),
  );
  await page.route("**/__test__/clip.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  const video = page.locator("video");
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).videoWidth), {
      timeout: 40000,
    })
    .toBeGreaterThan(0);
  await expect
    .poll(
      () =>
        video.evaluate(
          (v) =>
            (v as HTMLVideoElement).getVideoPlaybackQuality().totalVideoFrames,
        ),
      { timeout: 10000 },
    )
    .toBeGreaterThan(0);
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime))
    .toBeGreaterThan(3);
  await expect(page.getByRole("alert")).not.toBeVisible();
  await page.getByRole("button", { name: "Fechar player" }).click();
  await expect(video).toHaveCount(0);
  await expect.poll(() => workers.size).toBe(0);
});
