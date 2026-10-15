import { expect, test } from "@playwright/test";

test.use({ trace: "off" });

test("título reportado reproduz MP4 do CDN da fonte sem falhar", async ({
  page,
}) => {
  test.skip(
    process.env.LIVE_APP !== "1",
    "Opt-in: backend, PostgreSQL e fonte reais",
  );
  test.setTimeout(90000);
  await page.goto("/#series/series%3Ao-marido-rejeitado-e-o-rei-oculto");
  await page
    .getByRole("button", { name: "Assistir", exact: true })
    .click({ timeout: 45000 });
  const video = page.locator("video");
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
      timeout: 45000,
    })
    .toBeGreaterThan(20);
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).videoWidth))
    .toBeGreaterThan(0);
  await expect(page.getByRole("alert")).not.toBeVisible();
  await page
    .getByRole("button", { name: "Próximo episódio", exact: true })
    .click();
  await expect(page.getByRole("dialog")).toContainText("Episódio 2 de 58");
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
      timeout: 30000,
    })
    .toBeGreaterThan(2);
  await page.getByRole("button", { name: "Fechar player" }).click();
  await page.getByRole("button", { name: "Fechar detalhes" }).click();
  await page.getByRole("button", { name: "Histórico", exact: true }).click();
  await expect(
    page.getByRole("button", {
      name: "Ver O Marido Rejeitado é o Rei Oculto",
      exact: true,
    }),
  ).toBeVisible();
});
