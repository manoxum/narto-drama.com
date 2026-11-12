import { useEffect, useState } from "react";
import { Download, Layers, Wifi, Trash2, LoaderCircle } from "lucide-react";
import { SettingToggle } from "../playbackpanel/SettingToggle";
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
    <section
      aria-label="Downloads deste episódio"
      className="border-b border-white/6 px-4 py-4 sm:px-6 group-data-[fullscreen=true]/player:hidden"
    >
      <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-center">
        <div className="flex items-center gap-3">
          <div className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-white/4 text-white/40">
            <Download size={18} />
          </div>
          <div>
            <p className="mb-1 text-[10px] font-medium uppercase tracking-[.14em] text-white/35">
              Leva a história contigo
            </p>
            <button
              disabled={busy}
              onClick={() => void manual()}
              className="flex min-h-11 items-center gap-2 text-xs font-medium text-white/85 transition hover:text-accent disabled:opacity-50"
            >
              {busy ? (
                <LoaderCircle size={13} className="animate-spin" />
              ) : saved ? (
                <Trash2 size={13} />
              ) : null}
              {busy
                ? "A baixar…"
                : saved
                  ? "Remover download"
                  : "Baixar para offline"}
            </button>
          </div>
        </div>
        <div className="grid gap-1 rounded-xl border border-white/5 bg-black/10 p-1 sm:grid-cols-2 sm:gap-2">
          <SettingToggle
            label="Pré-carregar os próximos 5"
            checked={preload}
            icon={<Layers size={14} />}
            change={(value) => {
              savePreloadPreference(value);
              setPreload(value);
            }}
          />
          <SettingToggle
            label="Estou numa rede Wi-Fi"
            checked={wifi}
            change={setWifi}
            icon={<Wifi size={14} />}
          />
        </div>
      </div>
      <p
        role="status"
        className="mt-2 min-h-4 text-[11px] leading-relaxed text-white/35 lg:pl-[52px]"
      >
        {status ||
          (preload && !wifiAllowed(wifi)
            ? "Confirma o Wi-Fi para iniciar o pré-carregamento."
            : "")}
      </p>
    </section>
  );
}
