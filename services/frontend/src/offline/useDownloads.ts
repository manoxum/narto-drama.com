import { useCallback, useEffect, useState } from "react";
import { entries, type Entry } from "./database";
export function useDownloads() {
  const [items, setItems] = useState<Entry[]>([]);
  const [error, setError] = useState("");
  const reload = useCallback(async () => {
    try {
      setItems(await entries());
      setError("");
    } catch {
      setError("Não foi possível ler os downloads neste navegador.");
    }
  }, []);
  useEffect(() => {
    void reload();
    const update = () => {
      void reload();
    };
    const timer = setInterval(update, 60000);
    window.addEventListener("narto-downloads", update);
    window.addEventListener("focus", update);
    return () => {
      clearInterval(timer);
      window.removeEventListener("narto-downloads", update);
      window.removeEventListener("focus", update);
    };
  }, [reload]);
  return { items, error };
}
