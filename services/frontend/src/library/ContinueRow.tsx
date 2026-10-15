import { Play } from "lucide-react";
import type { LibraryEntry, Series } from "../catalog/contracts";
import { Carousel } from "../home/Carousel";
import { continuing } from "../home/sections";
export function ContinueRow({
  entries,
  open,
}: {
  entries: LibraryEntry[];
  open: (series: Series) => void;
}) {
  const items = continuing(entries);
  if (!items.length) return null;
  return (
    <Carousel
      title="Continuar a assistir"
      description="Retoma as histórias que já começaste"
      wide
    >
      {items.map((entry) => (
        <button
          key={entry.series.sid}
          onClick={() => open(entry.series)}
          aria-label={`Continuar ${entry.series.title} · ${entry.completed ? "próximo episódio" : `episódio ${entry.episode_number}`}`}
          className="group flex min-h-32 w-full gap-4 rounded-lg bg-panel p-3 text-left transition hover:bg-white/5"
        >
          <img
            src={entry.series.poster}
            alt=""
            loading="lazy"
            referrerPolicy="no-referrer"
            className="h-28 w-20 rounded-md object-cover"
          />
          <span className="flex min-w-0 flex-1 flex-col justify-center">
            <span className="line-clamp-2 text-sm font-medium group-hover:text-accent">
              {entry.series.title.replace(/^\([^)]*\)\s*/, "")}
            </span>
            <span className="mt-2 text-xs text-muted">
              {entry.completed
                ? "Próximo episódio"
                : `Ep. ${entry.episode_number} · ${Math.floor(entry.position / 60)} min vistos`}
            </span>
            <span className="mt-4 h-0.5 rounded-full bg-white/10">
              <span
                className="block h-full rounded-full bg-accent"
                style={{
                  width: `${Math.max(0, Math.min(100, entry.completed ? 0 : entry.duration ? (entry.position / entry.duration) * 100 : 0))}%`,
                }}
              />
            </span>
          </span>
          <Play size={16} className="self-center text-accent" />
        </button>
      ))}
    </Carousel>
  );
}
