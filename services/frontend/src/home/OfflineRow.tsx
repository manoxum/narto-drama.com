import { Download, Play } from "lucide-react";
import type { Entry } from "../offline/database";
import { Carousel } from "./Carousel";
import { offlineSeries } from "./sections";
export function OfflineRow({
  entries,
  pinned,
  play,
}: {
  entries: Entry[];
  pinned: boolean;
  play: (entry: Entry) => void;
}) {
  const items = offlineSeries(entries, pinned);
  if (!items.length) return null;
  return (
    <Carousel
      title={pinned ? "Guardados offline" : "Prontos para ver"}
      description={
        pinned
          ? "As tuas séries, mesmo sem ligação"
          : "Episódios temporários disponíveis neste dispositivo"
      }
    >
      {items.map(({ entry, count }) => (
        <button
          key={entry.detail.sid}
          onClick={() => play(entry)}
          aria-label={`Assistir offline: ${entry.detail.title} · episódio ${entry.episode.number}`}
          className="group block w-full text-left"
        >
          <span className="relative block aspect-[3/4] overflow-hidden rounded-lg bg-panel">
            <img
              src={entry.detail.poster}
              alt=""
              loading="lazy"
              referrerPolicy="no-referrer"
              className="size-full object-cover"
            />
            <span className="absolute inset-0 bg-gradient-to-t from-black/85 via-transparent to-transparent" />
            <span className="absolute right-2 top-2 rounded-md bg-black/60 p-2 text-[#6cd8b6]">
              <Download size={15} />
            </span>
            <span className="absolute bottom-3 left-3 flex items-center gap-2 text-xs">
              <Play size={14} fill="currentColor" /> Ep. {entry.episode.number}
            </span>
          </span>
          <span className="mt-3 block line-clamp-2 text-sm font-medium group-hover:text-accent">
            {entry.detail.title.replace(/^\([^)]*\)\s*/, "")}
          </span>
          <span className="mt-1 block text-[11px] text-muted">
            {count}{" "}
            {count === 1 ? "episódio disponível" : "episódios disponíveis"}
          </span>
        </button>
      ))}
    </Carousel>
  );
}
