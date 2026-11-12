import { ChevronRight, ShieldCheck } from "lucide-react";
import type { Detail, Episode } from "../catalog/contracts";

export function EpisodePanel({
  detail,
  episode,
  select,
}: {
  detail: Detail;
  episode: Episode;
  select: (episode: Episode) => void;
}) {
  return (
    <section
      aria-label="Todos os episódios"
      className="px-4 pb-5 pt-5 sm:px-6 group-data-[fullscreen=true]/player:hidden"
    >
      <div className="mb-4 flex items-center justify-between gap-3">
        <div className="flex items-baseline gap-3">
          <h3 className="text-sm font-medium tracking-wide text-white/90">
            Todos os episódios
          </h3>
          <span className="font-mono text-[11px] tabular-nums text-muted">
            {String(episode.number).padStart(2, "0")}{" "}
            <span className="text-white/20">/</span>{" "}
            {String(detail.episode_count).padStart(2, "0")}
          </span>
        </div>
        <span className="flex items-center gap-1.5 text-[10px] text-white/35">
          <ShieldCheck size={12} className="text-accent/70" />
          <span className="hidden sm:inline">Player sem pop-ups</span>
        </span>
      </div>
      <div className="grid max-h-48 grid-cols-6 gap-2 overflow-y-auto py-1 sm:grid-cols-12">
        {detail.episodes.map((item) => (
          <button
            key={item.sid}
            type="button"
            onClick={() => select(item)}
            aria-label={`Reproduzir episódio ${item.number}`}
            aria-pressed={item.sid === episode.sid}
            className={`group/episode relative flex min-h-11 items-center justify-center rounded-lg border font-mono text-xs tabular-nums transition duration-200 ${item.sid === episode.sid ? "border-accent/70 bg-accent/15 font-semibold text-accent ring-1 ring-accent/15" : "border-white/6 bg-white/3 text-white/55 hover:border-white/20 hover:bg-white/8 hover:text-white"}`}
          >
            {item.sid === episode.sid ? (
              <span className="absolute inset-y-3 left-0 w-0.5 rounded-r bg-accent" />
            ) : null}
            {String(item.number).padStart(2, "0")}
            {item.sid === episode.sid ? (
              <ChevronRight
                size={10}
                className="absolute right-1 text-accent/70"
              />
            ) : null}
          </button>
        ))}
      </div>
    </section>
  );
}
