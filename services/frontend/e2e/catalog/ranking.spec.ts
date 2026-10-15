import { expect, test } from "@playwright/test";
import { mockAPI, series } from "./fixture";
test("ordem de relevância, pontuação e termos destacados", async ({ page }) => {
  await mockAPI(page);
  await page.route("**/api/catalog?**", async (route) => {
    await route.fulfill({
      json: {
        items: [
          {
            ...series,
            sid: "series:destinadas",
            slug: "rejeitando-as-cinco-destinadas",
            title: "Rejeitando as Cinco Destinadas",
            synopsis: "Rael procura as suas destinadas.",
            match_score: 0.94,
          },
          {
            ...series,
            sid: "series:parcial",
            title: "Rejeitando o CEO arrependido",
            match_score: 0.32,
          },
        ],
        total: 2,
        page: 1,
        page_size: 24,
        source_search: "updated",
      },
    });
  });
  await page.goto("/");
  await page
    .getByRole("textbox", { name: "Pesquisar séries" })
    .fill("rejeitando as cindo destinadas");
  const cards = page.locator("article");
  await expect(cards.first()).toContainText("Rejeitando as Cinco Destinadas");
  await expect(cards.first()).toContainText("Relevância 94/100");
  await expect(cards.nth(1)).toContainText("Relevância 32/100");
  await expect(
    cards.first().locator("mark").filter({ hasText: "Cinco" }),
  ).toBeVisible();
  await expect(
    page.getByText("Ordenados por relevância · título e sinopse"),
  ).toBeVisible();
});
