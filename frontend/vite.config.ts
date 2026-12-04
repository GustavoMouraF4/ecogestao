import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// O front-end chama /api no mesmo host; em desenvolvimento o Vite repassa para o Spring Boot (porta 8081).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8081' },
  },
});
