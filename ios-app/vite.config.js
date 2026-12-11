import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// base './' para os arquivos funcionarem dentro do WKWebView (capacitor://localhost).
export default defineConfig({
  base: './',
  plugins: [react()],
  build: { target: 'es2020', outDir: 'dist', emptyOutDir: true, chunkSizeWarningLimit: 800 },
});
