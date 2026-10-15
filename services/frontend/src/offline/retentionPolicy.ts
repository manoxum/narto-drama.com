export const watchedRetentionMs = 48 * 60 * 60 * 1000;
export function expiredPreload(
  entry: { pinned: boolean; watchedAt?: number },
  now = Date.now(),
) {
  return (
    !entry.pinned &&
    !!entry.watchedAt &&
    now - entry.watchedAt >= watchedRetentionMs
  );
}
