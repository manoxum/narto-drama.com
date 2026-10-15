const key = "narto:preload:v1";
export function readPreloadPreference(): boolean {
  try {
    return localStorage.getItem(key) !== "false";
  } catch {
    return true;
  }
}
export function savePreloadPreference(value: boolean): void {
  try {
    localStorage.setItem(key, String(value));
  } catch {
    // Playback remains available when browser storage is blocked.
  }
}
