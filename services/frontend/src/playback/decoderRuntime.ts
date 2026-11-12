import { TranscodeWorkerClient } from "@hevcjs/core";

export function decoderWorker() {
  if (!("VideoEncoder" in window))
    throw new Error("Este navegador não suporta a descodificação deste vídeo.");
  return new TranscodeWorkerClient({
    workerUrl: new URL("/decoder/transcode-worker.js", location.origin).href,
    wasmUrl: new URL("/decoder/hevc-decode.js", location.origin).href,
    wasmBinaryUrl: new URL("/decoder/hevc-decode.wasm", location.origin).href,
    bitrate: 1500000,
  });
}

export async function initializeDecoder(
  worker: Pick<TranscodeWorkerClient, "waitReady" | "processInitSegment">,
  data: ArrayBuffer,
  signal: AbortSignal,
) {
  let deadline: ReturnType<typeof setTimeout> | undefined;
  let cancel = () => {};
  const timeout = new Promise<never>((_resolve, reject) => {
    cancel = () => reject(new Error("A descodificação do vídeo não iniciou."));
    deadline = setTimeout(cancel, 20000);
    signal.addEventListener("abort", cancel, { once: true });
  });
  try {
    signal.throwIfAborted();
    await Promise.race([
      worker.waitReady().then(() => {
        signal.throwIfAborted();
        return worker.processInitSegment(new Uint8Array(data));
      }),
      timeout,
    ]);
  } finally {
    clearTimeout(deadline);
    signal.removeEventListener("abort", cancel);
  }
}
