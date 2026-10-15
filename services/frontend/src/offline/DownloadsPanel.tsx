import { useState } from "react";
import { remove, type Entry } from "./database";
export function DownloadsPanel({
  play,
  items,
  readError,
}: {
  play: (entry: Entry) => void;
  items: Entry[];
  readError: string;
}) {
  const [open, setOpen] = useState(false);
  const [error, setError] = useState("");
  return (
    <section className="mb-5 rounded-xl border border-white/10 bg-panel p-4">
      <button
        onClick={() => setOpen(!open)}
        aria-expanded={open}
        className="text-sm font-medium"
      >
        Downloads offline ({items.length})
      </button>
      {open ? (
        <div className="mt-3 flex flex-wrap gap-3">
          {items.length ? (
            items.map((entry) => (
              <div
                key={entry.sid}
                className="rounded-lg border border-white/10 p-3 text-xs"
              >
                <p>
                  {entry.detail.title} · Episódio {entry.episode.number}
                </p>
                <p className="my-2 text-muted">
                  {Math.ceil(entry.bytes / (1 << 20))} MB ·{" "}
                  {entry.pinned ? "Guardado" : "Pré-carregado"}
                </p>
                <button
                  onClick={() => play(entry)}
                  className="mr-3 rounded bg-accent px-3 py-2"
                >
                  Assistir offline
                </button>
                <button
                  onClick={() =>
                    void remove(entry.sid).catch(() =>
                      setError("Não foi possível remover o download."),
                    )
                  }
                >
                  Remover
                </button>
              </div>
            ))
          ) : (
            <p className="text-xs text-muted">
              Os episódios guardados aparecem aqui, mesmo sem ligação.
            </p>
          )}
          {error || readError ? (
            <p role="alert" className="text-xs text-accent">
              {error || readError}
            </p>
          ) : null}
        </div>
      ) : null}
    </section>
  );
}
