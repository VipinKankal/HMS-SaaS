import { readFileSync } from 'node:fs';
import { it, expect, describe } from 'vitest';

const viteConfig = readFileSync('vite.config.js', 'utf8');

describe('local Vite tenant-host proxy', () => {
  it('uses the approved port, permits localhost tenant names, and preserves Host at the backend proxy', () => {
    expect(viteConfig).toMatch(/const PORT = 5173/);
    expect(viteConfig).toMatch(/allowedHosts:\s*\['localhost', '\.localhost'\]/);
    expect(viteConfig).toMatch(/target:\s*'http:\/\/localhost:8080',\s*changeOrigin:\s*false/);
  });
});
