import { ChevronLeft, ChevronRight, ArrowUpRight, Film } from "lucide-react";
import { FilterBar } from "../browse/FilterBar";
import type { Filters, Facets } from "../browse/filters";
import { SeriesCard, SearchStatus } from "../catalog";
import type { Series } from "../catalog";
import type { ReactNode } from "react";
import { Carousel } from "../home/Carousel";
interface Props {
  carousel?: boolean;
  children?: ReactNode;
  query: string;
  sourceSearch?: string;
  items: Series[];
  title: string;
  total: number;
  filters: Filters;
  facets: Facets;
  setFilters: (v: Filters) => void;
  page: number;
  pages: number;
  setPage: (v: number) => void;
  loading: boolean;
  open: (s: Series) => void;
  follow: (key: string) => void;
  followed: (key: string) => boolean;
  busy: string;
}
export function CatalogSection(p: Props) {
  return (
    <section
      aria-label={p.title}
      className={p.carousel ? "mt-5" : "mt-12"}
      aria-busy={p.loading}
    >
      <div className="mb-7 flex flex-wrap items-end justify-between gap-5">
        <div>
          <div className="mb-2 flex items-center gap-2 text-[10px] tracking-[.19em] text-muted">
            <span className="h-px w-5 bg-white/25" /> O TEU TEMPO, A TUA
            HISTÓRIA
          </div>
          <h2 className="text-2xl font-semibold tracking-tight">
            {p.title}
            <span className="ml-3 text-sm font-normal text-muted">
              {p.total > 0 ? `${p.total} séries` : ""}
            </span>
          </h2>
        </div>
        <FilterBar value={p.filters} facets={p.facets} change={p.setFilters} />
      </div>
      {p.children}
      {p.query ? (
        <SearchStatus state={p.sourceSearch} sort={p.filters.sort} />
      ) : null}
      {p.loading ? (
        <div
          role="status"
          aria-label="A carregar catálogo"
          className="grid grid-cols-2 gap-5 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-6"
        >
          {Array.from({ length: 6 }, (_, i) => (
            <div
              key={i}
              className="aspect-[3/4] animate-pulse rounded-xl bg-panel"
            />
          ))}
        </div>
      ) : p.items.length ? (
        p.carousel ? (
          <Carousel title="Para descobrir">
            {p.items.map((s) => (
              <SeriesCard
                key={s.sid}
                series={s}
                open={p.open}
                follow={p.follow}
                followed={p.followed(s.sid)}
                busy={p.busy === s.sid}
              />
            ))}
          </Carousel>
        ) : (
          <div className="grid grid-cols-2 gap-x-4 gap-y-8 sm:grid-cols-3 sm:gap-x-5 lg:grid-cols-4 xl:grid-cols-6">
            {p.items.map((s, i) => (
              <SeriesCard
                key={s.sid}
                series={s}
                query={p.query}
                open={p.open}
                follow={p.follow}
                followed={p.followed(s.sid)}
                busy={p.busy === s.sid}
                index={i}
              />
            ))}
          </div>
        )
      ) : (
        <div className="flex flex-col items-center rounded-xl border border-dashed border-white/15 py-16 text-center">
          <Film size={28} className="mb-4 text-muted" />
          <h3 className="text-lg">Ainda não há histórias aqui</h3>
          <p className="mt-2 max-w-sm px-5 text-sm leading-6 text-muted">
            Experimenta outra pesquisa ou guarda séries na tua lista. Se o
            catálogo estiver vazio, aguarda a primeira sincronização.
          </p>
        </div>
      )}
      {p.pages > 1 ? (
        <nav
          aria-label="Paginação"
          className="mt-10 flex items-center justify-center gap-5"
        >
          <button
            aria-label="Página anterior"
            disabled={p.page <= 1 || p.loading}
            onClick={() => p.setPage(p.page - 1)}
            className="rounded-full border border-white/10 p-2 disabled:opacity-30"
          >
            <ChevronLeft size={18} />
          </button>
          <span className="text-xs text-muted">
            Página <span className="text-white">{p.page}</span> de {p.pages}
          </span>
          <button
            aria-label="Página seguinte"
            disabled={p.page >= p.pages || p.loading}
            onClick={() => p.setPage(p.page + 1)}
            className="rounded-full border border-white/10 p-2 disabled:opacity-30"
          >
            <ChevronRight size={18} />
          </button>
        </nav>
      ) : null}
      <div className="mt-12 flex flex-wrap items-center justify-between gap-5 rounded-xl border border-white/8 bg-panel/60 px-6 py-6">
        <div>
          <h3 className="font-display text-xl italic">Só mais um episódio.</h3>
          <p className="mt-1 text-xs text-muted">
            Histórias curtas para momentos que são só teus.
          </p>
        </div>
        <a
          href="https://edge.narto-drama.com/?lang=pt-PT"
          target="_blank"
          rel="noreferrer"
          className="flex items-center gap-2 text-xs text-white/65 hover:text-white"
        >
          Conhece a fonte <ArrowUpRight size={15} />
        </a>
      </div>
    </section>
  );
}
