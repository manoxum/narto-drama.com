import { expect, test } from "@playwright/test";
import { homeFixture } from "./home-fixture";

test("a página inicial agrupa histórias, retoma o episódio certo e reproduz guardados sem rede", async ({
  page,
  context,
}) => {
  await homeFixture(page);
  const continued = page.getByRole("region", {
    name: "Continuar a assistir",
    exact: true,
  });
  await expect(
    continued.getByRole("button", { name: /Continuar História 0/ }),
  ).toContainText("Ep. 3");
  await expect(
    continued.getByRole("button", { name: /Continuar História 2/ }),
  ).toHaveCount(0);
  await expect(
    page.getByRole("region", { name: "Guardados offline", exact: true }),
  ).toContainText("História 4");
  await expect(
    page.getByRole("region", { name: "Guardados offline", exact: true }),
  ).toContainText("2 episódios disponíveis");
  await expect(
    page.getByRole("region", { name: "Prontos para ver", exact: true }),
  ).toContainText("História 5");
  await expect(
    page.getByRole("region", { name: "Minha lista", exact: true }),
  ).toContainText("História 6");
  const history = page.getByRole("region", {
    name: "Vistas recentemente",
    exact: true,
  });
  await expect(
    history.getByRole("button", { name: "Ver História 2", exact: true }),
  ).toBeVisible();
  await expect(
    history.getByRole("button", { name: "Ver História 6", exact: true }),
  ).toHaveCount(0);
  const ongoing = page.getByRole("region", {
    name: "Em lançamento",
    exact: true,
  });
  await expect(
    ongoing.getByRole("button", { name: "Ver História 0", exact: true }),
  ).toBeVisible();
  await expect(
    ongoing.getByRole("button", { name: "Ver História 1", exact: true }),
  ).toHaveCount(0);
  const completed = page.getByRole("region", {
    name: "Séries completas",
    exact: true,
  });
  await expect(
    completed.getByRole("button", { name: "Ver História 1", exact: true }),
  ).toBeVisible();
  await expect(
    completed.getByRole("button", { name: "Ver História 0", exact: true }),
  ).toHaveCount(0);
  const recent = page.getByRole("region", {
    name: "Adicionados recentemente",
    exact: true,
  });
  await expect(
    recent.getByRole("button", { name: "Anterior: Adicionados recentemente" }),
  ).toBeDisabled();
  await recent
    .getByRole("button", { name: "Seguinte: Adicionados recentemente" })
    .click();
  await expect
    .poll(() => recent.getByRole("list").evaluate((el) => el.scrollLeft))
    .toBeGreaterThan(0);
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBe(true);
  await page.evaluate(() => window.scrollTo(0, 0));
  await page.screenshot({
    path: `../../.runtime/home-web-${test.info().project.name}-viewport.png`,
  });
  await page.screenshot({
    path: `../../.runtime/home-web-${test.info().project.name}.png`,
    fullPage: true,
  });
  await continued.getByRole("button", { name: /Continuar História 0/ }).click();
  await expect(
    page.getByRole("button", { name: "Continuar · Ep. 3", exact: true }),
  ).toBeVisible();
  await page
    .getByRole("button", { name: "Continuar · Ep. 3", exact: true })
    .click();
  await expect(page.getByRole("dialog")).toContainText("Episódio 3 de 4");
  await page.getByRole("button", { name: "Fechar player" }).click();
  await page.getByRole("button", { name: "Fechar detalhes" }).click();
  await context.setOffline(true);
  await page
    .getByRole("region", { name: "Guardados offline", exact: true })
    .getByRole("button", { name: /Assistir offline: História 4/ })
    .click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  await expect
    .poll(() =>
      page
        .locator("video")
        .evaluate((video) => (video as HTMLVideoElement).currentSrc),
    )
    .toMatch(/^blob:/);
  await expect
    .poll(() =>
      page
        .locator("video")
        .evaluate((video) => (video as HTMLVideoElement).currentTime),
    )
    .toBeGreaterThan(0);
  await context.setOffline(false);
  await page.getByRole("button", { name: "Fechar player" }).click();
});
