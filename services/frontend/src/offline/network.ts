interface Connection {
  type?: string;
  saveData?: boolean;
}
export function wifiAllowed(confirmed: boolean) {
  const connection = (navigator as Navigator & { connection?: Connection })
    .connection;
  if (
    !navigator.onLine ||
    connection?.saveData ||
    (connection?.type &&
      !["wifi", "ethernet", "unknown"].includes(connection.type))
  )
    return false;
  return (
    connection?.type === "wifi" || connection?.type === "ethernet" || confirmed
  );
}
export const nextEpisodes = <T extends { number: number; playable: boolean }>(
  episodes: T[],
  current: number,
) =>
  episodes
    .filter((e) => e.number > current && e.playable)
    .sort((a, b) => a.number - b.number)
    .slice(0, 5);
