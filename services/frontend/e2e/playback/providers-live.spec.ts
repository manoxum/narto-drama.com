import { expect, test } from "@playwright/test";

test.use({ trace: "off", screenshot: "off", video: "off" });
for (const slug of [
  "patrimonio-secreto-dublado",
  "casada-com-o-ceo-ciumento",
  "condenada-a-te-amar",
  "casamento-relampago-esposa-mimada-aos-ceus",
  "rejeitado-ontem-desejado-hoje",
  "a-volta-inabalavel-da-esposa-virtuosa",
  "dublado-no-dia-do-casamento-eu-desisti-dele",
]) {
  test(`provedor público reproduz ${slug}`, async ({ page }) => {
    test.skip(process.env.LIVE_APP !== "1", "Opt-in: fonte e serviços reais");
    test.setTimeout(90000);
    await page.goto(`https://narto.local.com/#series/series%3A${slug}`);
    await page
      .getByRole("button", { name: "Assistir episódio 1", exact: true })
      .click({ timeout: 45000 });
    const video = page.locator("video");
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
        timeout: 40000,
      })
      .toBeGreaterThan(3);
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).videoWidth))
      .toBeGreaterThan(0);
    await expect(page.getByRole("alert")).not.toBeVisible();
  });
}
