import { useState } from "react";
import { Play, X, LoaderCircle, ShieldCheck, ArrowUpRight } from "lucide-react";
import type { Detail, Episode, LibraryEntry } from "../catalog/contracts";
import { useDialog } from "../shell/useDialog";
import { usePlayback } from "./usePlayback";
import { PlayerControls } from "./PlayerControls";
import { FullscreenButton } from "./FullscreenButton";
import { DownloadControls } from "../offline/DownloadControls";
interface Props {
  detail: Detail;
  initial: Episode;
  entry?: LibraryEntry;
  close: () => void;
}
export default function PlayerDialog({ detail, initial, entry, close }: Props) {
  const [episode, setEpisode] = useState(initial);
  const [autoNext, setAutoNext] = useState(true);
  const [speed, setSpeed] = useState("1");
  const [closing, setClosing] = useState(false);
  const index = detail.episodes.findIndex((v) => v.sid === episode.sid);
  const next = detail.episodes[index + 1],
    previous = detail.episodes[index - 1];
  const {
    video,
    error,
    saveError,
    loading,
    subtitle,
    retry,
    flush,
    needsGesture,
  } = usePlayback(
    episode,
    entry?.episode_sid === episode.sid && !entry.completed ? entry.position : 0,
    () => {
      if (autoNext && next) setEpisode(next);
    },
  );
  const finishClose = () => {
    if (closing) return;
    setClosing(true);
    void flush().finally(close);
  };
  const ref = useDialog(finishClose);
  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/95 p-0 sm:p-5">
      <div
        ref={ref}
        role="dialog"
        aria-modal="true"
        aria-labelledby="player-title"
        tabIndex={-1}
        className="group/player flex max-h-[100dvh] w-full max-w-6xl flex-col overflow-y-auto border border-white/10 bg-cinema outline-none sm:max-h-[94dvh] sm:rounded-2xl [&:fullscreen]:h-dvh [&:fullscreen]:max-h-none [&:fullscreen]:max-w-none [&:fullscreen]:rounded-none"
      >
        <div className="flex items-center justify-between gap-4 p-4 sm:px-6">
          <div>
            <h2 id="player-title" className="text-sm font-medium">
              {detail.title}
            </h2>
            <p className="mt-1 text-xs text-muted">
              Episódio {episode.number} de {detail.episode_count}
            </p>
          </div>
          <FullscreenButton target={ref} video={video} />
          <button
            onClick={finishClose}
            disabled={closing}
            aria-label="Fechar player"
            className="rounded-full p-2 hover:bg-white/10"
          >
            <X size={21} />
          </button>
        </div>
        <div className="relative flex aspect-video max-h-[65dvh] items-center justify-center bg-black group-[:fullscreen]/player:aspect-auto group-[:fullscreen]/player:max-h-none group-[:fullscreen]/player:min-h-0 group-[:fullscreen]/player:flex-1">
          <video
            ref={video}
            controls
            playsInline
            crossOrigin="anonymous"
            preload="metadata"
            onLoadedMetadata={() => {
              if (video.current) video.current.playbackRate = Number(speed);
            }}
            className="h-full w-full"
            aria-label={`Vídeo episódio ${episode.number}`}
          >
            {subtitle ? (
              <track
                key={subtitle}
                kind="subtitles"
                src={subtitle}
                srcLang="pt"
                label="Português"
                default
              />
            ) : null}
          </video>
          {loading ? (
            <div
              role="status"
              className="pointer-events-none absolute flex flex-col items-center gap-3 text-sm text-white/60"
            >
              <LoaderCircle size={28} className="animate-spin text-accent" /> A
              preparar a tua história…
            </div>
          ) : null}
          {needsGesture && !error ? (
            <button
              onClick={() => void video.current?.play()}
              className="absolute flex items-center gap-2 rounded-lg bg-accent px-5 py-3 text-sm font-semibold"
            >
              <Play size={18} fill="currentColor" /> Reproduzir episódio
            </button>
          ) : null}
          {error ? (
            <div
              role="alert"
              className="absolute inset-0 flex flex-col items-center justify-center gap-4 bg-black/90 p-8 text-center"
            >
              <p className="max-w-lg text-sm text-white/70">{error}</p>
              <button
                onClick={retry}
                className="rounded-lg bg-accent px-5 py-2.5 text-sm"
              >
                Tentar novamente
              </button>
              <a
                href={episode.source_url}
                target="_blank"
                rel="noreferrer"
                className="flex items-center gap-1 text-xs text-muted"
              >
                Abrir na fonte <ArrowUpRight size={14} />
              </a>
            </div>
          ) : null}
        </div>
        <PlayerControls
          canPrevious={!!previous}
          canNext={!!next}
          previous={() => setEpisode(previous)}
          next={() => setEpisode(next)}
          autoNext={autoNext}
          setAutoNext={setAutoNext}
          speed={speed}
          setSpeed={(value) => {
            setSpeed(value);
            if (video.current) video.current.playbackRate = Number(value);
          }}
        />
        <DownloadControls detail={detail} episode={episode} />
        {saveError ? (
          <p role="alert" className="px-6 pt-3 text-xs text-accent">
            {saveError}
          </p>
        ) : null}
        <div className="p-4 sm:p-6 group-[:fullscreen]/player:hidden">
          <div className="mb-4 flex items-center justify-between">
            <h3 className="text-sm font-medium">Todos os episódios</h3>
            <span className="flex items-center gap-1.5 text-[10px] text-muted">
              <ShieldCheck size={13} className="text-accent" /> Player sem
              pop-ups
            </span>
          </div>
          <div className="grid max-h-40 grid-cols-6 gap-2 overflow-y-auto sm:grid-cols-12">
            {detail.episodes.map((e) => (
              <button
                key={e.sid}
                onClick={() => setEpisode(e)}
                aria-label={`Reproduzir episódio ${e.number}`}
                aria-pressed={e.sid === episode.sid}
                className={`rounded-md border p-2 text-xs ${e.sid === episode.sid ? "border-accent bg-accent text-white" : "border-white/10 bg-panel hover:border-accent"}`}
              >
                {e.number}
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
