import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import OwnerRoute from '../roles/hospital-owner/routes/OwnerRoute';
import { ownsCurrentTenant } from '../shared/utils/tenantHost';
import { useSession } from '../shared/hooks/useSession';
import { clearSession, getSession, setAuthenticatedSession, updateSessionTokens } from '../auth/session';

vi.mock('../shared/hooks/useSession', () => ({ useSession: vi.fn() }));
vi.mock('../shared/utils/tenantHost', async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, getCurrentHostname: () => 'sveea.lvh.me' };
});

const ownerSession = {
  accessToken: 'access-token',
  refreshToken: 'refresh-token',
  roles: ['HOSPITAL_OWNER'],
  organization: { id: 'org-1', name: 'sveea', code: '10010', slug: 'sveea' },
  user: { id: 'user-1', firstName: 'Aniket', lastName: 'Kankal', email: 'owner@example.com' },
};

function renderOwnerRoute() {
  return render(
    <MemoryRouter initialEntries={['/hospital-owner/dashboard']}>
      <Routes>
        <Route
          path="/hospital-owner/dashboard"
          element={<OwnerRoute><div>Owner Dashboard</div></OwnerRoute>}
        />
        <Route path="/login" element={<div>Login Page</div>} />
        <Route path="/access-denied" element={<div>Access Denied Page</div>} />
      </Routes>
    </MemoryRouter>,
  );
}

describe('OwnerRoute', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearSession();
  });
  afterEach(() => cleanup());

  it('redirects to /login when there is no session', () => {
    useSession.mockReturnValue({ accessToken: null, roles: [], organization: null });
    renderOwnerRoute();
    expect(screen.getByText('Login Page')).toBeTruthy();
  });

  it('redirects a wrong role to /access-denied', () => {
    useSession.mockReturnValue({ ...ownerSession, roles: ['NURSE'] });
    renderOwnerRoute();
    expect(screen.getByText('Access Denied Page')).toBeTruthy();
  });

  it('redirects SUPER_ADMIN on the tenant Owner route to /access-denied', () => {
    useSession.mockReturnValue({ ...ownerSession, roles: ['SUPER_ADMIN'] });
    renderOwnerRoute();
    expect(screen.getByText('Access Denied Page')).toBeTruthy();
  });

  it('redirects a stale session without a verified tenant slug to /access-denied', () => {
    useSession.mockReturnValue({ ...ownerSession, organization: { id: 'org-1', name: 'sveea', code: '10010' } });
    renderOwnerRoute();
    expect(screen.getByText('Access Denied Page')).toBeTruthy();
  });

  it('redirects a wrong tenant to /access-denied', () => {
    useSession.mockReturnValue({ ...ownerSession, organization: { ...ownerSession.organization, slug: 'other-hospital' } });
    renderOwnerRoute();
    expect(screen.getByText('Access Denied Page')).toBeTruthy();
  });

  it('renders the Owner Dashboard for a valid SVEEA Hospital Owner', () => {
    useSession.mockReturnValue(ownerSession);
    renderOwnerRoute();
    expect(screen.getByText('Owner Dashboard')).toBeTruthy();
  });
});

describe('ownsCurrentTenant', () => {
  const organization = { slug: 'sveea' };

  it('matches the verified tenant slug against the current hostname', () => {
    expect(ownsCurrentTenant(organization, 'sveea.lvh.me')).toBe(true);
  });

  it('is case-insensitive for slug and hostname', () => {
    expect(ownsCurrentTenant({ slug: 'SVEEA' }, 'Sveea.LVH.ME')).toBe(true);
  });

  it('rejects a different tenant hostname', () => {
    expect(ownsCurrentTenant(organization, 'other-hospital.lvh.me')).toBe(false);
  });

  it('rejects the platform admin hostname', () => {
    expect(ownsCurrentTenant(organization, 'admin.lvh.me')).toBe(false);
  });

  it('rejects a missing or blank slug (stale session without enrichment)', () => {
    expect(ownsCurrentTenant(null, 'sveea.lvh.me')).toBe(false);
    expect(ownsCurrentTenant({ slug: '  ' }, 'sveea.lvh.me')).toBe(false);
  });
});

describe('Session tenant slug across refresh', () => {
  beforeEach(() => clearSession());

  it('keeps the verified slug when a token refresh returns an organization without a slug', () => {
    setAuthenticatedSession({
      accessToken: 'access-1',
      refreshToken: 'refresh-1',
      user: { id: 'user-1' },
      organization: { id: 'org-1', name: 'sveea', code: '10010', slug: 'sveea' },
      roles: ['HOSPITAL_OWNER'],
      permissions: [],
      branches: [],
      features: [],
      expiresIn: 900,
    });

    updateSessionTokens({
      accessToken: 'access-2',
      refreshToken: 'refresh-2',
      expiresIn: 900,
      user: { id: 'user-1' },
      organization: { id: 'org-1', name: 'sveea', code: '10010' },
      roles: ['HOSPITAL_OWNER'],
      permissions: [],
      branches: [],
      features: [],
    });

    const { auth } = getSession();
    expect(auth.organization.slug).toBe('sveea');
    expect(auth.organization.id).toBe('org-1');
    expect(getSession().accessToken).toBe('access-2');
  });

  it('applies a slug when the refresh response provides one', () => {
    setAuthenticatedSession({
      accessToken: 'access-1',
      refreshToken: 'refresh-1',
      user: { id: 'user-1' },
      organization: { id: 'org-1', name: 'sveea', code: '10010', slug: 'sveea' },
      roles: ['HOSPITAL_OWNER'],
      permissions: [],
      branches: [],
      features: [],
      expiresIn: 900,
    });

    updateSessionTokens({
      accessToken: 'access-2',
      refreshToken: 'refresh-2',
      expiresIn: 900,
      organization: { id: 'org-1', name: 'sveea', code: '10010', slug: 'sveea' },
    });

    expect(getSession().auth.organization.slug).toBe('sveea');
  });

  it('does not enrich the organization when login tenant verification failed', () => {
    setAuthenticatedSession({
      accessToken: 'access-1',
      refreshToken: 'refresh-1',
      user: { id: 'user-1' },
      organization: { id: 'org-1', name: 'sveea', code: '10010' },
      roles: ['HOSPITAL_OWNER'],
      permissions: [],
      branches: [],
      features: [],
      expiresIn: 900,
    });

    expect(getSession().auth.organization.slug).toBeUndefined();
    expect(ownsCurrentTenant(getSession().auth.organization, 'sveea.lvh.me')).toBe(false);
  });

  it('clears tokens and storage on logout', () => {
    setAuthenticatedSession({
      accessToken: 'access-1',
      refreshToken: 'refresh-1',
      user: { id: 'user-1' },
      organization: { id: 'org-1', slug: 'sveea' },
      roles: ['HOSPITAL_OWNER'],
    });
    clearSession('logout');
    expect(getSession().accessToken).toBeNull();
    expect(getSession().refreshToken).toBeNull();
    expect(window.sessionStorage.getItem('hms.auth.session.v1')).toBeNull();
  });
});
