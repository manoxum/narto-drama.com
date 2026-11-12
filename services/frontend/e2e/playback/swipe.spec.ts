import { expect, test, type CDPSession, type Page } from "@playwright/test";
import { readFile } from "node:fs/promises";
import { mockAPI } from "../catalog/fixture";

test.beforeEach(async ({ page, isMobile }) => {
  test.skip(!isMobile, "Gestos com toque no player mobile");
  await mockAPI(page);
  await page.route("**/__test__/clip.mp4", async (route) =>
    route.fulfill({
      contentType: "video/mp4",
      body: await readFile(new URL("./testdata/clip.mp4", import.meta.url)),
    }),
  );
});

async function open(page: Page) {
  await page.goto("/");
  await page.getByRole("button", { name: "Começar a assistir" }).click();
  await page.getByRole("button", { name: "Assistir", exact: true }).click();
  await page.getByRole("checkbox", { name: "Reprodução contínua" }).uncheck();
  await expect(page.locator("video")).toBeVisible();
  return page.context().newCDPSession(page);
}

async function drag(page: Page, cdp: CDPSession, dx: number, dy: number) {
  const box = (await page.locator("video").boundingBox())!;
  const x = box.x + box.width / 2;
  const y = box.y + (dy < 0 ? box.height * 0.65 : box.height * 0.2);
  await cdp.send("Input.dispatchTouchEvent", {
    type: "touchStart",
    touchPoints: [{ x, y }],
  });
  for (let step = 1; step <= 4; step++) {
    await cdp.send("Input.dispatchTouchEvent", {
      type: "touchMove",
      touchPoints: [{ x: x + (dx * step) / 4, y: y + (dy * step) / 4 }],
    });
  }
  await cdp.send("Input.dispatchTouchEvent", {
    type: "touchEnd",
    touchPoints: [],
  });
}

async function episode(page: Page, number: number) {
  await expect(page.locator("video")).toHaveAttribute(
    "aria-label",
    `Vídeo episódio ${number}`,
  );
}

for (const fallback of [false, true]) {
  test(`deslizar troca episódios e mantém fullscreen (fallback=${fallback})`, async ({
    page,
  }) => {
    if (fallback)
      await page.addInitScript(() => {
        Object.defineProperty(document, "fullscreenEnabled", {
          get: () => false,
        });
      });
    const cdp = await open(page);
    await drag(page, cdp, 0, 85);
    await episode(page, 1);
    await drag(page, cdp, 0, -85);
    await episode(page, 2);
    await drag(page, cdp, 0, -85);
    await episode(page, 2);
    await drag(page, cdp, 0, 85);
    await episode(page, 1);
    await page
      .getByRole("button", { name: "Ecrã completo", exact: true })
      .click();
    const player = page.getByRole("dialog").last();
    await expect(player).toHaveAttribute("data-fullscreen", "true");
    if (!fallback)
      await expect
        .poll(() => page.evaluate(() => !!document.fullscreenElement))
        .toBe(true);
    await drag(page, cdp, 0, -100);
    await episode(page, 2);
    await expect(player).toHaveAttribute("data-fullscreen", "true");
    await drag(page, cdp, 0, 100);
    await episode(page, 1);
    if (fallback) {
      await page.keyboard.press("Escape");
      await expect(player).toHaveAttribute("data-fullscreen", "false");
      await expect(player).toBeVisible();
      await page
        .getByRole("button", { name: "Ecrã completo", exact: true })
        .click();
      await expect(player).toHaveAttribute("data-fullscreen", "true");
    }
    await page.getByRole("button", { name: "Sair do ecrã completo" }).click();
    await expect(player).toHaveAttribute("data-fullscreen", "false");
    await drag(page, cdp, 0, -85);
    await episode(page, 2);
  });
}

test("toques curtos, horizontais, cancelados e múltiplos não trocam episódio", async ({
  page,
}) => {
  const cdp = await open(page);
  const video = page.locator("video");
  await video.dispatchEvent("pointerdown", {
    pointerType: "mouse",
    pointerId: 1,
    clientX: 100,
    clientY: 250,
  });
  await video.dispatchEvent("pointerup", {
    pointerType: "mouse",
    pointerId: 1,
    clientX: 100,
    clientY: 150,
  });
  await episode(page, 1);
  await drag(page, cdp, 0, -25);
  await episode(page, 1);
  await drag(page, cdp, 90, -10);
  await episode(page, 1);
  const box = (await page.locator("video").boundingBox())!;
  const point = { x: box.x + 80, y: box.y + box.height * 0.65, id: 0 };
  for (const multiple of [false, true]) {
    await cdp.send("Input.dispatchTouchEvent", {
      type: "touchStart",
      touchPoints: [point],
    });
    if (multiple)
      await cdp.send("Input.dispatchTouchEvent", {
        type: "touchStart",
        touchPoints: [point, { ...point, x: point.x + 80, id: 1 }],
      });
    await cdp.send("Input.dispatchTouchEvent", {
      type: "touchMove",
      touchPoints: [
        { ...point, y: point.y - 85 },
        ...(multiple
          ? [{ ...point, x: point.x + 80, y: point.y - 85, id: 1 }]
          : []),
      ],
    });
    await cdp.send("Input.dispatchTouchEvent", {
      type: multiple ? "touchEnd" : "touchCancel",
      touchPoints: [],
    });
    await episode(page, 1);
  }
  // Native seek/volume/fullscreen controls keep their reserved touch strip.
  await cdp.send("Input.dispatchTouchEvent", {
    type: "touchStart",
    touchPoints: [{ x: point.x, y: box.y + box.height - 24 }],
  });
  await cdp.send("Input.dispatchTouchEvent", {
    type: "touchMove",
    touchPoints: [{ x: point.x, y: box.y + box.height - 110 }],
  });
  await cdp.send("Input.dispatchTouchEvent", {
    type: "touchEnd",
    touchPoints: [],
  });
  await episode(page, 1);
  await video.dispatchEvent("pointerdown", {
    pointerType: "touch",
    pointerId: 999,
    clientX: point.x,
    clientY: point.y,
  });
  await video.locator("..").dispatchEvent("lostpointercapture", {
    pointerType: "touch",
    pointerId: 999,
  });
  await drag(page, cdp, 0, -85);
  await episode(page, 2);
});
