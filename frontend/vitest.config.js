import path from 'path';
import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

import { vitestTests } from './scripts/test-files.mjs';

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: [{ find: /^src(.+)/, replacement: path.resolve(process.cwd(), 'src/$1') }],
  },
  test: {
    environment: 'jsdom',
    include: vitestTests,
  },
});
