import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

import { vitestTests } from './scripts/test-files.mjs';

export default defineConfig({
  plugins: [react()],
  test: {
    environment: 'jsdom',
    include: vitestTests,
    maxWorkers: 2,
    testTimeout: 10000,
  },
});
