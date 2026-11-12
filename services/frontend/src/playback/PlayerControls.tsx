import {
  ArrowLeft,
  ArrowRight,
  Captions,
  Gauge,
  Repeat2,
  ChevronDown,
} from "lucide-react";
import { SettingToggle } from "../playbackpanel/SettingToggle";
interface Props {
  subtitles: boolean;
  subtitleError: string;
  captions: boolean;
  toggleCaptions: () => void;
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
  subtitles,
  subtitleError,
  captions,
  toggleCaptions,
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
    <section
      aria-label="Controlos de reprodução"
      className="border-b border-white/6 px-4 py-4 sm:px-6"
    >
      <div className="flex flex-col justify-between gap-4 md:flex-row md:items-center">
        <div className="flex shrink-0 items-center gap-2">
          <button
            type="button"
            disabled={!canPrevious}
            onClick={previous}
            aria-label="Episódio anterior"
            className="flex min-h-11 items-center gap-2 rounded-lg border border-white/8 bg-white/3 px-4 text-xs text-white/65 transition enabled:hover:bg-white/8 enabled:hover:text-white disabled:cursor-default disabled:opacity-30"
          >
            <ArrowLeft size={15} /> Anterior
          </button>
          <button
            type="button"
            disabled={!canNext}
            onClick={next}
            aria-label="Próximo episódio"
            className="flex min-h-11 items-center gap-4 rounded-lg bg-accent px-4 text-xs font-medium text-white shadow-lg shadow-accent/10 transition enabled:hover:brightness-110 disabled:cursor-default disabled:opacity-30"
          >
            Próximo <ArrowRight size={15} />
          </button>
        </div>
        <div className="grid grid-cols-2 items-center gap-2 md:flex md:gap-3">
          <button
            type="button"
            aria-label="Legendas"
            aria-pressed={subtitles && captions}
            disabled={!subtitles}
            onClick={toggleCaptions}
            title={
              subtitles
                ? "Ligar ou desligar legendas"
                : "Sem legendas disponíveis neste episódio"
            }
            className="flex min-h-11 items-center justify-center gap-2 rounded-lg border border-white/8 px-3 text-xs text-white/45 transition hover:bg-white/5 aria-pressed:border-accent/20 aria-pressed:bg-accent/8 aria-pressed:text-accent disabled:cursor-default disabled:opacity-35"
          >
            <Captions size={17} />
            <span>Legendas</span>
            <span
              aria-hidden="true"
              className={`size-1.5 rounded-full ${subtitles && captions ? "bg-accent" : "bg-white/20"}`}
            />
          </button>
          <label className="relative flex min-h-11 items-center justify-center gap-2 rounded-lg border border-white/8 px-3 text-xs text-white/55">
            <Gauge size={15} aria-hidden="true" />
            <span className="sr-only">Velocidade</span>
            <select
              aria-label="Velocidade"
              value={speed}
              onChange={(event) => setSpeed(event.target.value)}
              className="cursor-pointer appearance-none bg-transparent py-2 pr-5 text-white outline-none"
            >
              {["0.75", "1", "1.25", "1.5", "2"].map((value) => (
                <option key={value} value={value}>
                  {value}×
                </option>
              ))}
            </select>
            <ChevronDown
              size={12}
              className="pointer-events-none absolute right-3 text-white/35"
            />
          </label>
          <div className="col-span-2 md:ml-1 md:border-l md:border-white/8 md:pl-2">
            <SettingToggle
              label="Reprodução contínua"
              checked={autoNext}
              change={setAutoNext}
              icon={<Repeat2 size={15} />}
            />
          </div>
        </div>
      </div>
      {subtitleError ? (
        <p role="status" className="mt-3 text-xs text-accent/90">
          {subtitleError}
        </p>
      ) : null}
    </section>
  );
}
