import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

test("janela flutuante conserva vídeo, legendas e seleção ao voltar", async ({
  page,
  context,
}) => {
  await mockAPI(page);
  const clip = await readFile(
    new URL("../playback/testdata/subtitle-scene.mp4", import.meta.url),
  );
  await page.route("**/__test__/clip.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.route("**/__test__/captions.vtt", (route) =>
    route.fulfill({
      contentType: "text/vtt",
      body: "WEBVTT\n\n00:00.000 --> 00:59.000 line:50%\nLegenda na janela\n",
    }),
  );
  await page.route("**/api/episodes/**/stream", (route) =>
    route.fulfill({
      json: {
        url: "/__test__/clip.mp4",
        subtitle: "/__test__/captions.vtt",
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
    .poll(() =>
      video.evaluate(
        (v: HTMLVideoElement) => v.textTracks[0]?.activeCues?.length ?? 0,
      ),
    )
    .toBeGreaterThan(0);
  await video.evaluate((v: HTMLVideoElement) => {
    v.loop = true;
  });
  const source = await video.evaluate((v: HTMLVideoElement) => v.currentSrc);
  const popupEvent = context.waitForEvent("page");
  await page
    .getByRole("button", { name: "Janela flutuante", exact: true })
    .click();
  const popup = await popupEvent;
  await expect(popup.locator("video")).toBeVisible();
  await expect
    .poll(() =>
      popup
        .locator("video")
        .evaluate(
          (v: HTMLVideoElement) => v.textTracks[0]?.activeCues?.length ?? 0,
        ),
    )
    .toBeGreaterThan(0);
  expect(
    await popup
      .locator("video")
      .evaluate((v: HTMLVideoElement) => v.currentSrc),
  ).toBe(source);
  const image = await popup.locator("video").screenshot();
  const white = await popup.evaluate(async (data) => {
    const image = new Image();
    image.src = `data:image/png;base64,${data}`;
    await image.decode();
    const canvas = document.createElement("canvas");
    canvas.width = image.width;
    canvas.height = image.height;
    const context = canvas.getContext("2d")!;
    context.drawImage(image, 0, 0);
    const pixels = context.getImageData(
      0,
      Math.floor(image.height * 0.4),
      image.width,
      Math.floor(image.height * 0.35),
    ).data;
    let white = 0;
    for (let i = 0; i < pixels.length; i += 4)
      if (Math.min(pixels[i], pixels[i + 1], pixels[i + 2]) > 225) white++;
    return white;
  }, image.toString("base64"));
  expect(
    white,
    "Caption pixels must appear inside the floating window",
  ).toBeGreaterThan(20);
  await popup.getByRole("button", { name: "Legendas", exact: true }).click();
  await expect
    .poll(() =>
      popup
        .locator("video")
        .evaluate((v: HTMLVideoElement) => v.textTracks[0]?.mode),
    )
    .toBe("disabled");
  await popup.getByRole("button", { name: "Legendas", exact: true }).click();
  await expect
    .poll(() =>
      popup
        .locator("video")
        .evaluate((v: HTMLVideoElement) => v.textTracks[0]?.mode),
    )
    .toBe("showing");
  await popup.getByRole("button", { name: "Voltar ao leitor" }).click();
  await expect(video).toBeVisible();
  expect(await video.evaluate((v: HTMLVideoElement) => v.currentSrc)).toBe(
    source,
  );
  await expect
    .poll(() =>
      video.evaluate(
        (v: HTMLVideoElement) => v.textTracks[0]?.activeCues?.length ?? 0,
      ),
    )
    .toBeGreaterThan(0);
});
