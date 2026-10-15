import { expect, test } from "@playwright/test";
test.use({ trace: "off" });

test("pesquisa do utilizador, ranking e reprodução de Rejeitando as Cinco Destinadas", async ({
  page,
}) => {
  test.skip(
    process.env.LIVE_APP !== "1",
    "Opt-in: API/PostgreSQL e fonte pública reais",
  );
  test.setTimeout(120000);
  const popups: string[] = [];
  page.on("popup", (p) => popups.push(p.url()));
  await page.goto("/");
  await page
    .getByRole("textbox", { name: "Pesquisar séries" })
    .fill("rejeitando as cindo destinadas");
  const first = page.locator("article").first();
  await expect(first).toContainText("Rejeitando as Cinco Destinadas", {
    timeout: 20000,
  });
  await expect(first).toContainText("Relevância");
  await first
    .getByRole("button", {
      name: "Ver Rejeitando as Cinco Destinadas",
      exact: true,
    })
    .click();
  await expect(
    page.getByRole("button", { name: "Assistir episódio 50" }),
  ).toBeVisible({ timeout: 45000 });
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  const video = page.locator("video");
  for (const number of [1, 2, 50]) {
    if (number !== 1) {
      const response = page.waitForResponse((r) =>
        r.url().includes(`%3A${number}/stream`),
      );
      await page
        .getByRole("button", {
          name: `Reproduzir episódio ${number}`,
          exact: true,
        })
        .click();
      expect((await response).status()).toBe(200);
    }
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).readyState), {
        timeout: 30000,
      })
      .toBeGreaterThan(0);
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime), {
        timeout: 20000,
      })
      .toBeGreaterThan(1);
    await expect(page.getByRole("dialog")).toContainText(
      `Episódio ${number} de 50`,
    );
    await video.evaluate((v) => (v as HTMLVideoElement).pause());
  }
  await page.getByRole("button", { name: "Fechar player" }).click();
  await page.getByRole("button", { name: "Fechar detalhes" }).click();
  await page.getByRole("button", { name: "Histórico", exact: true }).click();
  await expect(
    page.getByRole("button", {
      name: "Ver Rejeitando as Cinco Destinadas",
      exact: true,
    }),
  ).toBeVisible();
  expect(popups).toHaveLength(0);
});
