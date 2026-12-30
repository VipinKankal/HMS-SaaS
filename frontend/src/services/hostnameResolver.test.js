import { it, expect, describe } from 'vitest';

import { resolveHostname, getPlatformLoginUrl, isPathAllowedForHost } from './hostnameResolver';

const local = { platformHost: 'localhost', tenantBaseDomain: 'localhost', reservedLabels: ['admin', 'api', 'www'] };
const production = { platformHost: 'hms.com', tenantBaseDomain: 'hms.com', reservedLabels: ['admin', 'api', 'www'] };

describe('hostname resolution', () => {
  it('recognizes exact platform hosts and strips valid ports', () => {
    expect(resolveHostname('LOCALHOST:5173', local).type).toBe('PLATFORM');
    expect(resolveHostname('hms.com:443', production).type).toBe('PLATFORM');
  });

  it('recognizes one valid local or production tenant label', () => {
    expect(resolveHostname('citycare.localhost:5173', local)).toMatchObject({ type: 'TENANT', slug: 'citycare' });
    expect(resolveHostname('apollo.hms.com', production)).toMatchObject({ type: 'TENANT', slug: 'apollo' });
  });

  it('classifies reserved labels separately', () => {
    expect(resolveHostname('api.localhost', local).type).toBe('RESERVED');
    expect(resolveHostname('www.hms.com', production).type).toBe('RESERVED');
  });

  it.each([null, '', 'unknown.example.org', 'deep.citycare.hms.com', '-bad.hms.com', 'bad-.hms.com', 'hms.com.', 'citycare.localhost:70000', 'citycare.localhost/path'])('rejects unsupported or malformed host %s', (host) => {
    expect(resolveHostname(host, production).type).toBe('UNKNOWN');
  });

  it('allows only the portal route family belonging to the host class', () => {
    expect(isPathAllowedForHost('PLATFORM', '/super-admin/hospitals')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/lab-report-pdf')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/patient-profile')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/ipd-admission')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/ipd-discharge')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/ipd-transfer')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/verify-email-change')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/reset-password')).toBe(true);
    expect(isPathAllowedForHost('PLATFORM', '/hospital-owner')).toBe(false);
    expect(isPathAllowedForHost('TENANT', '/hospital-admin/branches')).toBe(true);
    expect(isPathAllowedForHost('TENANT', '/verify-email-change')).toBe(true);
    expect(isPathAllowedForHost('TENANT', '/reset-password')).toBe(false);
    expect(isPathAllowedForHost('TENANT', '/super-admin/login')).toBe(false);
    expect(isPathAllowedForHost('TENANT', '/sign-in')).toBe(false);
    expect(isPathAllowedForHost('UNKNOWN', '/hospital/login')).toBe(false);
  });

  it('builds the platform login link on the apex and retains the local dev port', () => {
    expect(getPlatformLoginUrl({ protocol: 'http:', hostname: 'citycare.localhost', port: '5173' }))
      .toBe('http://localhost:5173/super-admin/login');
    expect(getPlatformLoginUrl(
      { protocol: 'https:', hostname: 'citycare.hms.com', port: '' },
      { ...production, reservedLabels: production.reservedLabels }
    ))
      .toBe('https://hms.com/super-admin/login');
  });
});
