import { test } from 'node:test';
import assert from 'node:assert/strict';

import { previewPrice, publishPrice, fetchPriceHistory, fetchWorkspaceFromApi } from './ownerWorkspaceService.js';

const identity = { role: 'HOSPITAL_OWNER', organizationId: 'hospital-1' };
const response = (data) => ({ data: { success: true, data } });

test('owner catalog keeps service and branch identity and current price', async () => {
  const api = {
    get: async (url, options) => response(url.endsWith('/branches')
      ? [{ id: 'branch-1', name: 'Main' }]
      : [{ id: 'service-1', code: 'LAB001', name: 'CBC', current_price: '400.00',
        current_version_id: 'version-1', latest_version_id: 'version-1',
        current_effective_from: '2026-01-01T00:00:00Z' }]),
  };
  const data = await fetchWorkspaceFromApi(api, identity, 'laboratory');
  assert.equal(data.items[0].id, 'service-1:branch-1');
  assert.equal(data.items[0].serviceId, 'service-1');
  assert.equal(data.versions[0].cents, 40000);
});

test('owner laboratory price preview and publication use selected service and branch', async () => {
  const calls = [];
  const api = { post: async (url, body) => {
    calls.push([url, body]);
    return response(url.endsWith('/preview')
      ? { valid: true, operationId: 'operation-1', rows: [] }
      : { published: true });
  } };
  const item = { id: 'service-1:branch-1', serviceId: 'service-1', branchId: 'branch-1',
    module: 'laboratory', currentPrice: '400', baseVersionId: 'version-1' };
  const preview = await previewPrice(api, identity, 'laboratory', item.id, {
    item, branchId: 'branch-1', serviceId: item.id, currentPrice: '400', newPrice: '450',
    code: 'LAB001', category: '', effectiveFrom: '2099-01-01', reason: 'Revision',
  });
  await publishPrice(api, identity, preview);
  assert.equal(calls[0][1][0].testId, 'service-1');
  assert.equal(calls[0][1][0].branchId, 'branch-1');
  assert.equal(calls[1][0], '/api/v1/laboratory/pricing/operations/operation-1/publish');
});

test('history is fetched for the selected service and branch', async () => {
  const api = { get: async (url, options) => {
    assert.equal(options.params.branchId, 'branch-1');
    assert.ok(url.endsWith('/history/service-1'));
    return response([{ id: 'v1', price: '250', effective_from: '2026-01-01T00:00:00Z' }]);
  } };
  const versions = await fetchPriceHistory(api, identity, 'laboratory', {
    id: 'service-1:branch-1', serviceId: 'service-1', branchId: 'branch-1',
  });
  assert.equal(versions[0].cents, 25000);
});

test('IPD pricing uses the category, service ID, branch ID and full history pages', async () => {
  const requests = [];
  const api = {
    get: async (url, { params } = {}) => {
      requests.push([url, params]);
      if (url.endsWith('/branches')) return response([{ id: 'branch-1', name: 'Main' }]);
      if (url.endsWith('/catalog')) return response({ items: [{ service_id: 'room-1',
        branch_id: 'branch-1', code: 'ROM001', name: 'Room 1', base_version_id: null }], totalElements: 1 });
      return response({ items: [{ id: 'price-1', price: '100', effective_from: '2026-01-01T00:00:00Z' }], totalElements: 1 });
    },
    post: async (url, payload) => {
      requests.push([url, payload]);
      return response({ valid: true, operationId: 'operation-1', rows: [] });
    },
  };
  const data = await fetchWorkspaceFromApi(api, identity, 'room', 'branch-1');
  assert.equal(data.items[0].id, 'room-1:branch-1');
  const item = data.items[0];
  const history = await fetchPriceHistory(api, identity, 'room', item);
  assert.equal(history[0].cents, 10000);
  await previewPrice(api, identity, 'room', item.id, {
    item, branchId: item.branchId, serviceId: item.id, code: item.code,
    currentPrice: 'Not Configured', newPrice: '100', effectiveFrom: '2099-01-01', reason: 'Initial rate',
  });
  assert.equal(requests[1][1].kind, 'IPD_ROOM');
  assert.equal(requests[2][1].kind, 'IPD_ROOM');
  assert.equal(requests[3][1].rows[0].serviceId, 'room-1');
});
