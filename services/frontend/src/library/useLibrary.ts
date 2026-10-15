import { useCallback, useEffect, useState } from "react";
import { request, message } from "../catalog/api";
import type { LibraryEntry } from "../catalog/contracts";
export function useLibrary(query = "") {
  const [matches, setMatches] = useState<LibraryEntry[]>([]);
  const [searchLoading, setSearchLoading] = useState(false);
  const [entries, setEntries] = useState<LibraryEntry[]>([]);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState("");
  const reload = useCallback(async () => {
    try {
      setEntries(await request<LibraryEntry[]>("/library"));
      setError("");
    } catch (e) {
      setError(message(e));
    }
  }, []);
  useEffect(() => {
    void reload();
    const focused = () => {
      void reload();
    };
    const timer = setInterval(() => {
      if (document.visibilityState === "visible") void reload();
    }, 30000);
    window.addEventListener("focus", focused);
    return () => {
      clearInterval(timer);
      window.removeEventListener("focus", focused);
    };
  }, [reload]);
  useEffect(() => {
    if (!query.trim()) return;
    const controller = new AbortController();
    setSearchLoading(true);
    const timer = setTimeout(() => {
      request<LibraryEntry[]>(`/library?q=${encodeURIComponent(query)}`, {
        signal: controller.signal,
      })
        .then(setMatches)
        .catch((e) => {
          if (!controller.signal.aborted) setError(message(e));
        })
        .finally(() => {
          if (!controller.signal.aborted) setSearchLoading(false);
        });
    }, 300);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [query, entries]);
  const follow = async (key: string) => {
    if (busy) return;
    setBusy(key);
    try {
      const followed = !entries.some((v) => v.series.sid === key && v.followed);
      await request(`/library/${encodeURIComponent(key)}`, {
        method: "PUT",
        body: JSON.stringify({ followed }),
      });
      await reload();
    } catch (e) {
      setError(message(e));
    } finally {
      setBusy("");
    }
  };
  return {
    entries,
    matches,
    searchLoading,
    error,
    busy,
    reload,
    follow,
    followed: (key: string) =>
      entries.some((v) => v.series.sid === key && v.followed),
  };
}
