import { request } from "../catalog/api";
import type { Detail, Episode } from "../catalog/contracts";
import { bundle, put, reserve } from "./database";
interface Asset {
  uid: string;
  state: string;
  main: string;
  subtitle: string;
  hls: boolean;
  bytes: number;
  parts: { name: string; mime: string; size: number }[];
}
const active = new Map<string, Promise<void>>();
async function transfer(
  detail: Detail,
  episode: Episode,
  pinned: boolean,
  signal: AbortSignal,
  status: (message: string) => void,
) {
  const old = await bundle(episode.sid);
  if (old) {
    if (pinned && !old.pinned) await put({ ...old, pinned: true });
    return;
  }
  const path = `/episodes/${encodeURIComponent(episode.sid)}/download`;
  let asset = await request<Asset>(path, {
    method: "POST",
    body: "{}",
    signal,
  });
  for (let i = 0; asset.state !== "ready" && i < 180; i++) {
    if (["failed", "expired"].includes(asset.state))
      throw new Error(
        "A fonte não permitiu concluir o download. Tenta novamente.",
      );
    status("A preparar o vídeo no servidor…");
    await new Promise<void>((resolve, reject) => {
      const timer = setTimeout(() => {
        signal.removeEventListener("abort", abort);
        resolve();
      }, 2000);
      const abort = () => {
        clearTimeout(timer);
        reject(new DOMException("Cancelled", "AbortError"));
      };
      signal.addEventListener("abort", abort, { once: true });
      if (signal.aborted) abort();
    });
    asset = await request<Asset>(path, { signal });
  }
  if (
    asset.state !== "ready" ||
    !Array.isArray(asset.parts) ||
    asset.bytes > 200 << 20
  )
    throw new Error(
      "O vídeo ainda não está pronto. Tenta novamente mais tarde.",
    );
  if (asset.hls) {
    const { default: Hls } = await import("hls.js");
    if (!Hls.isSupported())
      throw new Error(
        "Este navegador não suporta HLS offline. Usa um navegador com Media Source ou baixa um vídeo MP4.",
      );
  }
  await reserve(asset.bytes, episode.sid);
  const files: Record<string, Blob> = {};
  let downloaded = 0;
  for (const part of asset.parts) {
    if (
      !/^(part-\d{4}|video\.mp4|(index|video|audio)\.m3u8|subtitle\.vtt)$/.test(
        part.name,
      )
    )
      throw new Error("Download inválido.");
    const response = await fetch(
      `/api/media/${encodeURIComponent(asset.uid)}/${part.name}`,
      { signal },
    );
    if (!response.ok)
      throw new Error("O download foi interrompido. Tenta novamente.");
    const data = await response.blob();
    if (data.size !== part.size) throw new Error("Download incompleto.");
    files[part.name] = new Blob([data], { type: part.mime });
    downloaded += data.size;
    status(`A baixar: ${Math.round((downloaded / asset.bytes) * 100)}%`);
  }
  if (!files[asset.main] || downloaded !== asset.bytes)
    throw new Error("Download incompleto.");
  await put({
    sid: episode.sid,
    detail,
    episode,
    pinned,
    updated: Date.now(),
    bytes: asset.bytes,
    main: asset.main,
    subtitle: asset.subtitle,
    hls: asset.hls,
    files,
  });
  if (pinned) await navigator.storage?.persist?.();
  status("Disponível offline");
}
export async function download(
  detail: Detail,
  episode: Episode,
  pinned: boolean,
  signal: AbortSignal,
  status: (message: string) => void = () => {},
) {
  const pending = active.get(episode.sid);
  if (pending) {
    try {
      await pending;
    } catch (error) {
      if (
        signal.aborted ||
        !(error instanceof DOMException) ||
        error.name !== "AbortError"
      )
        throw error;
      if (active.get(episode.sid) === pending) active.delete(episode.sid);
      return download(detail, episode, pinned, signal, status);
    }
    if (pinned) {
      const old = await bundle(episode.sid);
      if (old) await put({ ...old, pinned: true });
    }
    return;
  }
  const work = transfer(detail, episode, pinned, signal, status);
  active.set(episode.sid, work);
  try {
    await work;
  } finally {
    if (active.get(episode.sid) === work) active.delete(episode.sid);
  }
}
