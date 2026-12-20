import { ownerBackendApi } from './ownerBackendApi.js';
import { requireOwner, unwrapOwnerResponse } from './ownerPortalClient.js';
import { today , toCents, pricingSchema  } from '../schemas/ownerPricingSchema.js';

export const OWNER_WORKSPACE_EVENT = 'hms-owner-workspace-change';
export const workspaceKey = (context) => {
  requireOwner(context);
  return `hms-owner-workspace:v1:${encodeURIComponent(context.organizationId)}`;
};

const pricingPath = {
  laboratory: '/api/v1/laboratory/pricing',
  radiology: '/api/v1/owner/radiology-pricing',
  ward: '/api/v1/owner/ipd-pricing', room: '/api/v1/owner/ipd-pricing', bed: '/api/v1/owner/ipd-pricing',
  package: '/api/v1/owner/ipd-pricing',
};
const amountCents = (value) => value == null ? null : Math.round(Number(value) * 100);
const scopedItemId = (serviceId, branchId) => `${serviceId}:${branchId}`;
const priceVersion = (itemId, id, price, effectiveFrom, createdAt, backendStatus) => ({
  id, itemId, cents: amountCents(price), effectiveFrom: effectiveFrom?.slice(0, 10),
  createdAt: createdAt || effectiveFrom, backendStatus,
});

export async function fetchWorkspaceFromApi(api, context, module, selectedBranch) {
  requireOwner(context);
  if (!pricingPath[module]) throw new Error('Unsupported pricing category.');
  const branches = await ownerBackendApi.ipdBranches(api);
  const visibleBranches = selectedBranch ? branches.filter((row) => row.id === selectedBranch) : branches;
  if (selectedBranch && !visibleBranches.length) throw new Error('Branch is unavailable.');
  const catalogs = await Promise.all(visibleBranches.map(async (branch) => {
    const data = await ownerBackendApi.pricingCatalog(api, module, branch.id);
    return { branch, rows: Array.isArray(data) ? data : data.items || [] };
  }));
  const items = [];
  const versions = [];
  for (const { branch, rows } of catalogs) for (const row of rows) {
    const serviceId = row.service_id || row.id;
    const itemId = scopedItemId(serviceId, branch.id);
    const currentPrice = row.current_price;
    const currentVersionId = row.current_version_id;
    const scheduledPrice = row.scheduled_price;
    items.push({
      id: itemId, serviceId, module, branchId: branch.id, branchName: branch.name,
      name: row.name || row.service_name || row.room_number || row.code,
      code: row.code || row.room_number || row.bed_number,
      status: row.status || row.inventory_status, category: row.category || row.kind,
      modality: row.modality, pricingStatus: row.pricing_status,
      currentPrice, currentVersionId, baseVersionId: row.base_version_id || row.latest_version_id,
      definitionVersionId: row.definition_version_id,
    });
    if (currentPrice != null) versions.push(priceVersion(itemId, currentVersionId || `current:${itemId}`,
      currentPrice, row.current_effective_from || row.effective_from || new Date().toISOString(),
      row.created_at, 'Active'));
    if (scheduledPrice != null) versions.push(priceVersion(itemId, `scheduled:${itemId}`,
      scheduledPrice, row.scheduled_from || row.effective_from, row.created_at, 'Scheduled'));
  }
  return {
    organizationId: context.organizationId,
    branches,
    items,
    versions,
    history: [],
  };
}

export async function fetchPriceHistory(api, context, module, item) {
  requireOwner(context);
  const rows = await ownerBackendApi.pricingHistory(api, module, item.serviceId, item.branchId);
  const history = (Array.isArray(rows) ? rows : rows.items || []).map((row) => priceVersion(
    item.id, row.id, row.selling_price ?? row.price, row.effective_from,
    row.created_at, row.temporal_status === 'SCHEDULED' ? 'Scheduled' :
      row.temporal_status === 'CANCELLED' ? 'Cancelled' :
      row.temporal_status === 'SUPERSEDED' ? 'Superseded' : undefined));
  const active = history.filter((version) => !version.backendStatus && version.effectiveFrom <= today())
    .sort((a, b) => b.effectiveFrom.localeCompare(a.effectiveFrom) || b.createdAt.localeCompare(a.createdAt))[0];
  return history.map((version) => ({ ...version, backendStatus: version.backendStatus ||
    (version.id === active?.id ? 'Active' : 'Superseded') }));
}

