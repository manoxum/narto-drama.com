import { expect, test } from "@playwright/test";

test.use({ trace: "off" });
test("Meu Dom da Riqueza dublado reproduz e troca episódios", async ({
  page,
}) => {
  test.skip(process.env.LIVE_APP !== "1", "Opt-in: fonte e serviços reais");
  test.setTimeout(120000);
  await page.goto("/#series/series%3Ameu-dom-da-riqueza-dublado");
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  const video = page.locator("video");
  for (const number of [1, 2, 40]) {
    if (number !== 1)
      await page
        .getByRole("button", {
          name: `Reproduzir episódio ${number}`,
          exact: true,
        })
        .click();
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
        timeout: 45000,
      })
      .toBeGreaterThan(number === 1 ? 12 : 2);
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).videoWidth))
      .toBeGreaterThan(0);
    await expect(page.getByRole("alert")).not.toBeVisible();
    await expect(page.getByRole("dialog")).toContainText(
      `Episódio ${number} de 40`,
    );
  }
});
