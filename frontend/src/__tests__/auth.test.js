import { describe, it, expect, beforeEach } from 'vitest';
import { classNames } from '../shared/utils/utils';
import { createRequestId } from '../api/client';
import { clearSession, getSession, setAuthenticatedSession } from '../auth/session';
import { normalizeApiError } from '../shared/utils/apiError';

describe('Session Utilities', () => {
  it('classNames utility works correctly', () => {
    expect(classNames('btn', 'btn-primary', null, undefined, false)).toBe('btn btn-primary');
    expect(classNames()).toBe('');
    expect(classNames(null, undefined)).toBe('');
  });
});

describe('Auth Guard Logic', () => {
  it('should determine permission access', () => {
    const permissions = ['PATIENT_VIEW', 'PATIENT_CREATE'];
    const hasPermission = (perm) => permissions.includes(perm);
    expect(hasPermission('PATIENT_VIEW')).toBe(true);
    expect(hasPermission('DOCTOR_VIEW')).toBe(false);
  });

  it('should determine feature access', () => {
    const features = ['OPD', 'LABORATORY'];
    const hasFeature = (feat) => features.includes(feat);
    expect(hasFeature('OPD')).toBe(true);
    expect(hasFeature('RADIOLOGY')).toBe(false);
  });
});

describe('API request IDs', () => {
  it('creates a canonical UUID v4 accepted by the backend request-ID filter', () => {
    expect(createRequestId()).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i);
  });
});

describe('Session persistence', () => {
  beforeEach(() => clearSession());

  it('keeps an authenticated session available to route guards after a reload-safe rehydration', () => {
    setAuthenticatedSession({
      accessToken: 'test-access-token', refreshToken: 'test-refresh-token',
      user: { id: 'user-id' }, organization: { slug: 'sveea', name: 'SVEAA' },
      roles: ['HOSPITAL_OWNER'], permissions: [], branches: [], features: [], expiresIn: 900,
    });
    expect(getSession().auth.organization.slug).toBe('sveea');
    expect(window.sessionStorage.getItem('hms.auth.session.v1')).toBeTruthy();
  });

  it('removes persisted authentication on logout', () => {
    setAuthenticatedSession({ accessToken: 'test-access-token', refreshToken: 'test-refresh-token', user: {}, organization: {}, roles: [], permissions: [], branches: [], features: [] });
    clearSession();
    expect(getSession().accessToken).toBeNull();
    expect(window.sessionStorage.getItem('hms.auth.session.v1')).toBeNull();
  });
});

describe('safe user-facing API messages', () => {
  const apiFailure = (status, code) => ({ response: { status, data: { code }, headers: {} } });

  it('does not present bad login credentials as an expired session', () => {
    expect(normalizeApiError(apiFailure(401, 'AUTH_INVALID_CREDENTIALS')).message)
      .toBe('Email or password is incorrect.');
  });

  it('provides a safe next step for access and appointment errors', () => {
    expect(normalizeApiError(apiFailure(403, 'BRANCH_ACCESS_DENIED')).message)
      .toContain('selected branch');
    expect(normalizeApiError(apiFailure(409, 'APPOINTMENT_SLOT_UNAVAILABLE')).message)
      .toContain('Choose another time');
  });
});
