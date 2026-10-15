import { expect, test } from "@playwright/test";
import { mockAPI } from "./fixture";
test.beforeEach(async ({ page }) => {
  await mockAPI(page);
  await page.goto("/");
});
test("catalog, personal list and persistent follow interaction", async ({
  page,
}) => {
  await expect(
    page.getByRole("heading", {
      name: "A Inocente Amante da Máfia",
      exact: true,
    }),
  ).toBeVisible();
  await expect(
    page.getByRole("region", { name: "Em lançamento", exact: true }),
  ).toHaveCount(0);
  await expect(
    page.getByRole("region", { name: "Séries completas", exact: true }),
  ).toHaveCount(0);
  await page
    .getByRole("region", { name: "Para descobrir", exact: true })
    .getByRole("button", {
      name: "Adicionar A Inocente Amante da Máfia à minha lista",
    })
    .click();
  await page
    .getByRole("button", { name: /Minha lista/ })
    .first()
    .click();
  await expect(
    page.getByRole("heading", { name: "Histórias para mais tarde" }),
  ).toBeVisible();
  await expect(
    page.getByRole("button", {
      name: "Ver A Inocente Amante da Máfia",
      exact: true,
    }),
  ).toBeVisible();
  await page.reload();
  await expect(
    page
      .getByRole("region", { name: "Minha lista", exact: true })
      .getByRole("button", {
        name: "Remover A Inocente Amante da Máfia da minha lista",
      }),
  ).toBeVisible();
});
test("search, empty result, dialog keyboard and mobile containment", async ({
  page,
}) => {
  const search = page.getByRole("textbox", { name: "Pesquisar séries" });
  await search.fill("Título inexistente");
  await expect(
    page.getByRole("heading", { name: "Ainda não há histórias aqui" }),
  ).toBeVisible();
  await search.fill("Máfia");
  await page
    .getByRole("button", {
      name: "Ver A Inocente Amante da Máfia",
      exact: true,
    })
    .click();
  await expect(page.getByRole("dialog")).toBeVisible();
  await expect(
    page.getByRole("button", { name: "Assistir episódio 2" }),
  ).toBeVisible();
  await page.keyboard.press("Tab");
  expect(
    await page
      .getByRole("dialog")
      .evaluate((el) => el.contains(document.activeElement)),
  ).toBe(true);
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).not.toBeVisible();
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= window.innerWidth,
    ),
  ).toBe(true);
});
test("upstream error is actionable and recoverable", async ({ page }) => {
  await page.route("**/api/catalog?**", (route) =>
    route.fulfill({
      status: 503,
      json: { error: "Serviço temporariamente indisponível" },
    }),
  );
  await page.reload();
  await expect(page.getByRole("alert")).toContainText(
    "Serviço temporariamente indisponível",
  );
  await expect(
    page.getByRole("button", { name: "Tentar novamente" }),
  ).toBeVisible();
});
