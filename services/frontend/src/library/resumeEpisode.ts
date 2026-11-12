import type { Episode, LibraryEntry } from "../catalog/contracts";
export function resumeEpisode(episodes: Episode[], entry?: LibraryEntry) {
  const known = episodes.filter((episode) => episode.playable);
  // HTML may have no media until the selected episode's public renewal.
  const available = (known.length ? known : [...episodes]).sort(
    (a, b) => a.number - b.number,
  );
  if (!entry?.episode_sid) return available[0];
  const completed =
    entry.completed ||
    (entry.duration > 0 && entry.position / entry.duration >= 0.95);
  if (!completed) {
    const current = available.find(
      (episode) => episode.sid === entry.episode_sid,
    );
    if (current) return current;
  }
  return (
    available.find((episode) => episode.number > entry.episode_number) ??
    available
      .filter((episode) => episode.number <= entry.episode_number)
      .at(-1) ??
    available[0]
  );
}
