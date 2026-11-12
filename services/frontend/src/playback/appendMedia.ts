export function appendMedia(
  buffer: SourceBuffer,
  data: ArrayBuffer,
  signal: AbortSignal,
) {
  return new Promise<void>((resolve, reject) => {
    const cleanup = () => {
      buffer.removeEventListener("updateend", done);
      buffer.removeEventListener("error", error);
      signal.removeEventListener("abort", error);
    };
    const done = () => {
      cleanup();
      resolve();
    };
    const error = () => {
      cleanup();
      reject(new Error("Falha ao descodificar este vídeo."));
    };
    if (signal.aborted) return error();
    buffer.addEventListener("updateend", done, { once: true });
    buffer.addEventListener("error", error, { once: true });
    signal.addEventListener("abort", error, { once: true });
    try {
      buffer.appendBuffer(data);
    } catch {
      error();
    }
  });
}
