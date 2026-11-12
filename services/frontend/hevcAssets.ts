import type { Plugin } from "vite";
import { readFileSync } from "node:fs";
const files = {
  "transcode-worker.js": "transcode-worker.js",
  "hevc-decode.js": "wasm/hevc-decode.js",
  "hevc-decode.wasm": "wasm/hevc-decode.wasm",
};
export function hevcAssets(): Plugin {
  const base = import.meta.resolve("@hevcjs/core");
  let build = false;
  return {
    name: "narto-local-hevc-decoder",
    configResolved(config) {
      build = config.command === "build";
    },
    buildStart() {
      if (!build) return;
      for (const [name, path] of Object.entries(files))
        this.emitFile({
          type: "asset",
          fileName: `decoder/${name}`,
          source: readFileSync(new URL(path, base)),
        });
    },
    configureServer(server) {
      server.middlewares.use("/decoder/", (req, res, next) => {
        const name = req.url?.split("?")[0]?.slice(1);
        if (!name || !Object.hasOwn(files, name)) return next();
        const path = files[name as keyof typeof files];
        res.setHeader(
          "Content-Type",
          name.endsWith(".wasm") ? "application/wasm" : "text/javascript",
        );
        res.end(readFileSync(new URL(path, base)));
      });
    },
  };
}
