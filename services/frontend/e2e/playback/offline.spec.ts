import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

for (const mode of ["mp4", "hls", "dual"] as const) {
  const hls = mode !== "mp4";
  test(`download completo no IndexedDB reproduz sem rede: ${mode}`, async ({
    page,
    context,
  }) => {
    await mockAPI(page);
    const names = hls
      ? [
          "segment0.mpegts",
          "segment1.mpegts",
          "segment2.mpegts",
          "segment3.mpegts",
          "index.m3u8",
        ]
      : ["video.mp4"];
    const files = await Promise.all(
      names.map(async (name) => ({
        name,
        body: await readFile(
          new URL(
            hls ? `./testdata/hls/${name}` : "./testdata/clip.mp4",
            import.meta.url,
          ),
        ),
        mime: name.endsWith(".m3u8")
          ? "application/vnd.apple.mpegurl"
          : hls
            ? "video/mp2t"
            : "video/mp4",
      })),
    );
    if (hls)
      for (const part of files) {
        part.name = part.name.replace(
          /segment([0-3])\.mpegts/,
          (_match, n: string) => `part-${n.padStart(4, "0")}`,
        );
        if (part.name === "index.m3u8")
          part.body = Buffer.from(
            part.body
              .toString()
              .replace(
                /segment([0-3])\.mpegts/g,
                (_match, n: string) => `part-${n.padStart(4, "0")}`,
              ),
          );
      }
    if (mode === "dual") {
      files.find((part) => part.name === "index.m3u8")!.name = "video.m3u8";
      for (let index = 0; index < 5; index++)
        files.push({
          name: `part-${(100 + index).toString().padStart(4, "0")}`,
          body: await readFile(
            new URL(`./testdata/audio/segment${index}.mpegts`, import.meta.url),
          ),
          mime: "video/mp2t",
        });
      const audio = (
        await readFile(new URL("./testdata/audio/index.m3u8", import.meta.url))
      )
        .toString()
        .replace(
          /segment([0-4])\.mpegts/g,
          (_match, n: string) =>
            `part-${(100 + Number(n)).toString().padStart(4, "0")}`,
        );
      files.push({
        name: "audio.m3u8",
        mime: "application/vnd.apple.mpegurl",
        body: Buffer.from(audio),
      });
      files.push({
        name: "index.m3u8",
        mime: "application/vnd.apple.mpegurl",
        body: Buffer.from(
          '#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="audio",NAME="Audio",DEFAULT=YES,AUTOSELECT=YES,URI="audio.m3u8"\n#EXT-X-STREAM-INF:BANDWIDTH=1000000,AUDIO="audio"\nvideo.m3u8\n',
        ),
      });
    }
    await page.route("**/api/episodes/**/download", (route) =>
      route.fulfill({
        json: {
          uid: "offline-fixture",
          state: "ready",
          main: hls ? "index.m3u8" : "video.mp4",
          subtitle: "",
          hls,
          bytes: files.reduce((sum, part) => sum + part.body.length, 0),
          parts: files.map((part) => ({
            name: part.name,
            size: part.body.length,
            mime: part.mime,
          })),
        },
      }),
    );
    await page.route("**/api/media/offline-fixture/*", (route) => {
      const part = files.find((part) =>
        route.request().url().endsWith(part.name),
      )!;
      return route.fulfill({ contentType: part.mime, body: part.body });
    });
    await page.route("**/__test__/clip.mp4", async (route) =>
      route.fulfill({
        contentType: "video/mp4",
        body: await readFile(new URL("./testdata/clip.mp4", import.meta.url)),
      }),
    );
    await page.goto("/");
    await page.getByRole("button", { name: "Começar a assistir" }).click();
    await page.getByRole("button", { name: "Assistir", exact: true }).click();
    await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
    await page.getByRole("button", { name: "Baixar para offline" }).click();
    await expect(
      page.getByRole("button", { name: "Remover download" }),
    ).toBeVisible();
    await page.getByRole("button", { name: "Fechar player" }).click();
    await page.getByRole("button", { name: "Fechar detalhes" }).click();
    await context.setOffline(true);
    await page.getByRole("button", { name: /Downloads offline/ }).click();
    await page
      .getByRole("button", { name: "Assistir offline", exact: true })
      .click();
    await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
    await expect
      .poll(() =>
        page
          .locator("video")
          .evaluate((video) => (video as HTMLVideoElement).currentTime),
      )
      .toBeGreaterThan(1);
    if (mode === "dual")
      await expect
        .poll(() =>
          page.locator("video").evaluate(
            (video) =>
              (
                video as HTMLVideoElement & {
                  webkitAudioDecodedByteCount: number;
                }
              ).webkitAudioDecodedByteCount,
          ),
        )
        .toBeGreaterThan(0);
    expect(
      await page
        .locator("video")
        .evaluate((video) => (video as HTMLVideoElement).currentSrc),
    ).toMatch(/^blob:/);
    if (mode === "mp4") {
      await expect
        .poll(() =>
          page.locator("video").evaluate((v) => (v as HTMLVideoElement).ended),
        )
        .toBe(true);
      await expect
        .poll(() =>
          page.evaluate(async () => {
            const path = "/src/offline/database.ts";
            const { offlineEntry } = await import(path);
            return (await offlineEntry("episode:mafia:1"))?.watchedAt ?? 0;
          }),
        )
        .toBeGreaterThan(0);
    }
    await context.setOffline(false);
    await page.getByRole("button", { name: "Remover download" }).click();
    await expect(
      page.getByRole("button", { name: "Baixar para offline" }),
    ).toBeVisible();
  });
}
