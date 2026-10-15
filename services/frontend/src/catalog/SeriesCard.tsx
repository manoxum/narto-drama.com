import { Check, Plus, Play } from "lucide-react";
import type { Series } from "./contracts";
import { SearchText } from "./SearchText";
interface Props {
  query?: string;
  series: Series;
  open: (s: Series) => void;
  follow: (key: string) => void;
  followed: boolean;
  busy: boolean;
  index?: number;
}
export function SeriesCard({
  series,
  open,
  follow,
  followed,
  busy,
  index = 0,
  query = "",
}: Props) {
  const title = series.title.replace(/^\([^)]*\)\s*/, "");
  return (
    <article
      className="group reveal min-w-0"
      style={{ animationDelay: `${Math.min(index, 8) * 40}ms` }}
    >
      <div className="relative aspect-[3/4] overflow-hidden rounded-xl bg-panel">
        <button
          onClick={() => open(series)}
          aria-label={`Ver ${title}`}
          className="absolute inset-0 size-full"
        >
          <img
            src={series.poster}
            alt={title}
            loading="lazy"
            referrerPolicy="no-referrer"
            className="size-full object-cover transition duration-500 group-hover:scale-105"
          />
          <div className="absolute inset-0 bg-gradient-to-t from-black/65 via-transparent to-black/20" />
          <span className="absolute bottom-3 left-3 rounded bg-black/40 px-2 py-1 text-[10px] text-white/90 backdrop-blur-md">
            {series.episode_count
              ? `${series.episode_count} episódios`
              : "Ver episódios"}
          </span>
          <span className="absolute inset-0 flex items-center justify-center opacity-0 transition group-hover:opacity-100 group-focus-within:opacity-100">
            <span className="flex size-12 items-center justify-center rounded-full bg-accent shadow-xl">
              <Play size={21} fill="currentColor" />
            </span>
          </span>
        </button>
        <button
          disabled={busy}
          onClick={() => follow(series.sid)}
          aria-label={`${followed ? "Remover" : "Adicionar"} ${title} ${followed ? "da" : "à"} minha lista`}
          aria-pressed={followed}
          className="absolute right-2 top-2 flex size-8 items-center justify-center rounded-full border border-white/20 bg-black/40 text-white backdrop-blur hover:bg-accent"
        >
          {followed ? <Check size={15} /> : <Plus size={15} />}
        </button>
      </div>
      <button
        onClick={() => open(series)}
        className="mt-3 w-full text-left text-sm font-medium leading-5 transition group-hover:text-accent"
      >
        <SearchText text={query ? series.title : title} query={query} />
      </button>
      {query && series.match_score !== undefined ? (
        <p className="mt-2 text-[10px] text-accent">
          Relevância {Math.round(series.match_score * 100)}/100
        </p>
      ) : null}
      <p className="mt-1.5 truncate text-[11px] text-muted">
        {series.tags.slice(0, 2).join(" · ") || "Drama curto"}
      </p>
      {query && series.synopsis ? (
        <p className="mt-2 line-clamp-2 text-[11px] leading-5 text-muted">
          <SearchText text={series.synopsis} query={query} />
        </p>
      ) : null}
    </article>
  );
}
