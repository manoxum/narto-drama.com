import { expect, test } from "@playwright/test";

test.use({ trace: "off" });
test("renova e reproduz os MP4 de Mudar pro Interior", async ({ page }) => {
  test.skip(process.env.LIVE_APP !== "1", "Opt-in: fonte e serviços reais");
  test.setTimeout(120000);
  await page.goto(
    "/#series/series%3Amudar-pro-interior-casar-com-um-bilionario",
  );
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  const video = page.locator("video");
  for (const number of [1, 2, 59]) {
    if (number !== 1)
      await page
        .getByRole("button", {
          name: `Reproduzir episódio ${number}`,
          exact: true,
        })
        .click();
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
        timeout: 30000,
      })
      .toBeGreaterThan(2);
    await expect
      .poll(
        () =>
          video.evaluate(
            (v) =>
              (v as HTMLVideoElement).getVideoPlaybackQuality()
                .totalVideoFrames,
          ),
        { timeout: 10000 },
      )
      .toBeGreaterThan(0);
    await expect(page.getByRole("dialog")).toContainText(
      `Episódio ${number} de 59`,
    );
    await video.evaluate((v) => (v as HTMLVideoElement).pause());
  }
});
