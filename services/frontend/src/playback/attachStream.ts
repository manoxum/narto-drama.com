import type { Stream } from "../catalog/contracts";

export async function attachStream(
  element: HTMLVideoElement,
  stream: Stream,
  signal: AbortSignal,
  fail: (recoverable?: boolean, decoder?: boolean) => void,
): Promise<() => void> {
  if (signal.aborted) return () => {};
  if (stream.hls) {
    const { default: Hls } = await import("hls.js");
    if (signal.aborted) return () => {};
    // Native "maybe" is not a reliable indication for every provider. MSE also
    // supplies bounded manifest/fragment recovery that the native path lacks.
    if (Hls.isSupported()) {
      const hls = new Hls({ maxBufferLength: 30 });
      hls.on(Hls.Events.ERROR, (_event, data) => {
        const network = data.type === Hls.ErrorTypes.NETWORK_ERROR;
        const refused =
          network && [403, 404].includes(data.response?.code ?? 0);
        if ((data.fatal || refused) && !signal.aborted) {
          hls.stopLoad();
          fail(network, data.type === Hls.ErrorTypes.MEDIA_ERROR);
        }
      });
      hls.loadSource(stream.url);
      hls.attachMedia(element);
      return () => hls.destroy();
    }
    if (!element.canPlayType("application/vnd.apple.mpegurl"))
      throw new Error("Este navegador não suporta este formato de vídeo.");
  }
  element.src = stream.url;
  element.load();
  return () => {};
}
