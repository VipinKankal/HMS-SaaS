import { defineConfig } from 'vitest/config';

import { vitestTests } from './scripts/test-files.mjs';

export default defineConfig({
  test: {
    environment: 'jsdom',
    include: vitestTests,
  },
});
