import { request } from "../catalog/api";
import type { Stream } from "../catalog/contracts";
import { localStream } from "../offline/localStream";
import { attachStream } from "./attachStream";
export async function loadPlayback(
  element: HTMLVideoElement,
  sid: string,
  refresh: boolean,
  signal: AbortSignal,
  fail: (recoverable?: boolean, decoder?: boolean) => void,
) {
  const local = await localStream(sid).catch(() => undefined);
  try {
    const stream =
      local?.stream ??
      (await request<Stream>(
        `/episodes/${encodeURIComponent(sid)}/stream${refresh ? "?refresh=1" : ""}`,
        { signal },
      ));
    if (signal.aborted) {
      local?.release();
      return { subtitle: "", local: !!local, release: () => {} };
    }
    const release = await attachStream(element, stream, signal, fail, sid);
    return {
      subtitle: stream.subtitle,
      local: !!local,
      release: () => {
        release();
        local?.release();
      },
    };
  } catch (error) {
    local?.release();
    throw error;
  }
}
