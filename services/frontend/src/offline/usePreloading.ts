import { useEffect, useState } from "react";
import type { Detail, Episode } from "../catalog/contracts";
import { download } from "./download";
import { nextEpisodes, wifiAllowed } from "./network";

export function usePreloading(
  detail: Detail,
  episode: Episode,
  enabled: boolean,
  confirmed: boolean,
  setConfirmed: (value: boolean) => void,
  status: (message: string) => void,
) {
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    const connection = (
      navigator as Navigator & { connection?: EventTarget & { type?: string } }
    ).connection;
    const online = () => setRevision((value) => value + 1);
    const changed = () => {
      if (!connection?.type || connection.type === "unknown")
        setConfirmed(false);
      online();
    };
    window.addEventListener("online", online);
    connection?.addEventListener("change", changed);
    return () => {
      window.removeEventListener("online", online);
      connection?.removeEventListener("change", changed);
    };
  }, [setConfirmed]);
  useEffect(() => {
    if (!enabled || !wifiAllowed(confirmed)) return;
    const controller = new AbortController();
    let timer: ReturnType<typeof setTimeout> | undefined;
    const queue = async () => {
      let failure = "";
      for (const item of [
        episode,
        ...nextEpisodes(detail.episodes, episode.number),
      ]) {
        if (!wifiAllowed(confirmed) || controller.signal.aborted) return;
        status(`A pré-carregar episódio ${item.number}…`);
        try {
          await download(detail, item, false, controller.signal);
        } catch (error) {
          if (controller.signal.aborted) return;
          failure =
            error instanceof Error
              ? error.message
              : "Pré-carregamento interrompido.";
        }
      }
      if (controller.signal.aborted) return;
      status(failure || "Próximos episódios preparados para offline");
      if (failure)
        timer = setTimeout(() => setRevision((value) => value + 1), 60000);
    };
    void queue();
    const stop = () => controller.abort();
    const connection = (
      navigator as Navigator & { connection?: EventTarget & { type?: string } }
    ).connection;
    const changed = () => {
      if (
        !connection?.type ||
        connection.type === "unknown" ||
        !wifiAllowed(confirmed)
      )
        stop();
    };
    window.addEventListener("offline", stop);
    connection?.addEventListener("change", changed);
    return () => {
      controller.abort();
      clearTimeout(timer);
      window.removeEventListener("offline", stop);
      connection?.removeEventListener("change", changed);
    };
  }, [detail, episode, enabled, confirmed, revision, status]);
}
