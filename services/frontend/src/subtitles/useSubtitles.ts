import { useEffect, useRef, useState } from "react";
import type { RefObject } from "react";
import { request } from "../catalog/api";
import { rememberSubtitle } from "../offline/rememberSubtitle";
import { readSubtitle } from "./readSubtitle";

export function useSubtitles(
  video: RefObject<HTMLVideoElement | null>,
  sid: string,
  source: string | null,
) {
  const track = useRef<HTMLTrackElement>(null);
  const [address, setAddress] = useState("");
  const [enabled, setEnabled] = useState(() => {
    try {
      return localStorage.getItem("narto-subtitles") !== "false";
    } catch {
      return true;
    }
  });
  const [error, setError] = useState("");
  const [embedded, setEmbedded] = useState(false);
  useEffect(() => {
    if (source === null) return;
    const controller = new AbortController();
    let disposed = false;
    const deadline = setTimeout(() => controller.abort(), 20000);
    let object = "";
    setAddress("");
    setError("");
    void (async () => {
      const raw =
        source ||
        (navigator.onLine
          ? (
              await request<{ subtitle: string }>(
                `/episodes/${encodeURIComponent(sid)}/subtitles`,
                { signal: controller.signal },
              )
            ).subtitle
          : "");
      if (!raw || controller.signal.aborted) return;
      const data = await readSubtitle(
        await fetch(raw, { signal: controller.signal }),
      );
      if (controller.signal.aborted) return;
      object = URL.createObjectURL(data);
      setAddress(object);
      if (!raw.startsWith("blob:"))
        void rememberSubtitle(sid, data).catch(() => {});
    })()
      .catch(() => {
        if (!disposed)
          setError(
            source
              ? "Não foi possível carregar as legendas."
              : "Não foi possível verificar as legendas.",
          );
      })
      .finally(() => clearTimeout(deadline));
    return () => {
      disposed = true;
      clearTimeout(deadline);
      controller.abort();
      if (object) URL.revokeObjectURL(object);
    };
  }, [sid, source]);
  const apply = () => {
    if (track.current)
      track.current.track.mode = enabled ? "showing" : "disabled";
  };
  useEffect(() => {
    const element = video.current;
    if (!element) return;
    const tracks = () =>
      Array.from(element.textTracks).filter(
        (item) => item.kind === "subtitles" || item.kind === "captions",
      );
    const select = () => {
      const all = tracks();
      setEmbedded(all.length > 0);
      const selected =
        track.current?.track ??
        all.find((item) => item.language.startsWith("pt")) ??
        all[0];
      for (const item of all)
        item.mode = enabled && item === selected ? "showing" : "disabled";
    };
    const update = () => setEmbedded(tracks().length > 0);
    element.textTracks.addEventListener("addtrack", select);
    element.textTracks.addEventListener("removetrack", update);
    select();
    return () => {
      element.textTracks.removeEventListener("addtrack", select);
      element.textTracks.removeEventListener("removetrack", update);
    };
  }, [video, enabled, address]);
  useEffect(() => {
    if (track.current)
      track.current.track.mode = enabled ? "showing" : "disabled";
    try {
      localStorage.setItem("narto-subtitles", String(enabled));
    } catch {
      /* private storage may be unavailable */
    }
  }, [enabled, address, video]);
  return {
    address,
    track,
    enabled,
    toggle: () => setEnabled((value) => !value),
    apply,
    error,
    available: !!address || embedded,
  };
}
