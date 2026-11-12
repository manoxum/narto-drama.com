import { useState } from "react";
import { Play, X, LoaderCircle, ArrowUpRight } from "lucide-react";
import type { Detail, Episode, LibraryEntry } from "../catalog/contracts";
import { useDialog } from "../shell/useDialog";
import { usePlayback } from "./usePlayback";
import { PlayerControls } from "./PlayerControls";
import { EpisodePanel } from "../playbackpanel/EpisodePanel";
import { PlayerWindows } from "../pictureinpicture/PlayerWindows";
import { DownloadControls } from "../offline/DownloadControls";
import { useEpisodeSwipe } from "./useEpisodeSwipe";
import { useSubtitles } from "../subtitles/useSubtitles";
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
  const captions = useSubtitles(video, episode.sid, subtitle);
  const ref = useDialog(finishClose);
  const swipe = useEpisodeSwipe((direction) => {
    const target = direction === 1 ? next : previous;
    if (target && !closing) setEpisode(target);
  });
  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/95 p-0 sm:p-5">
      <div
        ref={ref}
        role="dialog"
        aria-modal="true"
        aria-labelledby="player-title"
        tabIndex={-1}
        className="group/player flex max-h-[100dvh] w-full max-w-6xl flex-col overflow-y-auto border border-white/10 bg-[#151517] shadow-2xl shadow-black/50 outline-none sm:max-h-[94dvh] sm:rounded-2xl data-[fullscreen=true]:fixed data-[fullscreen=true]:inset-0 data-[fullscreen=true]:h-dvh data-[fullscreen=true]:max-h-none data-[fullscreen=true]:max-w-none data-[fullscreen=true]:rounded-none"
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
          <PlayerWindows target={ref} video={video} captions={captions} />
          <button
            onClick={finishClose}
            disabled={closing}
            aria-label="Fechar player"
            className="rounded-full p-2 hover:bg-white/10"
          >
            <X size={21} />
          </button>
        </div>
        <div
          {...swipe}
          className="relative flex aspect-video data-[pip=true]:h-dvh data-[pip=true]:max-h-none data-[pip=true]:aspect-auto max-h-[65dvh] touch-pan-x touch-pinch-zoom items-center justify-center bg-black group-data-[fullscreen=true]/player:aspect-auto group-data-[fullscreen=true]/player:max-h-none group-data-[fullscreen=true]/player:min-h-0 group-data-[fullscreen=true]/player:flex-1"
        >
          <video
            ref={video}
            controls
            playsInline
            preload="metadata"
            onLoadedMetadata={() => {
              if (video.current) video.current.playbackRate = Number(speed);
            }}
            className="narto-captions h-full w-full"
            aria-label={`Vídeo episódio ${episode.number}`}
          >
            {captions.address ? (
              <track
                ref={captions.track}
                key={captions.address}
                kind="subtitles"
                src={captions.address}
                srcLang="und"
                label="Legendas"
                onLoad={captions.apply}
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
          subtitles={captions.available}
          subtitleError={captions.error}
          captions={captions.enabled}
          toggleCaptions={captions.toggle}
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
        <EpisodePanel detail={detail} episode={episode} select={setEpisode} />
      </div>
    </div>
  );
}
