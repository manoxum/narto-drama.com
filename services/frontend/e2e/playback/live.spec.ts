import { expect, test } from "@playwright/test";
test.use({ trace: "off" });

test("live source HLS and PostgreSQL history through the development proxy", async ({
  page,
}) => {
  test.skip(
    process.env.LIVE_APP !== "1",
    "Opt-in: running backend, PostgreSQL and source network required",
  );
  await page.goto("/#series/series%3Adobrado-a-inocente-amante-da-mafia");
  await page
    .getByRole("button", { name: "Assistir", exact: true })
    .click({ timeout: 45000 });
  const video = page.locator("video");
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).readyState), {
      timeout: 45000,
    })
    .toBeGreaterThan(0);
  const saved = page.waitForResponse(
    (r) => r.url().includes("/api/progress/") && r.request().method() === "PUT",
  );
  await video.evaluate(async (el) => {
    const v = el as HTMLVideoElement;
    await v.play();
  });
  expect((await saved).status()).toBe(200);
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
      timeout: 20000,
    })
    .toBeGreaterThan(1);
  const pausedSave = page.waitForResponse(
    (r) => r.url().includes("/api/progress/") && r.request().method() === "PUT",
  );
  await video.evaluate((v) => (v as HTMLVideoElement).pause());
  expect((await pausedSave).status()).toBe(200);
  await page.getByRole("button", { name: "Fechar player" }).click();
  await page.getByRole("button", { name: "Fechar detalhes" }).click();
  await page.getByRole("button", { name: "Histórico", exact: true }).click();
  await expect(
    page.getByRole("button", {
      name: "Ver A Inocente Amante da Máfia",
      exact: true,
    }),
  ).toBeVisible();
  await page.reload();
  await page.getByRole("button", { name: "Histórico", exact: true }).click();
  await expect(
    page.getByRole("button", {
      name: "Ver A Inocente Amante da Máfia",
      exact: true,
    }),
  ).toBeVisible();
});
