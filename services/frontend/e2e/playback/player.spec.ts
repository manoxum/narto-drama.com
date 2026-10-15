import { expect, test } from "@playwright/test";
import { mockAPI } from "../catalog/fixture";
import { readFile } from "node:fs/promises";
const clip = new URL("./testdata/clip.mp4", import.meta.url);
test("native media, progress, next episode and history", async ({ page }) => {
  await mockAPI(page);
  await page.route("**/__test__/clip.mp4", async (route) =>
    route.fulfill({ contentType: "video/mp4", body: await readFile(clip) }),
  );
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  const video = page.locator("video");
  await expect(video).toBeVisible();
  await expect
    .poll(() => video.evaluate((el) => (el as HTMLVideoElement).readyState))
    .toBeGreaterThan(0);
  const saved = page.waitForRequest(
    (req) => req.url().includes("/api/progress/") && req.method() === "PUT",
  );
  await expect
    .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime))
    .toBeGreaterThan(0);
  await saved;
  await expect(page.getByRole("dialog")).toContainText("Episódio 2 de 2", {
    timeout: 10000,
  });
  await page.getByRole("button", { name: "Fechar player" }).click();
  await page.getByRole("button", { name: "Fechar detalhes" }).click();
  await page.getByRole("button", { name: "Histórico", exact: true }).click();
  await expect(
    page.getByRole("button", {
      name: "Ver A Inocente Amante da Máfia",
      exact: true,
    }),
  ).toBeVisible();
});
test("unsupported media presents source fallback without popups", async ({
  page,
}) => {
  await mockAPI(page);
  await page.route("**/api/episodes/**/stream", (route) =>
    route.fulfill({
      status: 502,
      json: { error: "Vídeo indisponível nesta fonte." },
    }),
  );
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await expect(page.getByRole("alert")).toContainText(
    "Vídeo indisponível nesta fonte.",
  );
  await expect(
    page.getByRole("link", { name: "Abrir na fonte" }),
  ).toHaveAttribute("rel", "noreferrer");
});
