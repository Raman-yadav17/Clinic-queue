import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Dev:   npm run dev    -> http://localhost:5173 (API calls are proxied to Spring Boot on 8080)
// Build: npm run build  -> writes the finished site into Spring Boot's static folder,
//                          so one jar serves both the API and the React app.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://127.0.0.1:8080' },
  },
  build: {
    outDir: '../src/main/resources/static',
    emptyOutDir: true,
  },
});
