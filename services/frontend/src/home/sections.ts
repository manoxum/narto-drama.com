import type { LibraryEntry, Series } from "../catalog/contracts";
import type { Entry } from "../offline/database";

export function recentHistory(entries: LibraryEntry[]) {
  return [...entries]
    .sort((a, b) => b.updated_at.localeCompare(a.updated_at))
    .filter(
      (entry, index, all) =>
        all.findIndex((v) => v.series.sid === entry.series.sid) === index,
    )
    .filter((entry) => entry.episode_sid);
}
export function continuing(entries: LibraryEntry[]) {
  return recentHistory(entries)
    .map((entry) => ({
      ...entry,
      completed:
        entry.completed ||
        (entry.duration > 0 && entry.position / entry.duration >= 0.95),
    }))
    .filter(
      (entry) =>
        !entry.completed || entry.episode_number < entry.series.episode_count,
    )
    .slice(0, 20);
}
export function offlineSeries(entries: Entry[], pinned: boolean) {
  const groups = new Map<string, Entry[]>();
  for (const entry of entries.filter((value) => value.pinned === pinned)) {
    groups.set(entry.detail.sid, [
      ...(groups.get(entry.detail.sid) ?? []),
      entry,
    ]);
  }
  return [...groups.values()]
    .map((group) => ({
      entry: [...group].sort((a, b) => a.episode.number - b.episode.number)[0],
      count: group.length,
    }))
    .sort((a, b) => b.entry.updated - a.entry.updated)
    .slice(0, 20);
}
export function homeGenres(genres: string[]) {
  return [...new Set(["Romance", "Vingança", "Fantasia", "Drama", ...genres])]
    .filter((value) => genres.includes(value))
    .slice(0, 3);
}
export function uniqueSeries(items: Series[]) {
  return items.filter(
    (value, index) =>
      items.findIndex((item) => item.sid === value.sid) === index,
  );
}
