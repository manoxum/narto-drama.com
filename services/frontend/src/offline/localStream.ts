import type { Stream } from "../catalog/contracts";
import { bundle } from "./database";
export async function localStream(
  sid: string,
): Promise<{ stream: Stream; release: () => void } | undefined> {
  const value = await bundle(sid);
  if (!value) return;
  const urls: Record<string, string> = {};
  const pending = new Set<string>();
  const release = () =>
    Object.values(urls).forEach((url) => URL.revokeObjectURL(url));
  const materialize = async (name: string): Promise<string> => {
    if (urls[name]) return urls[name];
    if (!value.files[name] || pending.has(name))
      throw new Error("Download incompleto ou inválido.");
    pending.add(name);
    let blob = value.files[name];
    if (name.endsWith(".m3u8")) {
      const lines = (await blob.text()).split("\n");
      const output: string[] = [];
      for (let line of lines) {
        if (line.startsWith("#")) {
          for (const match of Array.from(line.matchAll(/URI="([^"]+)"/g))) {
            line = line.replace(
              match[0],
              `URI="${await materialize(match[1])}"`,
            );
          }
        } else if (line.trim()) line = await materialize(line.trim());
        output.push(line);
      }
      blob = new Blob([output.join("\n")], {
        type: "application/vnd.apple.mpegurl",
      });
    }
    urls[name] = URL.createObjectURL(blob);
    pending.delete(name);
    return urls[name];
  };
  try {
    const url = await materialize(value.main);
    const subtitle = value.subtitle ? await materialize(value.subtitle) : "";
    return {
      stream: { url, subtitle, hls: value.hls, expires_at: "" },
      release,
    };
  } catch (error) {
    release();
    throw error;
  }
}
