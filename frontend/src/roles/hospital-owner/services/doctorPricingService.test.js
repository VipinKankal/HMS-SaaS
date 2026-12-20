import { test } from 'node:test';
import assert from 'node:assert/strict';

import { today } from '../schemas/ownerPricingSchema.js';
import { currentVersion, pricingDefaults } from './ownerWorkspaceService.js';
import {
  previewDoctorFee,
  publishDoctorFee,
  loadDoctorPricing,
  loadDoctorHistory,
} from './doctorPricingService.js';

const identity = { role: 'HOSPITAL_OWNER', organizationId: 'org' };
const doctor = {
  doctorId: 'doctor-profile',
  userId: 'staff-account',
  name: 'Fixture Doctor',
  branchId: 'branch',
  branchName: 'Fixture Branch',
  accountStatus: 'INVITED',
  effective: null,
  branchBaseVersionId: null,
};
const response = (data) => ({ data: { success: true, data } });
const version = {
  id: 'price-version',
  service_id: doctor.doctorId,
  branch_id: doctor.branchId,
  price: '500.25',
  follow_up_price: '200',
  effective_from: '2099-01-01T00:00:00Z',
  created_at: '2026-01-01T00:00:00Z',
  derived_status: 'SCHEDULED',
  version_number: 1,
};
function apiFor(rows = [doctor], upcoming = []) {
  return {
    get: async (url) =>
      response(
        url.endsWith('/upcoming')
          ? upcoming
          : url.endsWith('/history')
            ? upcoming
            : { items: rows, totalElements: rows.length }
      ),
  };
}
test('newly discovered Doctors without pricing remain visible, deduplicated by profile and branch', async () => {
  const api = apiFor([]);
  assert.equal((await loadDoctorPricing(api, identity)).items.length, 0);
  api.get = apiFor([doctor, doctor, { ...doctor, doctorId: 'other-profile' }]).get;
  const data = await loadDoctorPricing(api, identity);
  assert.equal(data.items.length, 2);
  assert.equal(data.items[0].pricingStatus, 'Not Configured');
  assert.equal(data.items[0].accountStatus, 'INVITED');
  assert.equal(currentVersion(data, data.items[0].id), undefined);
  const defaults = pricingDefaults(data.items[0], null);
  assert.equal(defaults.currentPrice, 'Not Configured');
  assert.equal(defaults.newPrice, '');
  assert.equal(defaults.branchId, doctor.branchId);
  assert.equal(defaults.serviceId, data.items[0].id);
});
test('scheduled first fee is separate from active pricing and initial history is retained', async () => {
  const api = apiFor([{ ...doctor, branchBaseVersionId: version.id }], [version]);
  const data = await loadDoctorPricing(api, identity);
  assert.equal(data.items[0].pricingStatus, 'Scheduled');
  assert.equal(data.items[0].next.cents, 50025);
  assert.equal(currentVersion(data, data.items[0].id), undefined);
  const history = await loadDoctorHistory(api, identity, data.items[0]);
  assert.equal(history.versions[0].versionNumber, 1);
});
test('active backend fee takes precedence over future fee, branches are not mixed', async () => {
  const effective = {
    versionId: 'active',
    newFee: '400',
    followUpFee: '150',
    effectiveFrom: '2026-01-01T00:00:00Z',
  };
  const data = await loadDoctorPricing(
    apiFor(
      [{ ...doctor, effective, branchBaseVersionId: 'active' }],
      [version, { ...version, branch_id: 'foreign', price: '999' }]
    ),
    identity
  );
  assert.equal(data.items[0].pricingStatus, 'Active');
  assert.equal(data.items[0].next.cents, 50025);
  assert.equal(currentVersion(data, data.items[0].id).cents, 40000);
});
test('initial and revision use backend operation IDs and actual Doctor profile IDs', async () => {
  const calls = [];
  const api = apiFor();
  api.post = async (url, body) => {
    calls.push([url, body]);
    return response(
      url.endsWith('/preview')
        ? { valid: true, operationId: 'server-operation', rows: [] }
        : { published: true }
    );
  };
  const item = (await loadDoctorPricing(api, identity)).items[0];
  const values = {
    ...pricingDefaults(item, null),
    newPrice: '500',
    followUpFee: '200',
    effectiveFrom: today(),
    reason: 'Fixture initial setup',
  };
  const preview = await previewDoctorFee(api, identity, item, values);
  assert.equal(calls[0][1].mode, 'INITIAL');
  assert.equal(calls[0][1].rows[0].doctorId, doctor.doctorId);
  assert.equal(calls[0][1].rows[0].baseVersionId, null);
  assert.equal(calls[0][1].rows[0].branchId, doctor.branchId);
  assert.ok(calls[0][1].rows[0].effectiveFrom.endsWith('Z'));
  await publishDoctorFee(api, identity, preview);
  assert.deepEqual(calls[1][1], { operationId: 'server-operation' });
  await previewDoctorFee(api, identity, { ...item, branchBaseVersionId: 'latest' }, values);
  assert.equal(calls[2][1].mode, 'REVISION');
  assert.equal(calls[2][1].rows[0].baseVersionId, 'latest');
  assert.ok(calls.every(([url]) => url.startsWith('/api/v1/owner/doctor-fees/')));
});
test('null responses, missing selected IDs, unauthorized roles and rejected previews fail safely', async () => {
  await assert.rejects(loadDoctorPricing(null, identity), /Authenticated/);
  await assert.rejects(
    loadDoctorPricing(apiFor(), { ...identity, role: 'HOSPITAL_ADMIN' }),
    /Owner/
  );
  await assert.rejects(loadDoctorPricing({ get: async () => response(null) }, identity), /Invalid/);
  await assert.rejects(loadDoctorHistory(apiFor(), identity, null), /Select/);
  await assert.rejects(publishDoctorFee(apiFor(), identity, null), /approved/);
  const api = apiFor();
  api.post = async () =>
    response({ valid: false, rows: [{ errors: ['baseVersionId: conflict'] }] });
  const item = (await loadDoctorPricing(api, identity)).items[0];
  const values = {
    ...pricingDefaults(item, null),
    newPrice: '500',
    followUpFee: '200',
    effectiveFrom: today(),
    reason: 'Fixture',
  };
  await assert.rejects(previewDoctorFee(api, identity, item, values), /conflict/);
  await assert.rejects(
    previewDoctorFee(api, identity, item, { ...values, branchId: 'foreign' }),
    /branch changed/
  );
  await assert.rejects(
    previewDoctorFee(api, identity, item, { ...values, newPrice: '0' }),
    /positive/
  );
  await assert.rejects(
    previewDoctorFee(api, identity, item, { ...values, effectiveFrom: 'invalid' })
  );
});
