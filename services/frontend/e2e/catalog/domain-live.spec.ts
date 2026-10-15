import { test, expect } from "@playwright/test";
test.use({ trace: "off" });
test("HTTPS Bindnet entrega CSP, domínio e QR real", async ({ page }) => {
  test.skip(
    !process.env.LIVE_BINDNET,
    "Requires the running trusted Bindnet domain",
  );
  test.setTimeout(60000);
  const response = await page.goto("https://narto.local.com/");
  expect(response?.status()).toBe(200);
  expect(response?.headers()["content-security-policy"]).toContain(
    "frame-src 'none'",
  );
  expect(response?.headers()["x-frame-options"]).toBe("DENY");
  await page.getByRole("button", { name: "Emparelhar Android" }).click();
  await page
    .getByRole("button", { name: "Gerar QR de emparelhamento" })
    .click();
  await expect(
    page.getByRole("img", { name: "QR para emparelhar o Android" }),
  ).toBeVisible();
});
