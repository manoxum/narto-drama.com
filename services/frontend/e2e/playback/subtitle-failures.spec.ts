import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

for (const mode of ["refused", "timeout"] as const) {
  test(`uma legenda ${mode} não interrompe o vídeo e tem falha explícita`, async ({
    page,
  }) => {
    await mockAPI(page);
    if (mode === "timeout") await page.clock.install();
    const clip = await readFile(
      new URL("./testdata/clip.mp4", import.meta.url),
    );
    await page.route("**/__test__/clip.mp4", (route) =>
      route.fulfill({ contentType: "video/mp4", body: clip }),
    );
    await page.route("**/api/episodes/**/stream", (route) =>
      route.fulfill({
        json: {
          url: "/__test__/clip.mp4",
          subtitle: "/__test__/failed.vtt",
          hls: false,
        },
      }),
    );
    await page.route("**/__test__/failed.vtt", (route) =>
      mode === "refused"
        ? route.fulfill({ status: 403, body: "Refused" })
        : new Promise<void>(() => {}),
    );
    await page.goto("/");
    await page.getByRole("button", { name: "Começar a assistir" }).click();
    await page.getByRole("button", { name: "Assistir", exact: true }).click();
    await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
    if (mode === "timeout") {
      await expect
        .poll(() =>
          page
            .locator("video")
            .evaluate((v) => (v as HTMLVideoElement).readyState),
        )
        .toBeGreaterThan(0);
      await page.clock.fastForward(21000);
    }
    await expect(
      page
        .getByRole("status")
        .filter({ hasText: "Não foi possível carregar as legendas." }),
    ).toBeVisible();
    await expect(
      page.getByRole("button", { name: "Legendas", exact: true }),
    ).toBeDisabled();
    await expect
      .poll(() =>
        page
          .locator("video")
          .evaluate((v) => (v as HTMLVideoElement).currentTime),
      )
      .toBeGreaterThan(0);
    await page.unrouteAll({ behavior: "ignoreErrors" });
  });
}

test("legendas têm texto legível e deixam a imagem visível entre as palavras", async ({
  page,
}, testInfo) => {
  await mockAPI(page);
  const clip = await readFile(
    new URL("./testdata/subtitle-scene.mp4", import.meta.url),
  );
  await page.route("**/__test__/clip.mp4", (route) =>
    route.fulfill({ contentType: "video/mp4", body: clip }),
  );
  await page.route("**/__test__/subtitles.vtt", (route) =>
    route.fulfill({
      contentType: "text/vtt",
      body: "WEBVTT\n\nSTYLE\n::cue { background-color: black; }\n\n00:00.000 --> 00:59.000 line:60%\nLUZ\u2003\u2003\u2003\u2003LUZ\n",
    }),
  );
  await page.route("**/api/episodes/**/stream", (route) =>
    route.fulfill({
      json: {
        url: "/__test__/clip.mp4",
        subtitle: "/__test__/subtitles.vtt",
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
        (v) => (v as HTMLVideoElement).textTracks[0]?.activeCues?.length ?? 0,
      ),
    )
    .toBeGreaterThan(0);
  await video.evaluate((v: HTMLVideoElement) => {
    v.pause();
    v.controls = false;
  });
  const screenshot = await video.screenshot({
    path: testInfo.outputPath("subtitle-appearance.png"),
  });
  await testInfo.attach("subtitle-appearance", {
    body: screenshot,
    contentType: "image/png",
  });
  const pixels = await page.evaluate(async (base64) => {
    const image = new Image();
    image.src = `data:image/png;base64,${base64}`;
    await image.decode();
    const canvas = document.createElement("canvas");
    canvas.width = image.width;
    canvas.height = image.height;
    const ctx = canvas.getContext("2d")!;
    ctx.drawImage(image, 0, 0);
    const { data } = ctx.getImageData(0, 0, canvas.width, canvas.height);
    let white = 0,
      outline = 0,
      blockedGap = 0;
    for (
      let y = Math.floor(image.height * 0.55);
      y < image.height * 0.85;
      y++
    ) {
      for (let x = 0; x < image.width; x++) {
        const i = (y * image.width + x) * 4;
        if (data[i] > 225 && data[i + 1] > 225 && data[i + 2] > 225) white++;
        if (data[i] < 60 && data[i + 1] < 60 && data[i + 2] < 60) {
          outline++;
          if (x > image.width * 0.47 && x < image.width * 0.53) blockedGap++;
        }
      }
    }
    return { white, outline, blockedGap };
  }, screenshot.toString("base64"));
  expect(pixels.white).toBeGreaterThan(10);
  expect(pixels.outline).toBeGreaterThan(10);
  expect(pixels.blockedGap).toBe(0);
});
