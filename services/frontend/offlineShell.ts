import type { Plugin } from "vite";
import { readFileSync } from "node:fs";
import { createHash } from "node:crypto";
export function offlineShell(): Plugin {
  return {
    name: "narto-offline-shell",
    apply: "build",
    generateBundle(_options, bundle) {
      const files = [
        "/",
        "/icon.svg",
        ...Object.keys(bundle).map((name) => `/${name}`),
      ];
      const version = createHash("sha256")
        .update(files.join("\n"))
        .digest("hex")
        .slice(0, 16);
      const worker = readFileSync(
        new URL("./worker/offline.js", import.meta.url),
        "utf8",
      )
        .replace('"__NARTO_FILES__"', JSON.stringify(files))
        .replace("__NARTO_VERSION__", version);
      this.emitFile({
        type: "asset",
        fileName: "offline-worker.js",
        source: worker,
      });
    },
  };
}
