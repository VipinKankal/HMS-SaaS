import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const PORT = 5173;

export default defineConfig({
  plugins: [react()],
  build: {
    // ApexCharts is lazy-loaded; its standalone minified chunk is about 580 kB.
    chunkSizeWarningLimit: 600,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes('/node_modules/')) return;
          if (
            id.includes('/node_modules/react/') ||
            id.includes('/node_modules/react-dom/') ||
            id.includes('/node_modules/scheduler/')
          ) {
            return 'react-vendor';
          }
          if (id.includes('/node_modules/@emotion/')) {
            return 'emotion-vendor';
          }
          if (id.includes('/node_modules/@mui/')) {
            return 'mui-vendor';
          }
        },
      },
    },
  },
  server: {
    port: PORT,
    host: true,
    allowedHosts: ['localhost', '.localhost', 'host.docker.internal'],
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: false,
        configure(proxy) {
          proxy.on('proxyReq', (proxyRequest, request) => {
            const host = request.headers.host;
            if (host) proxyRequest.setHeader('Host', host);
          });
        },
      },
    },
  },
  preview: { port: PORT, host: true },
});
