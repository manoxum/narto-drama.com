import { expect, test } from "@playwright/test";
import { detail, mockAPI } from "../catalog/fixture";

test("a preferência de pré-carregamento persiste ao reabrir e recarregar o leitor", async ({
  page,
}) => {
  await mockAPI(page);
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  const preload = page.getByRole("checkbox", {
    name: "Pré-carregar os próximos 5",
  });
  await preload.uncheck();
  await page.getByRole("button", { name: "Fechar player" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await expect(preload).not.toBeChecked();
  await preload.check();
  await page
    .getByRole("button", { name: "Próximo episódio", exact: true })
    .click();
  await expect(preload).toBeChecked();
  await page.reload();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await expect(preload).toBeChecked();
});

test("uma falha temporária retoma a janela sem voltar a ativar o pré-carregamento", async ({
  page,
}) => {
  await mockAPI(page);
  await page.addInitScript(() => {
    Object.defineProperty(navigator, "connection", {
      configurable: true,
      value: Object.assign(new EventTarget(), { type: "wifi" }),
    });
  });
  let attempts = 0;
  await page.route("**/api/episodes/**/download", async (route) => {
    attempts++;
    await route.fulfill({
      json:
        attempts === 1
          ? { state: "failed" }
          : {
              uid: "retry-fixture",
              state: "ready",
              main: "video.mp4",
              subtitle: "",
              hls: false,
              bytes: 3,
              parts: [{ name: "video.mp4", mime: "video/mp4", size: 3 }],
            },
    });
  });
  await page.route("**/api/media/retry-fixture/video.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: "abc" }),
  );
  await page.clock.install();
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await expect.poll(() => attempts).toBeGreaterThanOrEqual(1);
  await expect(
    page
      .getByRole("status")
      .filter({ hasText: /Tenta novamente|interrompido/ }),
  ).toBeVisible();
  await page.clock.fastForward(60001);
  await expect.poll(() => attempts).toBeGreaterThanOrEqual(3);
  await expect
    .poll(() =>
      page.evaluate(async () => {
        const path = "/src/offline/database.ts";
        const { entries } = await import(path);
        return (await entries()).map((entry: { sid: string }) => entry.sid);
      }),
    )
    .toEqual(detail.episodes.map((episode) => episode.sid));
  await expect(
    page.getByRole("checkbox", { name: "Pré-carregar os próximos 5" }),
  ).toBeChecked();
  const preload = page.getByRole("checkbox", {
    name: "Pré-carregar os próximos 5",
  });
  await preload.uncheck();
  await page.evaluate(async () => {
    const path = "/src/offline/database.ts";
    const { entries, remove } = await import(path);
    for (const entry of await entries()) await remove(entry.sid);
    const connection = (
      navigator as Navigator & { connection: EventTarget & { type: string } }
    ).connection;
    connection.type = "cellular";
    connection.dispatchEvent(new Event("change"));
  });
  const beforeMobile = attempts;
  await preload.check();
  await page.clock.fastForward(60001);
  expect(attempts).toBe(beforeMobile);
  await page.evaluate(() => {
    const connection = (
      navigator as Navigator & { connection: EventTarget & { type: string } }
    ).connection;
    connection.type = "wifi";
    connection.dispatchEvent(new Event("change"));
  });
  await expect.poll(() => attempts).toBe(beforeMobile + 2);
  await preload.uncheck();
  await page.clock.fastForward(120001);
  expect(attempts).toBe(beforeMobile + 2);
});
