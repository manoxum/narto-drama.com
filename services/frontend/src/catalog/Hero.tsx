import { ArrowRight, Play, Plus, Check, Clapperboard } from "lucide-react";
import type { Series } from "./contracts";
interface Props {
  series: Series;
  open: (s: Series) => void;
  follow: () => void;
  followed: boolean;
  busy: boolean;
}
export function Hero({ series, open, follow, followed, busy }: Props) {
  const title = series.title.replace(/^\([^)]*\)\s*/, "");
  return (
    <section
      aria-label="História em destaque"
      className="reveal relative isolate min-h-[330px] overflow-hidden rounded-xl border border-white/6 bg-[#171517] lg:min-h-[350px]"
    >
      <img
        src={series.poster}
        alt=""
        referrerPolicy="no-referrer"
        className="absolute inset-y-0 right-0 -z-20 h-full w-full object-cover object-[center_22%] opacity-40 md:w-[65%] md:opacity-85"
      />
      <div className="fade-hero absolute inset-0 -z-10" />
      <div className="absolute right-8 top-8 hidden rounded-full border border-white/20 bg-black/25 px-4 py-2 text-[10px] tracking-[.15em] backdrop-blur-md sm:block">
        CURADORIA NARTO
      </div>
      <div className="flex min-h-[330px] max-w-[650px] flex-col justify-center px-6 py-8 sm:px-12 lg:min-h-[350px] lg:px-14">
        <div className="mb-6 flex items-center gap-2.5 text-[10px] font-semibold tracking-[.22em] text-accent">
          <span className="h-px w-7 bg-accent" /> UMA HISTÓRIA. MUITAS EMOÇÕES.
        </div>
        <h1 className="max-w-[550px] font-display text-[42px] leading-[1.07] tracking-[-.045em] sm:text-[48px] lg:text-[54px]">
          {title}
        </h1>
        <div className="mt-6 flex flex-wrap items-center gap-3 text-xs text-white/65">
          <span className="rounded border border-white/25 px-1.5 py-0.5">
            SÉRIE
          </span>
          <span>{series.episode_count} episódios</span>
          <span className="size-1 rounded-full bg-white/35" />
          <span>{series.tags.slice(0, 2).join(" · ") || "Drama curto"}</span>
        </div>
        <p className="mt-5 max-w-sm text-sm leading-7 text-white/60">
          {series.synopsis
            ? series.synopsis.slice(0, 170) + "…"
            : "Uma nova história para te prender do primeiro ao último episódio. Descobre os dramas que merecem a tua próxima pausa."}
        </p>
        <div className="mt-8 flex flex-wrap gap-3">
          <button
            onClick={() => open(series)}
            className="flex items-center gap-2 rounded-lg bg-accent px-6 py-3.5 text-sm font-semibold text-white transition hover:bg-[#ff6671]"
          >
            <Play size={17} fill="currentColor" /> Começar a assistir
          </button>
          <button
            disabled={busy}
            onClick={follow}
            aria-pressed={followed}
            className="flex items-center gap-2 rounded-lg border border-white/20 bg-white/5 px-5 py-3.5 text-sm transition hover:bg-white/10"
          >
            {followed ? <Check size={18} /> : <Plus size={18} />}{" "}
            {followed ? "Na minha lista" : "Minha lista"}
          </button>
        </div>
        <div className="mt-10 flex items-center gap-2 text-[11px] text-white/40">
          <Clapperboard size={14} />
          <span>Grandes histórias. Episódios curtos.</span>
          <ArrowRight size={13} />
        </div>
      </div>
      <div className="absolute bottom-8 right-8 hidden items-center gap-2 md:flex">
        <span className="h-1 w-7 rounded-full bg-accent" />
        <span className="h-1 w-3 rounded-full bg-white/20" />
        <span className="h-1 w-3 rounded-full bg-white/20" />
      </div>
    </section>
  );
}
