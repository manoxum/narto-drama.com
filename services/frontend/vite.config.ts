import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { hevcAssets } from "./hevcAssets";
import { offlineShell } from "./offlineShell";
export default defineConfig({
  plugins: [react(), tailwindcss(), hevcAssets(), offlineShell()],
  server: {
    allowedHosts: ["narto.local.com"],
    proxy: {
      "/api": {
        target: process.env.API_TARGET || "http://127.0.0.1:8080",
        changeOrigin: false,
      },
    },
  },
  build: { target: "es2022" },
});