export function currentVersion(data, itemId) {
  return (data?.versions ?? [])
    .filter(
      (version) =>
        version.itemId === itemId &&
        !version.cancelledAt &&
        (version.backendStatus
          ? version.backendStatus === 'Active'
          : version.effectiveFrom <= today())
    )
    .sort(
      (a, b) =>
        b.effectiveFrom.localeCompare(a.effectiveFrom) || b.createdAt.localeCompare(a.createdAt)
    )[0];
}

export function versionStatus(data, version) {
  if (version?.backendStatus) return version.backendStatus;
  return version.cancelledAt
    ? 'Cancelled'
    : version.effectiveFrom > today()
      ? 'Scheduled'
      : currentVersion(data, version.itemId)?.id === version.id
        ? 'Active'
        : 'Superseded';
}

export function pricingDefaults(item, current) {
  return {
    branchId: item.branchId,
    serviceId: item.id,
    consultationType: 'New consultation',
    currentPrice: current ? String(current.cents / 100) : 'Not Configured',
    newPrice: current ? String(current.cents / 100) : '',
    followUpFee:
      current?.components?.followUpFee != null
        ? String(current.components.followUpFee / 100)
        : item.doctorId ? '' : '300',
    followUpValidity: 'Not supported by current pricing DTO',
    wardCategory: item.wardCategory,
    bedType: item.bedType,
    code: item.code,
    pricingUnit: { laboratory: 'Per test', radiology: 'Per procedure', ward: 'Per day',
      room: 'Per day', bed: 'Per day', package: 'Per package' }[item.module] || '',
    category: item.category,
    modality: item.modality,
    nursingCharge: String((current?.components?.nursingCharge ?? 20000) / 100),
    serviceCharge: String((current?.components?.serviceCharge ?? 10000) / 100),
    admissionDeposit: String((current?.components?.admissionDeposit ?? 500000) / 100),
    coverage: item.coverage,
    duration: item.duration,
    effectiveFrom: today(),
    reason: '',
  };
}

export async function previewPrice(api, context, module, itemId, values) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required for pricing preview.');
  const parsed = pricingSchema(module).parse(values);
  const item = values.item;
  if (!item || item.id !== itemId || parsed.branchId !== item.branchId)
    throw new Error('Selected service and branch do not match.');
  const selectedTime = new Date(`${parsed.effectiveFrom}T00:00:00+05:30`);
  const effectiveFrom = new Date(Math.max(selectedTime.getTime(), Date.now())).toISOString();
  const response = await ownerBackendApi.previewPricing(api, module, item, {
    price: parsed.newPrice, effectiveFrom,
    reason: parsed.reason?.trim() || 'Price updated by hospital owner',
  });
  if (!response?.valid || !response.operationId)
    throw new Error(response?.rows?.flatMap((row) => row.errors || []).join('; ') || 'Price preview failed.');
  return {
    item,
    values: parsed,
    operationId: response.operationId,
    previousCents: amountCents(item.currentPrice),
    cents: toCents(parsed.newPrice),
    effectiveFrom: parsed.effectiveFrom,
  };
}

export async function publishPrice(api, context, preview) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required for publishing.');
  if (!preview?.item?.id) throw new Error('A pricing record is required for publishing.');
  const result = await ownerBackendApi.publishPricing(api, preview.item.module, preview.operationId);
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(OWNER_WORKSPACE_EVENT));
  return result;
}

export async function cancelVersion(api, context, id) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required for cancellation.');
  const result = unwrapOwnerResponse(await ownerBackendApi.cancelVersion(api, id));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(OWNER_WORKSPACE_EVENT));
  return result;
}

export async function updateNotifications(api, context, action, id) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required for notification actions.');
  if (!['read', 'read-all', 'clear', 'clear-all'].includes(action))
    throw new Error('Unsupported notification action.');
  const result = unwrapOwnerResponse(await ownerBackendApi.notificationAction(api, action, id));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(OWNER_WORKSPACE_EVENT));
  return result;
}
