import { defineConfig } from "nitro";

// A plain API server: `src/api` is served under /api, `src/routes` from the root
// (invite pages and the Apple app-site association file).
export default defineConfig({
  serverDir: "./src",
  preset: "node-server",
  compatibilityDate: "2026-12-20",
});
