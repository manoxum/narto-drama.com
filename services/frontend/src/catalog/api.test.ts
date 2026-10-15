import { afterEach, describe, expect, it, vi } from "vitest";
import { request } from "./api";
afterEach(() => vi.unstubAllGlobals());
describe("API boundary", () => {
  it("uses same-origin credentials and JSON mutations", async () => {
    const fetcher = vi
      .fn()
      .mockResolvedValue(new Response('{"ok":true}', { status: 200 }));
    vi.stubGlobal("fetch", fetcher);
    expect(
      await request("/library/a", { method: "PUT", body: '{"followed":true}' }),
    ).toEqual({ ok: true });
    expect(fetcher).toHaveBeenCalledWith(
      "/api/library/a",
      expect.objectContaining({
        credentials: "same-origin",
        headers: { "Content-Type": "application/json" },
        method: "PUT",
      }),
    );
  });
  it("preserves actionable errors and handles HTML upstream failures", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response('{"error":"Fonte indisponível"}', { status: 502 }),
        ),
    );
    await expect(request("/stream")).rejects.toThrow("Fonte indisponível");
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response("<html>Gateway failure</html>", { status: 502 }),
        ),
    );
    await expect(request("/stream")).rejects.toThrow(
      "Não foi possível contactar",
    );
  });
});
