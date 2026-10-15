import React from "react";
import ReactDOM from "react-dom/client";
import "@fontsource/dm-sans/400.css";
import "@fontsource/dm-sans/500.css";
import "@fontsource/dm-sans/600.css";
import "@fontsource/dm-sans/700.css";
import "./styles/theme/index.css";
import { installRetention } from "./offline/retention";
import { Studio } from "./shell/Studio";
if (import.meta.env.PROD && "serviceWorker" in navigator)
  void navigator.serviceWorker.register("/offline-worker.js").catch(() => {});
installRetention();
ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <Studio />
  </React.StrictMode>,
);
