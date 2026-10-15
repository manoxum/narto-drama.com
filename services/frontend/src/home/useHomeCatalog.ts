import { useEffect, useState } from "react";
import type { CatalogPage, Series } from "../catalog/contracts";
import { request } from "../catalog/api";
import { emptyFilters, matches, parameters } from "../browse/filters";
import { homeGenres, uniqueSeries } from "./sections";
export interface HomeShelf {
  title: string;
  items: Series[];
}
export function useHomeCatalog(genres: string[]) {
  const [shelves, setShelves] = useState<HomeShelf[]>([]);
  const key = homeGenres(genres).join("\n");
  useEffect(() => {
    const controller = new AbortController();
    const definitions = [
      {
        title: "Adicionados recentemente",
        filters: { ...emptyFilters, sort: "recent" },
      },
      {
        title: "Séries dubladas",
        filters: { ...emptyFilters, audio: "dubbed", sort: "recent" },
      },
      {
        title: "Em lançamento",
        filters: { ...emptyFilters, status: "ongoing", sort: "recent" },
      },
      {
        title: "Séries completas",
        filters: { ...emptyFilters, status: "completed", sort: "recent" },
      },
      ...key
        .split("\n")
        .filter(Boolean)
        .map((genre) => ({
          title: genre,
          filters: { ...emptyFilters, genres: [genre], sort: "recent" },
        })),
    ];
    void Promise.allSettled(
      definitions.map(async (definition) => {
        const data = await request<CatalogPage>(
          `/catalog?${parameters(definition.filters, "", 1)}`,
          { signal: controller.signal },
        );
        return {
          title: definition.title,
          items: uniqueSeries(
            data.items.filter((item) => matches(item, definition.filters)),
          ).slice(0, 12),
        };
      }),
    ).then((results) => {
      if (!controller.signal.aborted)
        setShelves(
          results.flatMap((result) =>
            result.status === "fulfilled" && result.value.items.length
              ? [result.value]
              : [],
          ),
        );
    });
    return () => controller.abort();
  }, [key]);
  return shelves;
}
