import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

const backend = process.env.BACKEND_URL ?? 'http://localhost:8081';

export default defineConfig({
  plugins: [react()],
  test: { include: ['src/**/*.test.ts'] },
  server: {
    port: 3000,
    strictPort: true, // the backend only accepts this origin
    proxy: {
      '/api': backend,
      '/ws': { target: backend, ws: true },
    },
  },
});
