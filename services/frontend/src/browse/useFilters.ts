import { useState, useEffect } from "react";
import { restoreFilters } from "./filters";
export function useFilters() {
  const [filters, setFilters] = useState(restoreFilters);
  useEffect(() => {
    try {
      localStorage.setItem("narto-browse-v1", JSON.stringify(filters));
    } catch {
      /* Browsing works when storage is disabled. */
    }
  }, [filters]);
  return [filters, setFilters] as const;
}
