import { useEffect, useState, type RefObject } from "react";
import { Maximize, Minimize } from "lucide-react";

export function FullscreenButton({
  target,
  video,
}: {
  target: RefObject<HTMLDivElement | null>;
  video: RefObject<HTMLVideoElement | null>;
}) {
  const [active, setActive] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    const element = target.current;
    const changed = () =>
      setActive(document.fullscreenElement === target.current);
    document.addEventListener("fullscreenchange", changed);
    return () => {
      document.removeEventListener("fullscreenchange", changed);
      if (document.fullscreenElement === element)
        void document.exitFullscreen();
    };
  }, [target]);
  const toggle = async () => {
    setError("");
    try {
      if (document.fullscreenElement) await document.exitFullscreen();
      else if (target.current?.requestFullscreen)
        await target.current.requestFullscreen();
      else {
        const native = video.current as
          (HTMLVideoElement & { webkitEnterFullscreen?: () => void }) | null;
        if (!native?.webkitEnterFullscreen) throw new Error();
        native.webkitEnterFullscreen();
      }
    } catch {
      setError("Não foi possível abrir o ecrã completo neste navegador.");
    }
  };
  return (
    <div className="flex items-center gap-2">
      <button
        onClick={() => void toggle()}
        aria-label={active ? "Sair do ecrã completo" : "Ecrã completo"}
        className="rounded-full p-2 hover:bg-white/10"
      >
        {active ? <Minimize size={20} /> : <Maximize size={20} />}
      </button>
      {error ? (
        <span role="status" className="text-xs text-muted">
          {error}
        </span>
      ) : null}
    </div>
  );
}
