import { test, expect } from "@playwright/test";
import { mockAPI } from "./fixture";
test("QR, confirmação explícita, revogação e fecho por teclado", async ({
  page,
}) => {
  await mockAPI(page);
  let devices: {
    sid: string;
    name: string;
    code?: string;
    approved_at: string | null;
    expires_at: string;
  }[] = [];
  await page.route("**/api/pairing**", async (route) => {
    const req = route.request();
    const path = new URL(req.url()).pathname;
    if (path === "/api/pairing") {
      devices = [
        {
          sid: "device:fixture",
          name: "Android de teste",
          code: "123456",
          approved_at: null,
          expires_at: new Date(Date.now() + 120000).toISOString(),
        },
      ];
      await route.fulfill({
        status: 201,
        json: {
          sid: "pair:fixture",
          qr: `narto://pair?v=1&origin=https%3A%2F%2Fnarto.local.com&ticket=${"a".repeat(64)}`,
          expires_at: new Date(Date.now() + 120000).toISOString(),
        },
      });
    } else if (path.endsWith("/approve")) {
      expect(req.postDataJSON()).toEqual({ code: "123456" });
      devices[0].approved_at = new Date().toISOString();
      await route.fulfill({ json: { approved: true } });
    } else if (req.method() === "DELETE") {
      devices = [];
      await route.fulfill({ json: { revoked: true } });
    } else await route.fulfill({ json: devices });
  });
  await page.goto("/");
  await page.getByRole("button", { name: "Emparelhar Android" }).click();
  const dialog = page.getByRole("dialog");
  await expect(dialog).toBeFocused();
  await page.keyboard.press("Tab");
  await expect(
    dialog.getByRole("button", { name: "Fechar emparelhamento" }),
  ).toBeFocused();
  await dialog
    .getByRole("button", { name: "Gerar QR de emparelhamento" })
    .click();
  await expect(
    dialog.getByRole("img", { name: "QR para emparelhar o Android" }),
  ).toBeVisible();
  await expect(
    dialog.getByRole("button", { name: "Confirmar código 123456" }),
  ).toBeVisible();
  await dialog.getByRole("button", { name: "Confirmar código 123456" }).click();
  await expect(
    dialog.getByText("Emparelhado · sincroniza pelo Android"),
  ).toBeVisible();
  await dialog.getByRole("button", { name: "Revogar acesso" }).click();
  await expect(dialog.getByText("Android de teste")).toHaveCount(0);
  await page.keyboard.press("Escape");
  await expect(dialog).toHaveCount(0);
});
