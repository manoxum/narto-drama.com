import type { Series } from "../catalog/contracts";
export interface Filters {
  genres: string[];
  audio: string;
  year: string;
  status: string;
  sort: string;
}
export interface Facets {
  genres: string[];
  years: number[];
  views: boolean;
  popularity: boolean;
}
export const emptyFilters: Filters = {
  genres: [],
  audio: "",
  year: "",
  status: "",
  sort: "",
};
export const emptyFacets: Facets = {
  genres: [],
  years: [],
  views: false,
  popularity: false,
};
export const audioOptions = [
  ["", "Qualquer áudio"],
  ["dubbed", "Dublado"],
  ["subtitled", "Legendado"],
  ["original", "Áudio original"],
  ["unknown", "Não informado"],
];
export const statusOptions = [
  ["", "Qualquer estado"],
  ["completed", "Completo"],
  ["ongoing", "Em lançamento"],
  ["unknown", "Não informado"],
];
export const sortOptions = [
  ["", "Relevância"],
  ["recent", "Adicionados recentemente"],
  ["year", "Ano mais recente"],
  ["popular", "Populares na fonte"],
  ["views", "Mais vistos na fonte"],
  ["longest", "Mais longos · episódios"],
  ["shortest", "Mais curtos · episódios"],
  ["title", "Título A–Z"],
  ["title_desc", "Título Z–A"],
  ["oldest", "Adicionados há mais tempo"],
];
export function parameters(filters: Filters, query: string, page: number) {
  const p = new URLSearchParams({ q: query, page: String(page) });
  filters.genres.forEach((g) => p.append("genre", g));
  for (const key of ["audio", "year", "status", "sort"] as const)
    if (filters[key]) p.set(key, filters[key]);
  return p;
}
export const filterCount = (f: Filters) =>
  f.genres.length + Number(!!f.audio) + Number(!!f.year) + Number(!!f.status);
export function matches(s: Series, f: Filters) {
  return (
    (!f.genres.length || f.genres.some((g) => s.tags.includes(g))) &&
    (!f.audio || (f.audio === "unknown" ? !s.audio : s.audio === f.audio)) &&
    (!f.status ||
      (f.status === "unknown" ? !s.status : s.status === f.status)) &&
    (!f.year || (f.year === "-1" ? s.year == null : s.year === Number(f.year)))
  );
}
const nullable = (
  a: number | null | undefined,
  b: number | null | undefined,
  descending = true,
) =>
  a == null ? (b == null ? 0 : 1) : b == null ? -1 : descending ? b - a : a - b;
export function arrange(items: Series[], f: Filters) {
  const filtered = items.filter((s) => matches(s, f));
  if (!f.sort) return filtered;
  return filtered.sort((a, b) => {
    let n = 0;
    switch (f.sort) {
      case "popular":
        n = nullable(a.popularity, b.popularity);
        break;
      case "views":
        n = nullable(a.views, b.views);
        break;
      case "year":
        n = nullable(a.year, b.year);
        break;
      case "longest":
        n = nullable(a.episode_count || null, b.episode_count || null);
        break;
      case "shortest":
        n = nullable(a.episode_count || null, b.episode_count || null, false);
        break;
      case "title":
        n = a.title.localeCompare(b.title, "pt", { sensitivity: "base" });
        break;
      case "title_desc":
        n = b.title.localeCompare(a.title, "pt", { sensitivity: "base" });
        break;
      case "recent":
      case "oldest":
        n = nullable(
          a.discovered_at ? Date.parse(a.discovered_at) : null,
          b.discovered_at ? Date.parse(b.discovered_at) : null,
          f.sort === "recent",
        );
        break;
    }
    return n || a.sid.localeCompare(b.sid);
  });
}
export function restoreFilters(): Filters {
  try {
    const f: unknown = JSON.parse(
      localStorage.getItem("narto-browse-v1") ?? "null",
    );
    if (f && typeof f === "object") {
      const v = f as Record<string, unknown>;
      return {
        genres: Array.isArray(v.genres)
          ? v.genres
              .filter(
                (g): g is string =>
                  typeof g === "string" && g.length > 0 && g.length <= 100,
              )
              .slice(0, 20)
          : [],
        audio: audioOptions.some(([k]) => k === v.audio) ? String(v.audio) : "",
        status: statusOptions.some(([k]) => k === v.status)
          ? String(v.status)
          : "",
        year:
          typeof v.year === "string" &&
          /^(|-1|19\d{2}|20\d{2}|2100)$/.test(v.year)
            ? v.year
            : "",
        sort: sortOptions.some(([k]) => k === v.sort) ? String(v.sort) : "",
      };
    }
  } catch {
    /* Storage can be disabled; browsing still works. */
  }
  return { ...emptyFilters, genres: [] };
}
