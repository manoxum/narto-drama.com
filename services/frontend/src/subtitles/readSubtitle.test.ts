import { describe, it, expect } from "vitest";
import { readSubtitle } from "./readSubtitle";
describe("public subtitle representations", () => {
  it("keeps WebVTT and converts SRT timestamps", async () => {
    const vtt = await readSubtitle(
      new Response("\uFEFFWEBVTT\n\n00:00.000 --> 00:02.000\nOlá\n"),
    );
    expect(vtt.type).toBe("text/vtt");
    expect(await vtt.text()).toContain("Olá");
    const srt = await readSubtitle(
      new Response("1\r\n00:00:00,000 --> 00:00:02,000\r\nOlá\r\n"),
    );
    expect(await srt.text()).toBe(
      "WEBVTT\n\n1\n00:00:00.000 --> 00:00:02.000\nOlá",
    );
  });
  it("rejects authorization pages, failures and oversized unknown-length bodies", async () => {
    await expect(
      readSubtitle(new Response("<script>evil()</script>")),
    ).rejects.toThrow();
    await expect(
      readSubtitle(new Response("Forbidden", { status: 403 })),
    ).rejects.toThrow();
    await expect(
      readSubtitle(new Response("x".repeat((2 << 20) + 1))),
    ).rejects.toThrow();
  });
});
