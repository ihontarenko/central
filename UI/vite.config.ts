import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import path from 'node:path'

// The production build lands directly in the backend's static resource folder
// (../src/main/resources/static), so `mvn spring-boot:run` serves the freshly built SPA alongside the
// API on 9095 — see pom.xml's frontend-maven-plugin. `emptyOutDir: true` is required because that
// folder is outside this UI project's own root. Day-to-day UI work still uses `npm run dev` (HMR on
// 5040); the bundle is the additive one-command production-like run, not a replacement for it.
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  build: {
    outDir: '../BE/src/main/resources/static',
    emptyOutDir: true,
  },
  server: {
    port: 5210,
    proxy: {
      '/api': 'http://localhost:9095',
    },
  },
})
