import { useEffect, useState, type RefObject } from "react";
import { Maximize, Minimize } from "lucide-react";

export function FullscreenButton({
  target,
}: {
  target: RefObject<HTMLDivElement | null>;
}) {
  const [active, setActive] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    const element = target.current;
    const changed = () => {
      const fullscreen = document.fullscreenElement === element;
      if (element) element.dataset.fullscreen = String(fullscreen);
      setActive(fullscreen);
    };
    const fallbackExit = (event: KeyboardEvent) => {
      if (event.key !== "Escape") return;
      if (
        element?.dataset.fullscreen === "true" &&
        !document.fullscreenElement
      ) {
        element.dataset.fullscreen = "false";
        setActive(false);
        event.stopImmediatePropagation();
      }
    };
    document.addEventListener("fullscreenchange", changed);
    document.addEventListener("keydown", fallbackExit, true);
    return () => {
      document.removeEventListener("fullscreenchange", changed);
      document.removeEventListener("keydown", fallbackExit, true);
      if (document.fullscreenElement === element)
        void document.exitFullscreen();
    };
  }, [target]);
  const toggle = async () => {
    setError("");
    try {
      if (active && !document.fullscreenElement) {
        if (target.current) target.current.dataset.fullscreen = "false";
        setActive(false);
      } else if (document.fullscreenElement) await document.exitFullscreen();
      else if (document.fullscreenEnabled && target.current?.requestFullscreen)
        await target.current.requestFullscreen();
      else {
        if (!target.current) throw new Error();
        target.current.dataset.fullscreen = "true";
        setActive(true);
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
