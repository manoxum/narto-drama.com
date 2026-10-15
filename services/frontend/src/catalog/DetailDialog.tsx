import { useEffect, useState } from "react";
import { X, Play, Plus, Check, ArrowUpRight, LoaderCircle } from "lucide-react";
import { request, message } from "./api";
import type { Detail, Episode, LibraryEntry, Series } from "./contracts";
import { useDialog } from "../shell/useDialog";
import { resumeEpisode } from "../library/resumeEpisode";
interface Props {
  series: Series;
  close: () => void;
  play: (d: Detail, e: Episode) => void;
  follow: () => void;
  followed: boolean;
  busy: boolean;
  entry?: LibraryEntry;
}
export function DetailDialog({
  series,
  close,
  play,
  follow,
  followed,
  busy,
  entry,
}: Props) {
  const ref = useDialog(close);
  const [detail, setDetail] = useState<Detail | null>(null);
  const [error, setError] = useState("");
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    request<Detail>(`/series/${encodeURIComponent(series.sid)}`, {
      signal: controller.signal,
    })
      .then(setDetail)
      .catch((e) => {
        if (!controller.signal.aborted) setError(message(e));
      });
    return () => controller.abort();
  }, [series.sid, revision]);
  const resume = detail ? resumeEpisode(detail.episodes, entry) : undefined;
  return (
    <div
      className="fixed inset-0 z-30 flex items-center justify-center bg-black/80 p-3 backdrop-blur-sm sm:p-8"
      onClick={(e) => {
        if (e.target === e.currentTarget) close();
      }}
    >
      <div
        ref={ref}
        role="dialog"
        aria-modal="true"
        aria-labelledby="series-title"
        tabIndex={-1}
        className="relative max-h-[90dvh] w-full max-w-4xl overflow-y-auto rounded-2xl border border-white/10 bg-cinema shadow-2xl outline-none"
      >
        <button
          onClick={close}
          aria-label="Fechar detalhes"
          className="absolute right-4 top-4 z-10 rounded-full bg-black/70 p-2 hover:bg-accent"
        >
          <X size={20} />
        </button>
        <div className="grid gap-7 p-6 sm:grid-cols-[180px_1fr] sm:p-9">
          <img
            src={series.poster}
            alt={series.title}
            referrerPolicy="no-referrer"
            className="aspect-[3/4] w-32 rounded-xl object-cover sm:w-full"
          />
          <div>
            <span className="text-[10px] tracking-[.2em] text-accent">
              A TUA PRÓXIMA HISTÓRIA
            </span>
            <h2
              id="series-title"
              className="mt-3 pr-5 font-display text-3xl leading-tight sm:text-4xl"
            >
              {series.title.replace(/^\([^)]*\)\s*/, "")}
            </h2>
            <p className="mt-3 text-xs text-muted">
              {series.episode_count} episódios · {series.tags.join(" · ")}
            </p>
            <p className="mt-5 text-sm leading-7 text-white/65">
              {detail?.synopsis ||
                "A sinopse está a ser atualizada pela fonte."}
            </p>
            <div className="mt-6 flex flex-wrap gap-3">
              <button
                disabled={!resume || !detail}
                onClick={() => {
                  if (resume && detail) play(detail, resume);
                }}
                className="flex items-center gap-2 rounded-lg bg-accent px-5 py-3 text-sm font-semibold disabled:opacity-40"
              >
                <Play size={16} fill="currentColor" />
                {entry?.episode_sid
                  ? entry.completed && resume?.number === entry.episode_number
                    ? "Rever"
                    : `Continuar · Ep. ${resume?.number ?? "—"}`
                  : "Assistir"}
              </button>
              <button
                onClick={follow}
                disabled={busy}
                aria-pressed={followed}
                className="flex items-center gap-2 rounded-lg border border-white/15 px-4 py-3 text-sm"
              >
                {followed ? <Check size={16} /> : <Plus size={16} />} Minha
                lista
              </button>
              <a
                href={series.source_url}
                target="_blank"
                rel="noreferrer"
                className="flex items-center gap-1 text-xs text-muted"
              >
                Fonte <ArrowUpRight size={15} />
              </a>
            </div>
          </div>
        </div>
        <section className="border-t border-white/8 p-6 sm:p-9">
          <div className="mb-5 flex items-center justify-between">
            <h3 className="text-lg font-semibold">Episódios</h3>
            <span className="text-xs text-muted">Escolhe por onde começar</span>
          </div>
          {error ? (
            <div role="alert" className="text-sm text-accent">
              {error}
              <button
                onClick={() => {
                  setError("");
                  setRevision((v) => v + 1);
                }}
                className="ml-3 underline"
              >
                Tentar novamente
              </button>
            </div>
          ) : !detail ? (
            <div className="flex items-center gap-2 text-sm text-muted">
              <LoaderCircle className="animate-spin" size={18} /> A carregar
              episódios…
            </div>
          ) : detail.episodes.length === 0 ? (
            <p className="text-sm text-muted">
              Os episódios ainda estão a ser sincronizados.{" "}
              <button
                className="text-accent underline"
                onClick={() => setRevision((v) => v + 1)}
              >
                Atualizar
              </button>
            </p>
          ) : (
            <div className="grid grid-cols-4 gap-2 sm:grid-cols-8">
              {detail.episodes.map((e) => (
                <button
                  key={e.sid}
                  onClick={() => play(detail, e)}
                  title={
                    e.playable
                      ? e.title
                      : "Disponibilidade será verificada ao reproduzir"
                  }
                  className={`rounded-lg border px-2 py-3 text-sm transition hover:border-accent hover:bg-accent/10 ${e.sid === entry?.episode_sid ? "border-accent bg-accent/10 text-accent" : "border-white/10 bg-panel"}`}
                  aria-label={`Assistir episódio ${e.number}`}
                >
                  {String(e.number).padStart(2, "0")}
                </button>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
