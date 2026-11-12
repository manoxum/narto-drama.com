import { database } from "./database";
import type { Bundle } from "./database";

/** Add only the missing caption; never resurrect a removed video or reset retention. */
export async function rememberSubtitle(sid: string, data: Blob) {
  const db = await database();
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(["entries", "bundles"], "readwrite");
    const request = tx.objectStore("bundles").get(sid);
    request.onsuccess = () => {
      const old = request.result as Bundle | undefined;
      if (!old || old.subtitle) return;
      const value = {
        ...old,
        subtitle: "subtitle.vtt",
        bytes: old.bytes + data.size,
        files: { ...old.files, "subtitle.vtt": data },
      };
      tx.objectStore("bundles").put(value);
      const { files: _files, ...entry } = value;
      void _files;
      tx.objectStore("entries").put(entry);
    };
    tx.oncomplete = () => resolve();
    tx.onabort = () => reject(tx.error);
    tx.onerror = () => reject(tx.error);
  });
}
