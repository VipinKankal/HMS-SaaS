import { expect, test } from '@playwright/test';

const BASE = 'http://localhost:8080';
const SUPER_ADMIN_EMAIL = 'superadmin@hms.test';
const SUPER_ADMIN_PASSWORD = 'SuperAdmin@2026';

const uniqueSuffix = () => Date.now().toString(36);

async function superAdminAuth(request) {
  const loginRes = await request.post(`${BASE}/api/v1/auth/login`, {
    data: { email: SUPER_ADMIN_EMAIL, password: SUPER_ADMIN_PASSWORD },
  });
  expect(loginRes.ok()).toBeTruthy();
  const body = await loginRes.json();
  expect(body.success).toBe(true);
  const token = body.data.accessToken;
  expect(token).toBeTruthy();
  return { Authorization: `Bearer ${token}` };
}

async function storeAuthInLocalStorage(page, token) {
  await page.evaluate((auth) => {
    localStorage.setItem('hms-super-admin-auth', JSON.stringify({
      accessToken: auth.accessToken,
      refreshToken: auth.refreshToken,
      tokenType: 'Bearer',
      expiresIn: auth.expiresIn,
      issuedAt: Date.now(),
      lastActivityAt: Date.now(),
      user: auth.user,
      organization: auth.organization,
      branches: auth.branches,
      roles: auth.roles,
      permissions: auth.permissions,
      features: auth.features,
    }));
  }, token);
}

