import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { detail, mockAPI } from "../catalog/fixture";

test("confirmação de Wi-Fi prepara exatamente os cinco seguintes", async ({
  page,
  context,
}) => {
  await mockAPI(page);
  const extended = {
    ...detail,
    episode_count: 7,
    episodes: Array.from({ length: 7 }, (_, index) => ({
      ...detail.episodes[0],
      sid: `episode:mafia:${index + 1}`,
      number: index + 1,
    })),
  };
  await page.route("**/api/series/**", (route) =>
    route.fulfill({ json: extended }),
  );
  const clip = await readFile(new URL("./testdata/clip.mp4", import.meta.url));
  const requested: number[] = [];
  await page.route("**/api/episodes/**/download", (route) => {
    const number = Number(
      decodeURIComponent(new URL(route.request().url()).pathname)
        .split(":")
        .at(-1)!
        .split("/")[0],
    );
    requested.push(number);
    return route.fulfill({
      json: {
        uid: `fixture-${number}`,
        state: "ready",
        main: "video.mp4",
        subtitle: "",
        hls: false,
        bytes: clip.length,
        parts: [{ name: "video.mp4", mime: "video/mp4", size: clip.length }],
      },
    });
  });
  await page.route("**/api/media/**", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.route("**/__test__/clip.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  await page.waitForTimeout(300);
  expect(requested).toEqual([]);
  await page.getByRole("checkbox", { name: "Estou numa rede Wi-Fi" }).check();
  await expect(
    page.getByText("Próximos episódios preparados para offline", {
      exact: true,
    }),
  ).toBeVisible();
  expect(requested).toEqual([1, 2, 3, 4, 5, 6]);
  await context.setOffline(true);
  await expect
    .poll(() =>
      page.locator("video").evaluate((v) => (v as HTMLVideoElement).currentSrc),
    )
    .toMatch(/^blob:/);
  await page
    .getByRole("button", { name: "Reproduzir episódio 6", exact: true })
    .click();
  await expect
    .poll(() =>
      page
        .locator("video")
        .evaluate((v) => (v as HTMLVideoElement).currentTime),
    )
    .toBeGreaterThan(1);
  expect(
    await page
      .locator("video")
      .evaluate((v) => (v as HTMLVideoElement).currentSrc),
  ).toMatch(/^blob:/);
});
