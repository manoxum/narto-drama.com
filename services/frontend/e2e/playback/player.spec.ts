import { expect, test } from "@playwright/test";
import { mockAPI } from "../catalog/fixture";
import { readFile } from "node:fs/promises";
import { createServer } from "node:http";
import type { AddressInfo } from "node:net";
const clip = new URL("./testdata/clip.mp4", import.meta.url);
test("MP4 público sem CORS mantém vídeo e legendas ao trocar de episódio", async ({
  page,
}) => {
  await mockAPI(page);
  let subtitle = "";
  const body = await readFile(clip);
  const server = createServer((req, res) => {
    const text = req.url?.endsWith(".vtt");
    if (text) res.setHeader("Access-Control-Allow-Origin", "*");
    res.setHeader("Content-Type", text ? "text/vtt" : "video/mp4");
    res.end(text ? "WEBVTT\n\n00:00.000 --> 00:02.000\nOlá\n" : body);
  });
  await new Promise<void>((resolve) => server.listen(0, "127.0.0.1", resolve));
  const origin = `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
  try {
    await page.route("**/api/episodes/**/stream", (route) =>
      route.fulfill({
        json: {
          url: `${origin}/clip.mp4`,
          subtitle,
          hls: false,
        },
      }),
    );
    await page.goto("/");
    await page.getByRole("button", { name: "Começar a assistir" }).click();
    await page.getByRole("button", { name: "Assistir", exact: true }).click();
    await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
    const video = page.locator("video");
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime))
      .toBeGreaterThan(0);
    await expect(video).not.toHaveAttribute("crossorigin");
    subtitle = `${origin}/subtitle.vtt`;
    await page
      .getByRole("button", { name: "Próximo episódio", exact: true })
      .click();
    await expect(video).not.toHaveAttribute("crossorigin");
    await expect
      .poll(() =>
        video.evaluate(
          (v) => (v as HTMLVideoElement).textTracks[0]?.cues?.length ?? 0,
        ),
      )
      .toBeGreaterThan(0);
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime))
      .toBeGreaterThan(0);
    subtitle = "";
    await page
      .getByRole("button", { name: "Episódio anterior", exact: true })
      .click();
    await expect(video).not.toHaveAttribute("crossorigin");
    await expect
      .poll(() => video.evaluate((v) => (v as HTMLVideoElement).currentTime))
      .toBeGreaterThan(0);
  } finally {
    server.closeAllConnections();
    await new Promise<void>((resolve, reject) =>
      server.close((error) => (error ? reject(error) : resolve())),
    );
  }
});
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
