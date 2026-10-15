import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

test("ecrã completo mantém o mesmo vídeo e regressa ao leitor", async ({
  page,
}) => {
  await mockAPI(page);
  await page.route("**/__test__/clip.mp4", async (route) =>
    route.fulfill({
      contentType: "video/mp4",
      body: await readFile(new URL("./testdata/clip.mp4", import.meta.url)),
    }),
  );
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  await expect
    .poll(() =>
      page
        .locator("video")
        .evaluate((v) => (v as HTMLVideoElement).currentTime),
    )
    .toBeGreaterThan(0.5);
  const source = await page
    .locator("video")
    .evaluate((v) => (v as HTMLVideoElement).currentSrc);
  await page
    .getByRole("button", { name: "Ecrã completo", exact: true })
    .click();
  await expect
    .poll(() => page.evaluate(() => !!document.fullscreenElement))
    .toBe(true);
  const height = await page.evaluate(() => window.innerHeight);
  await expect
    .poll(async () => (await page.locator("video").boundingBox())?.height ?? 0)
    .toBeGreaterThan(height * 0.7);
  await page.getByRole("button", { name: "Sair do ecrã completo" }).click();
  await expect
    .poll(() => page.evaluate(() => !!document.fullscreenElement))
    .toBe(false);
  expect(
    await page
      .locator("video")
      .evaluate((v) => (v as HTMLVideoElement).currentSrc),
  ).toBe(source);
  await expect(page.getByRole("dialog", { name: /Máfia/ })).toBeVisible();
});
