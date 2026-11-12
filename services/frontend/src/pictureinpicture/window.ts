export interface PictureWindowAPI {
  requestWindow(options: { width: number; height: number }): Promise<Window>;
}
export function pictureWindowAPI(): PictureWindowAPI | undefined {
  return (window as Window & { documentPictureInPicture?: PictureWindowAPI })
    .documentPictureInPicture;
}

/** Moves the existing player, preserving its stream, tracks and playback session. */
export async function openPictureWindow(
  video: HTMLVideoElement,
  closed: () => void,
) {
  const api = pictureWindowAPI();
  const surface = video.parentElement;
  if (!api || !surface) throw new Error("unsupported");
  const ratio =
    video.videoWidth && video.videoHeight
      ? video.videoWidth / video.videoHeight
      : 16 / 9;
  const width = ratio < 1 ? 320 : 480;
  const popup = await api.requestWindow({
    width,
    height: Math.round(Math.min(640, Math.max(200, width / ratio))),
  });
  const marker = document.createComment("picture-in-picture");
  const placeholder = document.createElement("div");
  placeholder.className =
    "flex aspect-video items-center justify-center bg-black px-6 text-center text-sm text-muted";
  placeholder.textContent =
    "O vídeo está na janela flutuante. Usa o botão acima para voltar.";
  surface.before(marker, placeholder);
  for (const node of document.querySelectorAll(
    'link[rel="stylesheet"], style',
  )) {
    const copy = node.cloneNode(true) as HTMLElement;
    if (copy instanceof HTMLLinkElement)
      copy.href = (node as HTMLLinkElement).href;
    popup.document.head.append(copy);
  }
  popup.document.title = "Narto Studio · Janela flutuante";
  popup.document.body.className = "relative m-0 h-dvh overflow-hidden bg-black";
  surface.dataset.pip = "true";
  const playing = !video.paused;
  const restore = () => {
    delete surface.dataset.pip;
    if (marker.parentNode?.isConnected) marker.replaceWith(surface);
    else surface.remove();
    placeholder.remove();
    if (playing && video.paused && surface.isConnected)
      void video.play().catch(() => {});
    closed();
  };
  popup.addEventListener("pagehide", restore, { once: true });
  popup.document.body.append(surface);
  if (playing && video.paused) void video.play().catch(() => {});
  return popup;
}
