const limit = 2 << 20;
export async function readSubtitle(response: Response): Promise<Blob> {
  if (!response.ok || Number(response.headers.get("Content-Length")) > limit)
    throw new Error("Legenda indisponível ou demasiado grande.");
  const reader = response.body?.getReader();
  if (!reader) throw new Error("Legenda vazia.");
  const chunks: Uint8Array[] = [];
  let size = 0;
  try {
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > limit) throw new Error("Legenda demasiado grande.");
      chunks.push(value);
    }
  } finally {
    await reader.cancel();
  }
  let text = await new Blob(chunks as BlobPart[]).text();
  text = text
    .replace(/^\uFEFF/, "")
    .replace(/\r\n?/g, "\n")
    .trim();
  if (!/^WEBVTT(?:\s|$)/.test(text)) {
    if (!/\d{2}:\d{2}:\d{2},\d{3}\s*-->/.test(text))
      throw new Error("Formato de legenda não suportado.");
    text = "WEBVTT\n\n" + text.replace(/(\d{2}:\d{2}:\d{2}),(\d{3})/g, "$1.$2");
  }
  return new Blob([text], { type: "text/vtt" });
}
