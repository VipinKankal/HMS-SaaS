import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readdirSync, readFileSync } from 'node:fs';

test('all ten main pages have JSX and dedicated CSS; no old routes or backend clients remain', () => {
  const root = new URL('../', import.meta.url);
  const pages = [
    'Dashboard',
    'Patients',
    'PatientRegistration',
    'Appointments',
    'DoctorAutoSchedule',
    'LiveQueue',
    'BillingPayments',
    'IPDAdmissionDischarge',
    'TasksHandover',
    'ProfileSecurity',
  ];
  for (const page of pages)
    for (const extension of ['jsx', 'css'])
      assert.ok(existsSync(new URL(`pages/${page}/${page}.${extension}`, root)));
  const files = readdirSync(root, { recursive: true });
  assert.ok(!files.some((f) => /\.(ts|tsx)$/.test(f)));
  const routes = readFileSync(new URL('routes/index.jsx', root), 'utf8');
  assert.equal((routes.match(/path: '/g) || []).length, 11);
  assert.ok(!/book-appointment|confirmation|ReceptionistDashboardPage/.test(routes));
  const service = readFileSync(new URL('services/receptionistMockService.js', root), 'utf8');
  assert.ok(!/\bfetch\s*\(|axios|\/api\//.test(service));
});
