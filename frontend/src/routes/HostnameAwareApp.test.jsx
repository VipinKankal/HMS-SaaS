import { StrictMode } from 'react';
import { Route, Routes, MemoryRouter } from 'react-router-dom';
import { render, screen, cleanup } from '@testing-library/react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import { HostnameAwareApp } from './HostnameAwareApp';
import { clearTenantContextCache } from '../services/tenantContext';

const tenantContext = () => new Response(JSON.stringify({
  success: true,
  data: { tenantHost: true, valid: true, hospitalName: 'City Care' },
}), { status: 200, headers: { 'Content-Type': 'application/json' } });

function mount(host, path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="*" element={<HostnameAwareApp host={host}><div>Portal content</div></HostnameAwareApp>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('hostname-aware portal gate', () => {
  beforeEach(() => {
    clearTenantContextCache();
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(tenantContext()));
  });
  afterEach(() => { cleanup(); vi.restoreAllMocks(); vi.unstubAllGlobals(); });

  it('renders Super Admin routes on the local platform host', async () => {
    mount('localhost:5173', '/super-admin/login');
    expect(await screen.findByText('Portal content')).toBeTruthy();
    expect(fetch).not.toHaveBeenCalled();
  });

  it('renders hospital branch routes only after backend confirms active tenant context', async () => {
    mount('citycare.localhost:5173', '/hospital-owner/organization/branches/main');
    expect(await screen.findByText('Portal content')).toBeTruthy();
    expect(fetch).toHaveBeenCalledWith('/api/v1/auth/tenant-context', {
      credentials: 'same-origin',
    });
  });

  it('deduplicates tenant-context requests during a StrictMode mount', async () => {
    render(
      <StrictMode>
        <MemoryRouter initialEntries={['/login']}>
          <HostnameAwareApp host="citycare.localhost:5173">
            <div>Portal content</div>
          </HostnameAwareApp>
        </MemoryRouter>
      </StrictMode>
    );

    expect(await screen.findByText('Portal content')).toBeTruthy();
    expect(fetch).toHaveBeenCalledTimes(1);
  });

  it.each([
    ['localhost:5173', '/hospital-owner/login'],
    ['citycare.localhost:5173', '/super-admin/login'],
  ])('blocks cross-portal route %s %s', async (host, path) => {
    mount(host, path);
    expect(await screen.findByText('This page is not available on this HMS URL.')).toBeTruthy();
    expect(screen.queryByText('Portal content')).toBeNull();
  });

  it('fails closed when tenant context is inactive or unavailable', async () => {
    fetch.mockResolvedValueOnce(new Response(JSON.stringify({
      success: true,
      data: { tenantHost: true, valid: false },
    }), { status: 200, headers: { 'Content-Type': 'application/json' } }));
    mount('unknownslug.localhost:5173', '/hospital/login');
    expect(await screen.findByText('This HMS URL is not supported.')).toBeTruthy();
    expect(screen.queryByText('Portal content')).toBeNull();
  });

  it('fails closed for external hosts without requesting tenant context', async () => {
    mount('hms.example.net', '/hospital/login');
    expect(await screen.findByText('This HMS URL is not supported.')).toBeTruthy();
    expect(fetch).not.toHaveBeenCalled();
  });
});
