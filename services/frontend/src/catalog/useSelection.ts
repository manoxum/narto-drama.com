import { useEffect, useState } from "react";
import { request } from "./api";
import type { Detail, Series } from "./contracts";
function selectedKey() {
  try {
    const value = window.location.hash.slice(1);
    return value.startsWith("series/")
      ? decodeURIComponent(value.slice(7))
      : "";
  } catch {
    return "";
  }
}
export function useSelection() {
  const [selected, setSelected] = useState<Series | null>(null);
  useEffect(() => {
    let controller = new AbortController();
    const read = () => {
      controller.abort();
      controller = new AbortController();
      const key = selectedKey();
      if (!key) {
        setSelected(null);
        return;
      }
      request<Detail>(`/series/${encodeURIComponent(key)}`, {
        signal: controller.signal,
      })
        .then((value) => {
          if (selectedKey() === key) setSelected(value);
        })
        .catch(() => {
          if (selectedKey() === key && !controller.signal.aborted)
            setSelected(null);
        });
    };
    read();
    window.addEventListener("hashchange", read);
    return () => {
      controller.abort();
      window.removeEventListener("hashchange", read);
    };
  }, []);
  const open = (series: Series) => {
    setSelected(series);
    window.location.hash = `series/${encodeURIComponent(series.sid)}`;
  };
  const close = () => {
    setSelected(null);
    window.history.replaceState(
      null,
      "",
      window.location.pathname + window.location.search,
    );
  };
  return { selected, open, close };
}
