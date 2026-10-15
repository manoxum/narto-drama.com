import { useState } from "react";
import { createPortal } from "react-dom";
import { SlidersHorizontal, ArrowDownWideNarrow, X } from "lucide-react";
import { FilterDialog } from "./FilterDialog";
import {
  sortOptions,
  audioOptions,
  statusOptions,
  emptyFilters,
  filterCount,
} from "./filters";
import type { Filters, Facets } from "./filters";
interface Props {
  value: Filters;
  facets: Facets;
  change: (f: Filters) => void;
}
export function FilterBar(p: Props) {
  const [open, setOpen] = useState(false);
  const count = filterCount(p.value);
  return (
    <>
      <div className="flex max-w-full items-center gap-2">
        <button
          onClick={() => setOpen(true)}
          aria-label="Filtros avançados"
          className={`flex min-h-12 items-center gap-2 rounded-xl border px-4 text-sm transition ${count ? "border-accent/40 bg-accent/10 text-accent" : "border-white/10 text-white/80 hover:bg-white/5"}`}
        >
          <SlidersHorizontal size={17} />
          <span>Filtros</span>
          {count ? (
            <span className="rounded-full bg-accent px-1.5 text-[11px] text-white">
              {count}
            </span>
          ) : null}
        </button>
        <label className="flex min-h-12 min-w-0 items-center gap-2 rounded-xl border border-white/10 px-3 text-muted">
          <ArrowDownWideNarrow size={16} className="shrink-0" />
          <span className="sr-only">Ordenar séries</span>
          <select
            className="min-w-0 max-w-48 bg-transparent text-xs text-white outline-none"
            value={p.value.sort}
            onChange={(e) => p.change({ ...p.value, sort: e.target.value })}
          >
            {sortOptions.map(([v, label]) => (
              <option key={v} value={v}>
                {label}
              </option>
            ))}
          </select>
        </label>
      </div>
      {count ? (
        <div
          className="flex w-full flex-wrap gap-2"
          aria-label="Filtros ativos"
        >
          {p.value.genres.map((g) => (
            <button
              key={g}
              className="flex min-h-10 items-center gap-2 rounded-full bg-white/5 px-3 text-xs"
              aria-label={`Remover género ${g}`}
              onClick={() =>
                p.change({
                  ...p.value,
                  genres: p.value.genres.filter((v) => v !== g),
                })
              }
            >
              {g}
              <X size={12} />
            </button>
          ))}
          {[
            p.value.audio &&
              audioOptions.find(([v]) => v === p.value.audio)?.[1],
            p.value.year &&
              (p.value.year === "-1" ? "Ano não informado" : p.value.year),
            p.value.status &&
              statusOptions.find(([v]) => v === p.value.status)?.[1],
          ]
            .filter(Boolean)
            .map((v) => (
              <span
                key={String(v)}
                className="flex min-h-10 items-center rounded-full bg-white/5 px-3 text-xs text-muted"
              >
                {v}
              </span>
            ))}
          <button
            className="min-h-10 px-2 text-xs text-accent"
            onClick={() => p.change({ ...emptyFilters, sort: p.value.sort })}
          >
            Limpar filtros
          </button>
        </div>
      ) : null}
      {(p.value.sort === "popular" && !p.facets.popularity) ||
      (p.value.sort === "views" && !p.facets.views) ? (
        <p role="status" className="w-full text-xs text-muted">
          A fonte ainda não publicou estas métricas no catálogo guardado.
        </p>
      ) : null}
      {open
        ? createPortal(
            <FilterDialog {...p} close={() => setOpen(false)} />,
            document.body,
          )
        : null}
    </>
  );
}
