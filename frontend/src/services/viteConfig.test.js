// @vitest-environment node

import { readFileSync } from 'node:fs';
import { it, vi, expect, describe } from 'vitest';

const viteConfig = readFileSync('vite.config.js', 'utf8');
const vite = await import('../../vite.config.js');

describe('local Vite tenant-host proxy', () => {
  it('uses the approved port and permits localhost tenant names', () => {
    expect(viteConfig).toMatch(/const PORT = 5173/);
    expect(viteConfig).toMatch(/allowedHosts:\s*\['localhost', '\.localhost'\]/);
    expect(viteConfig).toMatch(/target:\s*'http:\/\/localhost:8080',\s*changeOrigin:\s*false/);
  });

  it('preserves the incoming tenant Host on the backend proxy request', () => {
    let proxyRequestHandler;
    const proxy = {
      on: vi.fn((event, handler) => {
        if (event === 'proxyReq') proxyRequestHandler = handler;
      }),
    };
    const outgoingRequest = { setHeader: vi.fn() };
    const incomingRequest = { headers: { host: 'gajanan-hospital.localhost:5173' } };

    vite.default.server.proxy['/api'].configure(proxy);
    proxyRequestHandler(outgoingRequest, incomingRequest);

    expect(outgoingRequest.setHeader).toHaveBeenCalledWith(
      'Host',
      'gajanan-hospital.localhost:5173',
    );
  });
});
