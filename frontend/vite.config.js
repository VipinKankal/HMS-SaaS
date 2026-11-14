import path from 'path';
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const PORT = 5173;

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: [{ find: /^src(.+)/, replacement: path.resolve(process.cwd(), 'src/$1') }],
  },
  server: {
    port: PORT,
    host: true,
    allowedHosts: ['localhost', '.localhost'],
    proxy: { '/api': { target: 'http://localhost:8080', changeOrigin: false } },
  },
  preview: { port: PORT, host: true },
});
