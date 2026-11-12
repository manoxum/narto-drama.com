import { useEffect, useRef, useState } from "react";
import { message, request } from "../catalog/api";
import type { Episode } from "../catalog/contracts";
import { loadPlayback } from "./loadPlayback";
import { recoveryState } from "./recoveryState";
import { markWatched } from "../offline/retention";
import { offlineRecovery } from "./offlineRecovery";
export function usePlayback(
  episode: Episode,
  resume: number,
  onEnded: () => void,
) {
  const video = useRef<HTMLVideoElement>(null);
  const flushRef = useRef<() => Promise<void>>(() => Promise.resolve());
  const ended = useRef(onEnded);
  ended.current = onEnded;
  const [error, setError] = useState("");
  const [saveError, setSaveError] = useState("");
  const [loading, setLoading] = useState(true);
  const [subtitle, setSubtitle] = useState<string | null>(null);
  const [needsGesture, setNeedsGesture] = useState(false);
  const [revision, setRevision] = useState(0);
  const resumeRef = useRef(resume);
  const recovery = useRef(recoveryState());
  resumeRef.current = resume;
  useEffect(() => {
    const controller = new AbortController();
    const element = video.current;
    if (!element) return;
    let destroy: (() => void) | undefined;
    let lastSave = 0;
    let ready = false;
    let localPlaying = false;
    let retryTimer: ReturnType<typeof setTimeout> | undefined;
    if (recovery.current.sid !== episode.sid)
      recovery.current = recoveryState(episode.sid);
    setError("");
    setLoading(true);
    setSubtitle(null);
    setSaveError("");
    setNeedsGesture(false);
    const save = (completed = false, keepalive = false) => {
      if (!ready || !Number.isFinite(element.duration) || element.duration <= 0)
        return;
      if (completed || element.currentTime / element.duration >= 0.95)
        void markWatched(episode.sid).catch(() => {});
      return request(`/progress/${encodeURIComponent(episode.sid)}`, {
        method: "PUT",
        keepalive,
        body: JSON.stringify({
          position: Math.min(element.currentTime, element.duration),
          duration: element.duration,
          completed,
          observed_at: new Date().toISOString(),
        }),
      })
        .then(() => {
          if (!controller.signal.aborted) setSaveError("");
        })
        .catch(() => {
          if (!controller.signal.aborted)
            setSaveError(
              "Não foi possível guardar o progresso. Verifica a ligação.",
            );
        });
    };
    flushRef.current = () => save() ?? Promise.resolve();
    const metadata = () => {
      ready = true;
      const position = recovery.current.position || resumeRef.current;
      if (position > 0 && position < element.duration - 0.5)
        element.currentTime = position;
      setLoading(false);
      if (!recovery.current.playing) return;
      void element.play().catch(() => {
        if (!controller.signal.aborted) setNeedsGesture(true);
      });
    };
    const update = () => {
      if (element.currentTime > recovery.current.position + 30)
        recovery.current.attempts = 0;
      if (Date.now() - lastSave > 15000) {
        lastSave = Date.now();
        save();
      }
    };
    const playing = () => {
      recovery.current.playing = true;
      setNeedsGesture(false);
    };
    const pause = () => {
      if (!controller.signal.aborted && !element.error)
        recovery.current.playing = false;
      save();
    };
    const finish = () => {
      save(true);
      ended.current();
    };
    const fail = (recoverable = false, decoder = false) => {
      if (controller.signal.aborted || retryTimer) return;
      recovery.current.position = element.currentTime;
      if (!element.error) recovery.current.playing = !element.paused;
      if (
        (recoverable && recovery.current.attempts < 1) ||
        (decoder && recovery.current.decoderAttempts < 1)
      ) {
        if (decoder) recovery.current.decoderAttempts++;
        else recovery.current.attempts++;
        save();
        setLoading(true);
        retryTimer = setTimeout(() => {
          recovery.current.position = element.currentTime;
          setRevision((v) => v + 1);
        }, 1000);
        return;
      }
      setError(
        "A reprodução foi interrompida pela fonte. Tenta novamente para renovar o vídeo.",
      );
      setLoading(false);
    };
    const mediaError = () =>
      fail(element.error?.code === 2, element.error?.code === 3);
    const visibility = () => {
      if (document.visibilityState === "hidden") save(false, true);
    };
    const pagehide = () => save(false, true);
    const offline = offlineRecovery(
      element,
      episode.sid,
      controller.signal,
      recovery,
      () => localPlaying,
      () => {
        save();
        setRevision((v) => v + 1);
      },
    );
    element.addEventListener("loadedmetadata", metadata);
    element.addEventListener("timeupdate", update);
    element.addEventListener("playing", playing);
    element.addEventListener("pause", pause);
    element.addEventListener("ended", finish);
    element.addEventListener("error", mediaError);
    document.addEventListener("visibilitychange", visibility);
    window.addEventListener("pagehide", pagehide);
    window.addEventListener("offline", offline);
    loadPlayback(element, episode.sid, revision > 0, controller.signal, fail)
      .then(({ subtitle, release, local }) => {
        localPlaying = local;
        if (!controller.signal.aborted) setSubtitle(subtitle);
        if (controller.signal.aborted) release();
        else destroy = release;
      })
      .catch((e) => {
        if (!controller.signal.aborted) {
          setError(message(e));
          setLoading(false);
        }
      });
    return () => {
      save(false, true);
      clearTimeout(retryTimer);
      controller.abort();
      destroy?.();
      element.removeEventListener("loadedmetadata", metadata);
      element.removeEventListener("timeupdate", update);
      element.removeEventListener("playing", playing);
      element.removeEventListener("pause", pause);
      element.removeEventListener("ended", finish);
      element.removeEventListener("error", mediaError);
      document.removeEventListener("visibilitychange", visibility);
      window.removeEventListener("pagehide", pagehide);
      window.removeEventListener("offline", offline);
      element.pause();
      element.removeAttribute("src");
      element.load();
    };
  }, [episode.sid, revision]);
  return {
    video,
    error,
    saveError,
    loading,
    subtitle,
    needsGesture,
    retry: () => {
      recovery.current.position =
        video.current?.currentTime ?? recovery.current.position;
      recovery.current.playing = true;
      recovery.current.attempts = 0;
      recovery.current.decoderAttempts = 0;
      setRevision((v) => v + 1);
    },
    flush: () => flushRef.current(),
  };
}
