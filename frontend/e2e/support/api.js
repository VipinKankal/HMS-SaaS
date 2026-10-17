import { request as playwrightRequest } from '@playwright/test';

const API_ORIGIN = process.env.E2E_API_ORIGIN || 'http://localhost:8080';
const BASE = `${API_ORIGIN}/api/v1`;

export const SUPER_ADMIN_EMAIL = process.env.E2E_SUPER_EMAIL || 'admin@hms.local';
export const SUPER_ADMIN_PASSWORD =
  process.env.E2E_SUPER_PASSWORD || 'Platform-bootstrap-pass-42';

export function uniqueCode(prefix) {
  const stamp = Date.now().toString(36).toUpperCase();
  const rand = Math.random().toString(36).slice(2, 6).toUpperCase();
  return `${prefix}${stamp}${rand}`;
}

export async function newApiContext() {
  return playwrightRequest.newContext({
    baseURL: API_ORIGIN,
    extraHTTPHeaders: { Accept: 'application/json' },
  });
}

function url(path) {
  return `${BASE}${path}`;
}

function authHeaders(token) {
  return token ? { Authorization: `Bearer ${token}` } : {};
}

async function body(response) {
  const text = await response.text();
  try {
    return text ? JSON.parse(text) : {};
  } catch {
    return { raw: text };
  }
}

export async function login(ctx, email, password) {
  const response = await ctx.post(url('/auth/login'), { data: { email, password } });
  const json = await body(response);
  if (!response.ok() || json?.success !== true) {
    throw new Error(`login(${email}) failed: ${response.status()} ${JSON.stringify(json)}`);
  }
  return json.data;
}

export async function currentCompany(ctx, token) {
  const response = await ctx.get(url('/companies/current'), { headers: authHeaders(token) });
  const json = await body(response);
  if (!response.ok()) throw new Error(`currentCompany failed: ${response.status()}`);
  return json.data;
}

export async function createOrganization(ctx, token, companyId, overrides = {}) {
  const code = uniqueCode('ORG');
  const payload = {
    companyId,
    name: `E2E Hospital ${code}`,
    code,
    email: `${code.toLowerCase()}@example.test`,
    timezone: 'Asia/Kolkata',
    currencyCode: 'INR',
    status: 'ACTIVE',
    ...overrides,
  };
  const response = await ctx.post(url('/organizations'), { headers: authHeaders(token), data: payload });
  const json = await body(response);
  if (response.status() !== 201) {
    throw new Error(`createOrganization failed: ${response.status()} ${JSON.stringify(json)}`);
  }
  return json.data;
}

export async function createBranch(ctx, token, organizationId, name) {
  const code = uniqueCode('BR');
  const payload = {
    organizationId,
    name,
    code,
    timezone: 'Asia/Kolkata',
    status: 'ACTIVE',
  };
  const response = await ctx.post(url('/branches'), { headers: authHeaders(token), data: payload });
  const json = await body(response);
  if (response.status() !== 201) {
    throw new Error(`createBranch failed: ${response.status()} ${JSON.stringify(json)}`);
  }
  return json.data;
}

export async function createPlan(ctx, token, companyId, overrides = {}) {
  const payload = {
    companyId,
    name: `E2E Standard ${uniqueCode('P')}`,
    code: uniqueCode('PLAN'),
    billingCycle: 'MONTHLY',
    price: 4999.0,
    currencyCode: 'INR',
    trialDays: 14,
    status: 'ACTIVE',
    ...overrides,
  };
  const response = await ctx.post(url('/plans'), { headers: authHeaders(token), data: payload });
  const json = await body(response);
  if (response.status() !== 201) {
    throw new Error(`createPlan failed: ${response.status()} ${JSON.stringify(json)}`);
  }
  return json.data;
}

export async function createStaffViaApi(
  ctx,
  token,
  organizationId,
  email,
  roleCode,
  branchId,
  password = 'Staff-pass-42',
) {
  const response = await ctx.post(url('/users'), {
    headers: authHeaders(token),
    data: {
      organizationId,
      firstName: 'Staff',
      lastName: 'Api',
      email,
      password,
      mustChangePassword: true,
      roleCode,
      branchId,
    },
  });
  const json = await body(response);
  if (response.status() !== 201) {
    throw new Error(`createStaffViaApi failed: ${response.status()} ${JSON.stringify(json)}`);
  }
  return json.data;
}

export async function listUsers(ctx, token, organizationId) {
  const response = await ctx.get(url(`/users?organizationId=${organizationId}&size=100`), {
    headers: authHeaders(token),
  });
  const json = await body(response);
  if (!response.ok()) throw new Error(`listUsers failed: ${response.status()}`);
  return json.data?.content || [];
}

export async function createInvitation(ctx, token, organizationId, email, roleCode, branchId = null) {
  const response = await ctx.post(url('/invitations'), {
    headers: authHeaders(token),
    data: { organizationId, email, roleCode, branchId },
  });
  const json = await body(response);
  if (response.status() !== 201) {
    throw new Error(`createInvitation failed: ${response.status()} ${JSON.stringify(json)}`);
  }
  return json.data;
}

export function tokenFromInviteUrl(inviteUrl) {
  const parsed = new URL(inviteUrl);
  return parsed.searchParams.get('token');
}
