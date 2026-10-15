import { offlineEntry } from "../offline/database";
import { recoveryState } from "./recoveryState";
export function offlineRecovery(
  element: HTMLVideoElement,
  sid: string,
  signal: AbortSignal,
  recovery: { current: ReturnType<typeof recoveryState> },
  isLocal: () => boolean,
  reload: () => void,
) {
  let switching = false;
  return () => {
    if (switching || signal.aborted || isLocal()) return;
    void offlineEntry(sid)
      .then((entry) => {
        if (!entry || switching || signal.aborted || isLocal()) return;
        switching = true;
        recovery.current.position = element.currentTime;
        if (!element.error) recovery.current.playing = !element.paused;
        reload();
      })
      .catch(() => {});
  };
}
