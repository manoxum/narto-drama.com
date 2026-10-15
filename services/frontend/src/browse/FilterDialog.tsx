import { useState } from "react";
import { X } from "lucide-react";
import { useDialog } from "../shell/useDialog";
import { audioOptions, statusOptions, emptyFilters } from "./filters";
import type { Filters, Facets } from "./filters";
interface Props {
  value: Filters;
  facets: Facets;
  change: (f: Filters) => void;
}
const field =
  "min-h-12 w-full rounded-xl border border-white/10 bg-panel px-3 text-sm text-white";
export function FilterDialog({
  value,
  facets,
  change,
  close,
}: Props & { close: () => void }) {
  const [draft, setDraft] = useState(value);
  const [genreQuery, setGenreQuery] = useState("");
  const ref = useDialog(close);
  const years = [
    ...new Set([
      ...facets.years.map(String),
      ...(draft.year && draft.year !== "-1" ? [draft.year] : []),
    ]),
  ]
    .sort()
    .reverse();
  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-black/75 p-3 backdrop-blur-sm sm:items-center"
      onClick={(e) => {
        if (e.target === e.currentTarget) close();
      }}
    >
      <div
        ref={ref}
        role="dialog"
        aria-modal="true"
        aria-labelledby="filter-title"
        tabIndex={-1}
        className="flex max-h-[90dvh] w-full max-w-xl flex-col overflow-hidden rounded-3xl border border-white/10 bg-cinema shadow-2xl outline-none"
      >
        <div className="flex items-center justify-between border-b border-white/8 px-6 py-4">
          <h2 id="filter-title" className="text-xl font-semibold">
            Afinar a descoberta
          </h2>
          <button
            aria-label="Fechar filtros"
            onClick={close}
            className="rounded-full p-3 text-muted hover:bg-white/5"
          >
            <X size={20} />
          </button>
        </div>
        <div className="space-y-6 overflow-y-auto px-6 py-5">
          <fieldset>
            <legend className="mb-3 text-sm font-medium">Géneros</legend>
            <input
              aria-label="Procurar género"
              placeholder="Encontrar género…"
              value={genreQuery}
              onChange={(e) => setGenreQuery(e.target.value)}
              className={field}
            />
            <div className="mt-3 flex max-h-40 flex-wrap gap-2 overflow-y-auto pr-1">
              {Array.from(new Set([...draft.genres, ...facets.genres]))
                .filter((g) =>
                  g
                    .toLocaleLowerCase()
                    .includes(genreQuery.toLocaleLowerCase()),
                )
                .map((g) => (
                  <label
                    key={g}
                    className={`flex min-h-10 cursor-pointer items-center gap-2 rounded-full border px-3 text-xs ${draft.genres.includes(g) ? "border-accent/40 bg-accent/10 text-accent" : "border-white/10 text-muted"}`}
                  >
                    <input
                      type="checkbox"
                      checked={draft.genres.includes(g)}
                      disabled={
                        !draft.genres.includes(g) && draft.genres.length >= 20
                      }
                      onChange={(e) =>
                        setDraft({
                          ...draft,
                          genres: e.target.checked
                            ? [...draft.genres, g]
                            : draft.genres.filter((v) => v !== g),
                        })
                      }
                      className="accent-accent"
                    />
                    {g}
                  </label>
                ))}
            </div>
          </fieldset>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <label className="space-y-2 text-xs text-muted">
              <span>Dublagem</span>
              <select
                className={field}
                aria-label="Dublagem"
                value={draft.audio}
                onChange={(e) => setDraft({ ...draft, audio: e.target.value })}
              >
                {audioOptions.map(([v, l]) => (
                  <option key={v} value={v}>
                    {l}
                  </option>
                ))}
              </select>
            </label>
            <label className="space-y-2 text-xs text-muted">
              <span>Ano</span>
              <select
                className={field}
                aria-label="Ano"
                value={draft.year}
                onChange={(e) => setDraft({ ...draft, year: e.target.value })}
              >
                <option value="">Qualquer ano</option>
                {years.map((y) => (
                  <option key={y} value={y}>
                    {y}
                  </option>
                ))}
                <option value="-1">Não informado</option>
              </select>
            </label>
            <label className="space-y-2 text-xs text-muted">
              <span>Estado</span>
              <select
                className={field}
                aria-label="Estado"
                value={draft.status}
                onChange={(e) => setDraft({ ...draft, status: e.target.value })}
              >
                {statusOptions.map(([v, l]) => (
                  <option key={v} value={v}>
                    {l}
                  </option>
                ))}
              </select>
            </label>
          </div>
          <p className="text-xs leading-5 text-muted">
            Vários géneros incluem séries de qualquer um deles. Dados não
            publicados ficam como “Não informado”.
          </p>
        </div>
        <div className="flex gap-3 border-t border-white/8 px-6 py-4">
          <button
            className="min-h-12 rounded-xl px-4 text-sm text-muted"
            onClick={() => setDraft({ ...emptyFilters, sort: draft.sort })}
          >
            Limpar
          </button>
          <button
            className="min-h-12 flex-1 rounded-xl bg-accent px-5 text-sm font-semibold text-white"
            onClick={() => {
              change(draft);
              close();
            }}
          >
            Ver resultados
          </button>
        </div>
      </div>
    </div>
  );
}
