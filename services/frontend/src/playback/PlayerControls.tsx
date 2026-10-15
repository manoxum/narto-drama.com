import { ArrowLeft, ArrowRight } from "lucide-react";
interface Props {
  canPrevious: boolean;
  canNext: boolean;
  previous: () => void;
  next: () => void;
  autoNext: boolean;
  setAutoNext: (value: boolean) => void;
  speed: string;
  setSpeed: (value: string) => void;
}
export function PlayerControls({
  canPrevious,
  canNext,
  previous,
  next,
  autoNext,
  setAutoNext,
  speed,
  setSpeed,
}: Props) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-4 border-b border-white/8 p-4 sm:px-6">
      <div className="flex gap-3">
        <button
          disabled={!canPrevious}
          onClick={previous}
          aria-label="Episódio anterior"
          className="flex items-center gap-1 rounded-lg border border-white/10 px-3 py-2 text-xs disabled:opacity-30"
        >
          <ArrowLeft size={14} /> Anterior
        </button>
        <button
          disabled={!canNext}
          onClick={next}
          aria-label="Próximo episódio"
          className="flex items-center gap-1 rounded-lg bg-accent px-3 py-2 text-xs disabled:opacity-30"
        >
          Próximo <ArrowRight size={14} />
        </button>
      </div>
      <div className="flex items-center gap-5 text-xs text-muted">
        <label className="flex items-center gap-2">
          <input
            type="checkbox"
            checked={autoNext}
            onChange={(e) => setAutoNext(e.target.checked)}
            className="accent-accent"
          />{" "}
          Reprodução contínua
        </label>
        <label className="flex items-center gap-2">
          Velocidade
          <select
            value={speed}
            onChange={(e) => {
              setSpeed(e.target.value);
            }}
            className="rounded border border-white/10 bg-panel p-1 text-white"
          >
            {["0.75", "1", "1.25", "1.5", "2"].map((v) => (
              <option key={v} value={v}>
                {v}×
              </option>
            ))}
          </select>
        </label>
      </div>
    </div>
  );
}