test.describe('Super Admin Hospital Registration & Branch Setup (Real API)', () => {

  test('register hospital, get hospital, setup branches, URL lifecycle, approval, timelines, audit, emails',
    async ({ page, request }) => {
      const headers = await superAdminAuth(request);
      const suffix = uniqueSuffix();
      const orgEmail = `e2e-${suffix}@invalid.test`;
      const ownerEmail = `e2e-owner-${suffix}@invalid.test`;

      // 1. Register Hospital (POST /api/v1/super-admin/hospital-registrations)
      const regRes = await request.post(`${BASE}/api/v1/super-admin/hospital-registrations`, {
        headers,
        data: {
          hospitalName: `E2E Hospital ${suffix}`,
          hospitalType: 'GENERAL',
          establishedYear: 2020,
          gstin: 'GST123456789',
          licenseNumber: 'LIC-12345',
          officialEmail: orgEmail,
          contactNumber: '+919900000000',
          website: 'https://e2e.test',
          address: '1 E2E Medical Campus',
          city: 'Pune',
          state: 'Maharashtra',
          pinCode: '411001',
          country: 'India',
          ownerName: 'E2E Owner',
          ownerEmail,
          ownerMobile: '+919900000001',
          notes: 'E2E test registration',
        },
      });
      expect(regRes.ok()).toBeTruthy();
      const regBody = await regRes.json();
      expect(regBody.success).toBe(true);
      const hospitalId = regBody.data.id;
      expect(hospitalId).toBeTruthy();
      expect(regBody.data.status).toBe('REGISTERED');

      // 2. Get Hospital (GET /api/v1/super-admin/hospitals/{id})
      const getHospRes = await request.get(`${BASE}/api/v1/super-admin/hospitals/${hospitalId}`, { headers });
      expect(getHospRes.ok()).toBeTruthy();
      const getHospBody = await getHospRes.json();
      expect(getHospBody.success).toBe(true);
      expect(getHospBody.data.id).toBe(hospitalId);

      // Store auth in localStorage for frontend page navigation
      const loginBody = await request.post(`${BASE}/api/v1/auth/login`, {
        data: { email: SUPER_ADMIN_EMAIL, password: SUPER_ADMIN_PASSWORD },
      }).then(r => r.json());
      await storeAuthInLocalStorage(page, loginBody.data);

      // 3. Register Branches (POST /api/v1/super-admin/branch-registrations)
      const branchRes = await request.post(`${BASE}/api/v1/super-admin/branch-registrations`, {
        headers,
        data: {
          organizationId: hospitalId,
          planId: 'professional',
          branches: [
            {
              name: `E2E Main Branch ${suffix}`,
              phone: '+919900000002',
              email: `e2e-branch-${suffix}@invalid.test`,
              address: '2 E2E Medical Campus',
              city: 'Pune',
              state: 'Maharashtra',
              pin: '411002',
              country: 'India',
              visitRequired: false,
              mainBranch: true,
              waiverReason: 'E2E waiver fixture',
            },
          ],
        },
      });
      expect(branchRes.ok()).toBeTruthy();
      const branchBody = await branchRes.json();
      expect(branchBody.success).toBe(true);
      const branches = branchBody.data.branches || [];
      expect(branches.length).toBeGreaterThan(0);
      const branchId = branches[0].id;

      // 4. Get Branches (GET /api/v1/super-admin/hospitals/{id}/branches)
      const listBranchesRes = await request.get(
        `${BASE}/api/v1/super-admin/hospitals/${hospitalId}/branches`, { headers }
      );
      expect(listBranchesRes.ok()).toBeTruthy();
      const listBranchesBody = await listBranchesRes.json();
      expect(listBranchesBody.success).toBe(true);
      expect(listBranchesBody.data.length).toBeGreaterThan(0);

      // 5. Reserve URL (PUT /api/v1/super-admin/hospitals/{id}/url)
      const urlRes = await request.put(`${BASE}/api/v1/super-admin/hospitals/${hospitalId}/url`, {
        headers,
        data: { urlSlug: `e2e-${suffix}`, fullUrl: `https://e2e-${suffix}.vishukankal.com/login` },
      });
      expect(urlRes.ok()).toBeTruthy();
      const urlBody = await urlRes.json();
      expect(urlBody.success).toBe(true);
      expect(urlBody.data.status).toBe('RESERVED');

      // 6. Get URL (GET /api/v1/super-admin/hospitals/{id}/url)
      const getUrlRes = await request.get(`${BASE}/api/v1/super-admin/hospitals/${hospitalId}/url`, { headers });
      expect(getUrlRes.ok()).toBeTruthy();
      const getUrlBody = await getUrlRes.json();
      expect(getUrlBody.success).toBe(true);
      expect(getUrlBody.data.urlSlug).toBe(`e2e-${suffix}`);

      // 7. Approval Workflow - Site Visit (POST /api/v1/super-admin/branches/{id}/site-visit)
      const visitRes = await request.post(`${BASE}/api/v1/super-admin/branches/${branchId}/site-visit`, {
        headers,
        data: { visitDate: '2026-12-01', notes: 'E2E site visit', assignedPerson: 'E2E Inspector' },
      });
      expect(visitRes.ok()).toBeTruthy();

      // 8. Approval Workflow - Visit Waiver (POST /api/v1/super-admin/branches/{id}/visit-waiver)
      const waiverRes = await request.post(`${BASE}/api/v1/super-admin/branches/${branchId}/visit-waiver`, {
        headers,
        data: { reason: 'E2E waiver reason' },
      });
      expect(waiverRes.ok()).toBeTruthy();

      // 9. Approval Workflow - Owner Confirmation (POST /api/v1/super-admin/branches/{id}/owner-confirmation)
      const confirmRes = await request.post(`${BASE}/api/v1/super-admin/branches/${branchId}/owner-confirmation`, {
        headers,
        data: { decision: 'ACCEPT', reason: 'E2E owner accepts plan recommendation' },
      });
      expect(confirmRes.ok()).toBeTruthy();

      // 10. Approval Workflow - Authorize (POST /api/v1/super-admin/branches/{id}/authorize)
      const authRes = await request.post(`${BASE}/api/v1/super-admin/branches/${branchId}/authorize`, {
        headers,
      });
      expect(authRes.ok()).toBeTruthy();

      // 11. Get Subscription (GET /api/v1/super-admin/branches/{id}/subscription)
      const subRes = await request.get(`${BASE}/api/v1/super-admin/branches/${branchId}/subscription`, { headers });
      expect(subRes.ok()).toBeTruthy();
      const subBody = await subRes.json();
      expect(subBody.success).toBe(true);

      // 12. URL History (GET /api/v1/super-admin/hospitals/{id}/url/history)
      const urlHistoryRes = await request.get(`${BASE}/api/v1/super-admin/hospitals/${hospitalId}/url/history`, { headers });
      expect(urlHistoryRes.ok()).toBeTruthy();

      // 13. Timelines (GET /api/v1/super-admin/hospitals/{id}/timelines)
      const timelinesRes = await request.get(`${BASE}/api/v1/super-admin/hospitals/${hospitalId}/timelines`, { headers });
      expect(timelinesRes.ok()).toBeTruthy();
      const timelinesBody = await timelinesRes.json();
      expect(timelinesBody.success).toBe(true);

      // 14. Audit Events (GET /api/v1/super-admin/hospitals/{id}/audit-events)
      const auditRes = await request.get(`${BASE}/api/v1/super-admin/hospitals/${hospitalId}/audit-events`, { headers });
      expect(auditRes.ok()).toBeTruthy();
      const auditBody = await auditRes.json();
      expect(auditBody.success).toBe(true);

      // 15. Email Outbox (GET /api/v1/super-admin/emails)
      const emailsRes = await request.get(`${BASE}/api/v1/super-admin/emails`, { headers });
      expect(emailsRes.ok()).toBeTruthy();
      const emailsBody = await emailsRes.json();
      expect(emailsBody.success).toBe(true);

      // 16. Eligible Hospitals (GET /api/v1/super-admin/branch-setup/eligible-hospitals)
      const eligibleRes = await request.get(`${BASE}/api/v1/super-admin/branch-setup/eligible-hospitals`, { headers });
      expect(eligibleRes.ok()).toBeTruthy();

      // 17. Branch Setup List (GET /api/v1/super-admin/branch-setup)
      const setupListRes = await request.get(`${BASE}/api/v1/super-admin/branch-setup`, { headers });
      expect(setupListRes.ok()).toBeTruthy();

      // Verify frontend page loads with real auth
      await page.goto(`/super-admin/hospitals/${hospitalId}`);
      await expect(page.getByRole('heading', { name: `E2E Hospital ${suffix}` })).toBeVisible();
    }
  );
});
