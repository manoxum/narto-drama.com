import { expect, test } from "@playwright/test";
import { mockAPI, series } from "./fixture";
test.beforeEach(async ({ page }) => {
  await mockAPI(page);
});
test("combina pesquisa e filtros, muda ordenação e preserva preferências", async ({
  page,
}) => {
  const requests: URL[] = [];
  await page.route("**/api/catalog?**", async (route) => {
    const url = new URL(route.request().url());
    requests.push(url);
    await route.fulfill({
      json: {
        items: [
          { ...series, year: 2025, audio: "dubbed", status: "completed" },
        ],
        total: 1,
        page: Number(url.searchParams.get("page") ?? 1),
        page_size: 24,
      },
    });
  });
  await page.goto("/");
  await page
    .getByRole("textbox", { name: "Pesquisar séries" })
    .fill("rejeitando as cindo destinadas");
  await page.getByRole("button", { name: "Filtros avançados" }).click();
  const dialog = page.getByRole("dialog", { name: "Afinar a descoberta" });
  await dialog.getByRole("checkbox", { name: "Romance", exact: true }).check();
  await dialog.getByRole("checkbox", { name: "Vingança", exact: true }).check();
  await dialog.getByLabel("Dublagem").selectOption("dubbed");
  await dialog.getByLabel("Ano", { exact: true }).selectOption("2025");
  await dialog.getByLabel("Estado").selectOption("completed");
  await dialog.getByRole("button", { name: "Ver resultados" }).click();
  await expect(dialog).not.toBeVisible();
  await expect
    .poll(() => requests.at(-1)?.searchParams.get("status"))
    .toBe("completed");
  const p = requests.at(-1)!.searchParams;
  expect(p.getAll("genre")).toEqual(["Romance", "Vingança"]);
  expect(p.get("audio")).toBe("dubbed");
  expect(p.get("year")).toBe("2025");
  expect(p.get("q")).toBe("rejeitando as cindo destinadas");
  expect(p.get("page")).toBe("1");
  await page
    .getByRole("combobox", { name: "Ordenar séries" })
    .selectOption("longest");
  await expect
    .poll(() => requests.at(-1)?.searchParams.get("sort"))
    .toBe("longest");
  await page.reload();
  await expect(
    page.getByRole("combobox", { name: "Ordenar séries" }),
  ).toHaveValue("longest");
  await page.getByRole("button", { name: "Filtros avançados" }).click();
  await expect(dialog.getByLabel("Ano", { exact: true })).toHaveValue("2025");
  await expect(
    dialog.getByRole("checkbox", { name: "Romance", exact: true }),
  ).toBeChecked();
  await page.keyboard.press("Escape");
  await expect(dialog).not.toBeVisible();
  await expect(
    page.getByRole("button", { name: "Filtros avançados" }),
  ).toBeFocused();
  await page
    .getByRole("button", { name: "Limpar filtros", exact: true })
    .click();
  await expect
    .poll(() => requests.at(-1)?.searchParams.getAll("genre").length)
    .toBe(0);
  expect(requests.at(-1)!.searchParams.get("year")).toBeNull();
});
test("painel mobile, cancelamento, ausência de métricas e contenção", async ({
  page,
}) => {
  await page.goto("/");
  await page.getByRole("button", { name: "Filtros avançados" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("Dublagem").selectOption("dubbed");
  await dialog.getByRole("button", { name: "Fechar filtros" }).click();
  await page.getByRole("button", { name: "Filtros avançados" }).click();
  await expect(dialog.getByLabel("Dublagem")).toHaveValue("");
  await dialog.getByRole("textbox", { name: "Procurar género" }).fill("ving");
  await expect(
    dialog.getByRole("checkbox", { name: "Vingança" }),
  ).toBeVisible();
  await expect(dialog.getByRole("checkbox", { name: "Romance" })).toHaveCount(
    0,
  );
  await expect(
    dialog.getByRole("button", { name: "Ver resultados" }),
  ).toBeInViewport();
  await page.screenshot({
    path: `../../.runtime/filters/web-filters-${test.info().project.name}.png`,
    fullPage: false,
  });
  expect(await dialog.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(
    true,
  );
  await page.keyboard.press("Escape");
  await page
    .getByRole("combobox", { name: "Ordenar séries" })
    .selectOption("views");
  await expect(
    page.getByText(
      "A fonte ainda não publicou estas métricas no catálogo guardado.",
    ),
  ).toBeVisible();
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBe(true);
});
