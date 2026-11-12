import { expect, test } from "@playwright/test";

test.use({ trace: "off", screenshot: "off", video: "off" });
test("Eu Não Serei Padrasto reproduz início, meio e último episódio", async ({
  page,
}) => {
  test.skip(process.env.LIVE_APP !== "1", "Opt-in: fonte e serviços reais");
  test.setTimeout(180000);
  await page.goto(
    `${process.env.LIVE_APP_ORIGIN ?? "https://narto.local.com"}/#series/series%3Adublado-eu-nao-serei-padrasto`,
  );
  await page
    .getByRole("button", { name: "Assistir", exact: true })
    .click({ timeout: 45000 });
  const video = page.locator("video");
  for (const number of [1, 2, 41, 81]) {
    if (number !== 1) {
      await page
        .getByRole("button", {
          name: `Reproduzir episódio ${number}`,
          exact: true,
        })
        .click();
    }
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
        timeout: 30000,
      })
      .toBeGreaterThan(3);
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).videoWidth), {
        timeout: 10000,
      })
      .toBeGreaterThan(0);
    await expect
      .poll(
        () =>
          video.evaluate(
            (v) =>
              (v as HTMLVideoElement).getVideoPlaybackQuality()
                .totalVideoFrames,
          ),
        { timeout: 30000 },
      )
      .toBeGreaterThan(0);
    await expect(page.getByRole("alert")).not.toBeVisible();
    await expect(page.getByRole("dialog")).toContainText(
      `Episódio ${number} de 81`,
    );
    await video.evaluate((v) => (v as HTMLVideoElement).pause());
  }
});
