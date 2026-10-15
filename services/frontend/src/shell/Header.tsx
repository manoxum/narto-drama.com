import {
  Search,
  ArrowUpRight,
  Film,
  Bookmark,
  History,
  Smartphone,
} from "lucide-react";
export type View = "discover" | "list" | "history";
interface Props {
  view: View;
  onView: (v: View) => void;
  query: string;
  onQuery: (v: string) => void;
  count: number;
  onPair: () => void;
}
export function Header({ view, onView, query, onQuery, count, onPair }: Props) {
  return (
    <header className="sticky top-0 z-20 border-b border-white/8 bg-cinema/95 backdrop-blur-xl">
      <div className="mx-auto flex max-w-[1500px] items-center justify-between gap-5 px-5 py-5 sm:px-10 lg:px-16">
        <button
          onClick={() => onView("discover")}
          aria-label="Narto Studio início"
          className="flex shrink-0 items-center gap-3"
        >
          <span className="flex size-10 items-center justify-center">
            <img src="/icon.svg" alt="" width={40} height={40} />
          </span>
          <span className="text-[21px] font-bold tracking-tight">
            narto<span className="ml-1.5 font-normal text-muted">studio</span>
            <span className="text-accent">.</span>
          </span>
        </button>
        <nav
          aria-label="Navegação principal"
          className="hidden gap-7 text-sm md:flex"
        >
          {(["discover", "list", "history"] as View[]).map((v, i) => (
            <button
              key={v}
              onClick={() => onView(v)}
              aria-current={view === v ? "page" : undefined}
              className={`border-b-2 pb-1 transition-colors ${view === v ? "border-accent text-white" : "border-transparent text-muted hover:text-white"}`}
            >
              {["Descobrir", "Minha lista", "Histórico"][i]}
              {v === "list" && count > 0 ? (
                <span className="ml-2 rounded bg-white/10 px-1.5 text-xs">
                  {count}
                </span>
              ) : null}
            </button>
          ))}
        </nav>
        <label className="flex max-w-64 items-center gap-2 rounded-full border border-white/10 bg-white/3 px-3 py-2.5 text-muted">
          <Search size={17} aria-hidden="true" />
          <span className="sr-only">Pesquisar séries</span>
          <input
            value={query}
            onChange={(e) => onQuery(e.target.value)}
            placeholder="Encontra uma história…"
            className="w-full min-w-0 bg-transparent text-sm text-white outline-none placeholder:text-muted/70"
          />
        </label>
        <button
          onClick={onPair}
          aria-label="Emparelhar Android"
          className="flex shrink-0 items-center gap-2 rounded-lg border border-white/10 p-2.5 text-muted hover:text-white"
        >
          <Smartphone size={18} />
          <span className="hidden text-xs lg:inline">Emparelhar</span>
        </button>
        <a
          className="hidden items-center gap-1 text-xs text-muted hover:text-white xl:flex"
          href="https://edge.narto-drama.com/?lang=pt-PT"
          target="_blank"
          rel="noreferrer"
        >
          Fonte original <ArrowUpRight size={15} />
        </a>
      </div>
      <nav
        aria-label="Navegação móvel"
        className="flex justify-center gap-8 border-t border-white/5 py-3 text-xs md:hidden"
      >
        {(
          [
            { id: "discover", label: "Descobrir", icon: Film },
            { id: "list", label: "Minha lista", icon: Bookmark },
            { id: "history", label: "Histórico", icon: History, Smartphone },
          ] as const
        ).map((v) => (
          <button
            key={v.id}
            onClick={() => onView(v.id)}
            aria-current={view === v.id ? "page" : undefined}
            className={`flex items-center gap-1.5 ${view === v.id ? "text-accent" : "text-muted"}`}
          >
            <v.icon size={15} />
            {v.label}
          </button>
        ))}
      </nav>
    </header>
  );
}
