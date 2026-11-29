import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In development every request starting with /api is forwarded to the API Gateway,
// so the browser never has to deal with CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
});
