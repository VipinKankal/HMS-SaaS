import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const target = env.VITE_DEV_API_TARGET || 'http://localhost:8080';

  return {
    plugins: [react()],
    server: {
      // lvh.me resolves every subdomain to 127.0.0.1. Keep this allow-list narrow so
      // the development server does not accept arbitrary Host headers.
      allowedHosts: ['admin.lvh.me', '.lvh.me'],
      // lvh.me resolves development tenant hosts to IPv4 loopback. Binding explicitly
      // prevents Vite from selecting IPv6-only ::1, which is unreachable at those hosts.
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': {
          target,
          // Preserve the tenant hostname for backend tenant resolution.
          changeOrigin: false,
          secure: false,
          configure: (proxy) => {
            // The isolated browser harness serves tenant subdomains locally, while
            // its disposable backend deliberately allows only the loopback origin.
            if (process.env.E2E_ISOLATED === 'true') {
              proxy.on('proxyReq', (request) => {
                request.setHeader('Origin', process.env.E2E_CORS_ORIGIN || 'http://127.0.0.1:15173');
              });
            }
          },
        },
      },
    },
    test: {
      environment: 'jsdom',
      globals: true,
      setupFiles: './src/test/setup.js',
      css: true,
      include: ['src/**/*.{test,spec}.{js,jsx}'],
      exclude: ['e2e/**', 'node_modules/**', 'dist/**'],
      coverage: {
        reporter: ['text', 'html'],
        exclude: ['src/test/**'],
      },
    },
  };
});
