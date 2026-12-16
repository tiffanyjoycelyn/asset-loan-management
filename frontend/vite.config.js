import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Semua request /api diteruskan ke backend Spring Boot. Browser hanya melihat satu origin
// (http://localhost:5173), sehingga cookie SameSite=Strict berfungsi dan CORS tidak perlu dibuka.
const apiTarget = process.env.API_PROXY_TARGET || 'http://localhost:8080';

const proxy = {
  '/api': {
    target: apiTarget,
    changeOrigin: false,
  },
};

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy,
  },
  preview: {
    port: 4173,
    strictPort: true,
    proxy,
  },
  build: {
    sourcemap: false,
  },
});
