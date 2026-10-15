import { useEffect, useState } from "react";
import { message, request } from "./api";
import type { CatalogPage, SyncStatus } from "./contracts";
import { parameters, emptyFacets } from "../browse/filters";
import type { Filters, Facets } from "../browse/filters";
export function useCatalog(query: string, filters: Filters, page: number) {
  const [data, setData] = useState<CatalogPage | null>(null);
  const [facets, setFacets] = useState<Facets>(emptyFacets);
  const [status, setStatus] = useState<SyncStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    request<Facets>("/facets", { signal: controller.signal })
      .then((v) => setFacets({ ...emptyFacets, ...v }))
      .catch(() => {});
    return () => controller.abort();
  }, [revision]);
  useEffect(() => {
    const controller = new AbortController();
    setLoading(true);
    const timer = setTimeout(
      () => {
        Promise.allSettled([
          request<CatalogPage>(`/catalog?${parameters(filters, query, page)}`, {
            signal: controller.signal,
          }),
          request<SyncStatus>("/sync/status", { signal: controller.signal }),
        ])
          .then(([catalog, sync]) => {
            if (controller.signal.aborted) return;
            if (catalog.status === "fulfilled") {
              setData(catalog.value);
              setError("");
            } else setError(message(catalog.reason));
            if (sync.status === "fulfilled") setStatus(sync.value);
          })
          .catch((e) => {
            if (!controller.signal.aborted) setError(message(e));
          })
          .finally(() => {
            if (!controller.signal.aborted) setLoading(false);
          });
      },
      query ? 550 : 0,
    );
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query, filters, page, revision]);
  useEffect(() => {
    if (status?.state !== "running" && status?.state !== "waiting") return;
    const timer = setTimeout(() => setRevision((v) => v + 1), 15000);
    return () => clearTimeout(timer);
  }, [status, revision]);
  return {
    data,
    facets,
    status,
    loading,
    error,
    reload: () => setRevision((v) => v + 1),
  };
}
