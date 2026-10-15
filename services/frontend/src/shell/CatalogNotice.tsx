import { RefreshCw } from "lucide-react";
import type { SyncStatus } from "../catalog/contracts";
export function CatalogNotice({
  error,
  status,
  searching,
  retry,
}: {
  error: string;
  status: SyncStatus | null;
  searching: boolean;
  retry: () => void;
}) {
  return (
    <>
      {error ? (
        <div
          role="alert"
          className="mb-6 flex flex-wrap items-center justify-between gap-3 rounded-lg border border-accent/30 bg-accent/10 p-4 text-sm"
        >
          <p>{error}</p>
          <button
            onClick={retry}
            className="flex items-center gap-2 text-accent"
          >
            <RefreshCw size={14} /> Tentar novamente
          </button>
        </div>
      ) : null}
      {status?.state === "partial" && !searching ? (
        <p
          role="status"
          className="mb-4 rounded-lg bg-white/5 p-3 text-xs text-muted"
        >
          {status.message}
        </p>
      ) : null}
    </>
  );
}
