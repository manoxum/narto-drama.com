import { expect, test } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

for (const mode of ["recover", "persistent", "paused", "decoder"] as const) {
  test(`segmento recusado: ${mode}`, async ({ page }) => {
    test.setTimeout(75000);
    await mockAPI(page);
    let renewals = 0;
    await page.route("**/api/episodes/**/stream*", (route) => {
      const fresh = new URL(route.request().url()).searchParams.has("refresh");
      if (fresh) renewals++;
      return route.fulfill({
        json: {
          url: `/__recovery__/${fresh ? "fresh" : "old"}/index.m3u8`,
          subtitle: "",
          hls: true,
          expires_at: "2099-01-01T00:00:00Z",
        },
      });
    });
    await page.route("**/__recovery__/**", async (route) => {
      const path = new URL(route.request().url()).pathname;
      const name = path.split("/").at(-1)!;
      if (
        mode !== "decoder" &&
        (path.includes("/old/") || mode === "persistent") &&
        name === "segment2.mpegts"
      ) {
        await page.waitForFunction(
          () => (document.querySelector("video")?.currentTime ?? 0) > 0.5,
        );
        await route.fulfill({ status: 403, body: "Expired public media link" });
        if (mode === "paused")
          await page
            .locator("video")
            .evaluate((v) => (v as HTMLVideoElement).pause());
        return;
      }
      if (
        ![
          "index.m3u8",
          "segment0.mpegts",
          "segment1.mpegts",
          "segment2.mpegts",
          "segment3.mpegts",
        ].includes(name)
      ) {
        await route.abort();
        return;
      }
      await route.fulfill({
        contentType: name.endsWith(".m3u8")
          ? "application/vnd.apple.mpegurl"
          : "video/mp2t",
        body: await readFile(
          new URL(`./testdata/hls/${name}`, import.meta.url),
        ),
      });
    });
    await page.goto("/");
    await page.getByRole("button", { name: "Começar a assistir" }).click();
    await page.getByRole("button", { name: "Assistir", exact: true }).click();
    await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
    if (mode === "decoder") {
      await page.waitForFunction(
        () => (document.querySelector("video")?.currentTime ?? 0) > 0.5,
      );
      await page.locator("video").evaluate((element) => {
        Object.defineProperty(element, "error", {
          configurable: true,
          value: { code: 3 },
        });
        (element as HTMLVideoElement).pause();
        element.dispatchEvent(new Event("pause"));
        element.dispatchEvent(new Event("error"));
        element.addEventListener(
          "loadedmetadata",
          () => Reflect.deleteProperty(element, "error"),
          { once: true },
        );
      });
    }
    await expect.poll(() => renewals, { timeout: 50000 }).toBe(1);
    if (mode === "persistent") {
      await expect(page.getByRole("alert")).toContainText(
        "A reprodução foi interrompida pela fonte",
      );
      await page.waitForTimeout(1500);
      expect(renewals).toBe(1);
      return;
    }
    if (mode === "paused") {
      await expect
        .poll(() =>
          page
            .locator("video")
            .evaluate((v) => (v as HTMLVideoElement).readyState),
        )
        .toBeGreaterThan(0);
      await page.waitForTimeout(500);
      expect(
        await page
          .locator("video")
          .evaluate((v) => (v as HTMLVideoElement).paused),
      ).toBe(true);
      await page
        .locator("video")
        .evaluate((v) => (v as HTMLVideoElement).play());
    }
    await expect
      .poll(() =>
        page
          .locator("video")
          .evaluate((v) => (v as HTMLVideoElement).currentTime),
      )
      .toBeGreaterThan(3);
    await expect(page.getByRole("alert")).not.toBeVisible();
    expect(renewals).toBe(1);
  });
}
