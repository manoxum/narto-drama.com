import { useEffect, useState } from "react";
import type { Detail, Episode } from "../catalog/contracts";
import { bundle, remove } from "./database";
import { download } from "./download";
import { wifiAllowed } from "./network";
import { usePreloading } from "./usePreloading";
import {
  readPreloadPreference,
  savePreloadPreference,
} from "./preloadPreference";

export function DownloadControls({
  detail,
  episode,
}: {
  detail: Detail;
  episode: Episode;
}) {
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);
  const [status, setStatus] = useState("");
  const [preload, setPreload] = useState(readPreloadPreference);
  const [wifi, setWifi] = useState(false);
  usePreloading(detail, episode, preload, wifi, setWifi, setStatus);
  useEffect(() => {
    let current = true;
    const update = () =>
      void bundle(episode.sid)
        .then((v) => {
          if (current) setSaved(!!v?.pinned);
        })
        .catch(() => {});
    update();
    window.addEventListener("narto-downloads", update);
    return () => {
      current = false;
      window.removeEventListener("narto-downloads", update);
    };
  }, [episode.sid]);
  const manual = async () => {
    setBusy(true);
    setStatus("");
    try {
      if (saved) await remove(episode.sid);
      else
        await download(
          detail,
          episode,
          true,
          new AbortController().signal,
          setStatus,
        );
      setStatus(saved ? "Download removido" : "Disponível offline");
    } catch (error) {
      setStatus(
        error instanceof Error
          ? error.message
          : "Não foi possível baixar o vídeo.",
      );
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="flex flex-wrap items-center gap-4 border-b border-white/10 px-4 py-3 text-xs sm:px-6 group-[:fullscreen]/player:hidden">
      <button
        disabled={busy}
        onClick={() => void manual()}
        className="rounded border border-white/15 px-3 py-2 disabled:opacity-50"
      >
        {busy
          ? "A baixar…"
          : saved
            ? "Remover download"
            : "Baixar para offline"}
      </button>
      <label className="flex items-center gap-2">
        <input
          type="checkbox"
          checked={preload}
          className="accent-accent"
          onChange={(e) => {
            savePreloadPreference(e.target.checked);
            setPreload(e.target.checked);
          }}
        />
        Pré-carregar os próximos 5
      </label>
      <label className="flex items-center gap-2">
        <input
          type="checkbox"
          checked={wifi}
          className="accent-accent"
          onChange={(e) => setWifi(e.target.checked)}
        />
        Estou numa rede Wi-Fi
      </label>
      <span role="status" className="text-muted">
        {status ||
          (preload && !wifiAllowed(wifi)
            ? "Confirma o Wi-Fi para iniciar o pré-carregamento."
            : "")}
      </span>
    </div>
  );
}
