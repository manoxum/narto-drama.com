import { useEffect, useRef, useState, type RefObject } from "react";
import { createPortal } from "react-dom";
import { Captions, PictureInPicture2, Undo2 } from "lucide-react";
import { FullscreenButton } from "../playback/FullscreenButton";
import { openPictureWindow, pictureWindowAPI } from "./window";

interface Props {
  target: RefObject<HTMLDivElement | null>;
  video: RefObject<HTMLVideoElement | null>;
  captions: { available: boolean; enabled: boolean; toggle: () => void };
}
export function PlayerWindows({ target, video, captions }: Props) {
  const current = useRef<Window | null>(null);
  const alive = useRef(true);
  const [popup, setPopup] = useState<Window | null>(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const supported = !!pictureWindowAPI();
  const open = async () => {
    if (current.current) {
      current.current.close();
      return;
    }
    if (!video.current || busy) return;
    setBusy(true);
    setError("");
    try {
      const win = await openPictureWindow(video.current, () => {
        current.current = null;
        if (alive.current) setPopup(null);
      });
      if (!alive.current) {
        win.close();
        return;
      }
      current.current = win;
      setPopup(win);
    } catch {
      setError("Não foi possível abrir a janela flutuante.");
    } finally {
      setBusy(false);
    }
  };
  const latest = useRef(open);
  latest.current = open;
  useEffect(() => {
    alive.current = true;
    const element = video.current;
    if (element && supported) element.disablePictureInPicture = true;
    try {
      if (supported)
        navigator.mediaSession?.setActionHandler(
          "enterpictureinpicture" as MediaSessionAction,
          () => void latest.current(),
        );
    } catch {
      /* Optional browser action. */
    }
    return () => {
      alive.current = false;
      current.current?.close();
      if (element) element.disablePictureInPicture = false;
      try {
        if (supported)
          navigator.mediaSession?.setActionHandler(
            "enterpictureinpicture" as MediaSessionAction,
            null,
          );
      } catch {
        /* Optional browser action. */
      }
    };
  }, [video, supported]);
  return (
    <div className="flex items-center gap-1">
      {supported ? (
        <button
          type="button"
          disabled={busy}
          onClick={() => void open()}
          aria-label={popup ? "Voltar ao leitor" : "Janela flutuante"}
          title="Janela flutuante com legendas"
          className="rounded-full p-2 text-white/70 transition hover:bg-white/10 hover:text-white disabled:opacity-40"
        >
          <PictureInPicture2 size={20} />
        </button>
      ) : null}
      {!popup ? <FullscreenButton target={target} /> : null}
      {error ? (
        <span role="status" className="text-xs text-muted">
          {error}
        </span>
      ) : null}
      {popup
        ? createPortal(
            <div className="pointer-events-none absolute inset-x-0 top-0 z-10 flex justify-end gap-2 bg-gradient-to-b from-black/60 to-transparent p-3">
              <button
                type="button"
                aria-label="Legendas"
                aria-pressed={captions.enabled}
                disabled={!captions.available}
                onClick={captions.toggle}
                className="pointer-events-auto rounded-full bg-black/40 p-2 text-white aria-pressed:text-accent disabled:opacity-40"
              >
                <Captions size={19} />
              </button>
              <button
                type="button"
                aria-label="Voltar ao leitor"
                onClick={() => popup.close()}
                className="pointer-events-auto rounded-full bg-black/40 p-2 text-white"
              >
                <Undo2 size={19} />
              </button>
            </div>,
            popup.document.body,
          )
        : null}
    </div>
  );
}
