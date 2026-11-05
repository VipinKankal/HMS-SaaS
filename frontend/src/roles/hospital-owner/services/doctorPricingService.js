import { toCents, pricingSchema } from '../schemas/ownerPricingSchema.js';
import { requireOwner, unwrapOwnerResponse } from './ownerPortalClient.js';

function connection(api, identity) {
  requireOwner(identity);
  if (!api)
    throw new Error(
      'Authenticated Owner connection is required to load the Doctor Directory. No demo Doctors are shown.'
    );
}
const path = '/api/v1/owner/doctor-fees';
async function get(api, url, params) {
  return unwrapOwnerResponse(await api.get(url, { params }));
}
async function historyRows(api, params) {
  const rows = [];
  for (let page = 0; ; page += 1) {
    const batch = await get(api, `${path}/history`, { ...params, page, size: 100 });
    if (!Array.isArray(batch)) throw new Error('Invalid Doctor fee history response.');
    rows.push(...batch);
    if (batch.length < 100) return rows;
  }
}
export function feeVersion(row, itemId) {
  return {
    id: row.id,
    itemId,
    cents: toCents(row.price),
    components: { followUpFee: toCents(row.follow_up_price) },
    effectiveFrom: row.effective_from,
    createdAt: row.created_at,
    backendStatus:
      { ACTIVE: 'Active', SCHEDULED: 'Scheduled', SUPERSEDED: 'Superseded' }[row.derived_status] ??
      row.derived_status,
    versionNumber: row.version_number,
    actor: row.created_by,
    reason: row.change_reason,
    previousCents: row.previous_price == null ? null : toCents(row.previous_price),
    branchId: row.branch_id,
  };
}
export async function loadDoctorPricing(api, identity) {
  connection(api, identity);
  const catalog = [];
  for (let page = 0; ; page += 1) {
    const response = await get(api, path, { page, size: 100 });
    if (!response || !Array.isArray(response.items) || !Number.isInteger(response.totalElements))
      throw new Error('Invalid Doctor Directory response. Refresh or contact support.');
    catalog.push(...response.items);
    if (catalog.length >= response.totalElements) break;
    if (!response.items.length) throw new Error('Incomplete Doctor Directory response.');
  }
  const upcoming = [];
  for (let page = 0; ; page += 1) {
    const batch = await get(api, `${path}/upcoming`, { page, size: 100 });
    if (!Array.isArray(batch)) throw new Error('Invalid scheduled fee response.');
    upcoming.push(...batch);
    if (batch.length < 100) break;
  }
  const items = [
    ...new Map(
      catalog.map((row) => {
        if (!row?.doctorId || !row.branchId)
          throw new Error('Doctor Directory record is missing its Doctor or branch ID.');
        const id = `${row.doctorId}:${row.branchId}`;
        const effective = row.effective;
        const current = effective?.versionId
          ? {
              id: effective.versionId,
              itemId: id,
              cents: toCents(effective.newFee),
              components: { followUpFee: toCents(effective.followUpFee) },
              effectiveFrom: effective.effectiveFrom,
              backendStatus: 'Active',
              versionNumber: effective.versionNumber,
            }
          : null;
        const scope = row.branchBaseVersionId ? row.branchId : null;
        const scheduled = upcoming
          .filter(
            (version) =>
              version.service_id === row.doctorId &&
              (version.branch_id ?? null) === scope &&
              version.derived_status === 'SCHEDULED'
          )
          .sort((a, b) => a.effective_from.localeCompare(b.effective_from))[0];
        return [
          id,
          {
            ...row,
            id,
            module: 'doctor',
            current,
            next: scheduled ? feeVersion(scheduled, id) : null,
            pricingStatus: current ? 'Active' : scheduled ? 'Scheduled' : 'Not Configured',
          },
        ];
      })
    ).values(),
  ];
  return {
    items,
    branches: [
      ...new Map(
        items.map((item) => [item.branchId, { id: item.branchId, name: item.branchName }])
      ).values(),
    ],
    versions: items.flatMap((item) => [item.current, item.next].filter(Boolean)),
    history: [],
  };
}
export async function loadDoctorHistory(api, identity, item) {
  connection(api, identity);
  if (!item?.doctorId || !item?.branchId) throw new Error('Select a Doctor and branch first.');
  // Include central fallback versions as well as the selected branch's overrides.
  const rows = await historyRows(api, { doctorId: item.doctorId });
  return {
    versions: rows
      .filter(
        (row) =>
          row.service_id === item.doctorId &&
          (row.branch_id == null || row.branch_id === item.branchId)
      )
      .map((row) => feeVersion(row, item.id)),
  };
}
export async function previewDoctorFee(api, identity, item, values) {
  connection(api, identity);
  if (!item?.doctorId || !item?.branchId) throw new Error('Select a Doctor and branch first.');
  const parsed = pricingSchema('doctor').parse(values);
  if (parsed.branchId !== item.branchId || parsed.serviceId !== item.id)
    throw new Error('Selected Doctor or branch changed. Reload the record.');
  if (toCents(parsed.newPrice) <= 0 || toCents(parsed.followUpFee) <= 0)
    throw new Error('Consultation and follow-up fees must be positive.');
  const date = new Date(`${parsed.effectiveFrom}T00:00:00`);
  const effectiveFrom = new Date(Math.max(date.getTime(), Date.now())).toISOString();
  const payload = {
    mode: item.branchBaseVersionId ? 'REVISION' : 'INITIAL',
    rows: [
      {
        doctorId: item.doctorId,
        branchId: item.branchId,
        newFee: parsed.newPrice,
        followUpFee: parsed.followUpFee,
        effectiveFrom,
        reason: parsed.reason,
        baseVersionId: item.branchBaseVersionId ?? null,
      },
    ],
  };
  const response = unwrapOwnerResponse(await api.post(`${path}/preview`, payload));
  if (!response?.valid || !response.operationId)
    throw new Error(
      response?.rows?.flatMap((row) => row.errors ?? []).join('; ') ||
        'The backend did not approve this preview.'
    );
  return {
    operationId: response.operationId,
    item,
    values: parsed,
    previousCents: item.current?.cents,
    cents: toCents(parsed.newPrice),
    components: { followUpFee: toCents(parsed.followUpFee) },
    effectiveFrom,
  };
}
export async function publishDoctorFee(api, identity, preview) {
  connection(api, identity);
  if (!preview?.operationId) throw new Error('An approved backend preview is required.');
  const result = unwrapOwnerResponse(
    await api.post(`${path}/publish`, { operationId: preview.operationId })
  );
  if (result?.published !== true) throw new Error('The backend did not confirm publication.');
  return result;
}
