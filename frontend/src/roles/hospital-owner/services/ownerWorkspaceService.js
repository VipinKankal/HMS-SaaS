import { requireOwner, unwrapOwnerResponse } from './ownerPortalClient.js';
import { pricingSchema } from '../schemas/ownerPricingSchema.js';
import { today, toCents } from '../schemas/ownerPricingSchema.js';
import { pricingModules } from '../schemas/ownerPricingSchema.js';
import { ownerBackendApi } from './ownerBackendApi.js';

export const OWNER_WORKSPACE_EVENT = 'hms-owner-workspace-change';
export const workspaceKey = (context) => {
  requireOwner(context);
  return `hms-owner-workspace:v1:${encodeURIComponent(context.organizationId)}`;
};

export async function fetchWorkspaceFromApi(api, context) {
  requireOwner(context);
  const response = await ownerBackendApi.dashboard(api);
  const dashboardData = response;
  return {
    organizationId: context.organizationId,
    branches: dashboardData.branchSummaries ? dashboardData.branchSummaries.map((bs) => ({
      id: bs.branchId,
      name: bs.branchName,
    })) : [],
    items: [],
    versions: [],
    history: [],
    notifications: dashboardData.alerts ? dashboardData.alerts.map((a) => ({
      id: a.id || `notice-${a.id}`,
      title: a.title,
      body: a.message,
      read: false,
      cleared: false,
      relatedPath: a.branchId ? '/hospital-owner/alerts' : '/hospital-owner/alerts',
      createdAt: a.createdAt || new Date().toISOString(),
      metadata: {},
    })) : [],
  };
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
  const payload = {
    itemId,
    module,
    branchId: parsed.branchId,
    newPrice: parsed.newPrice,
    effectiveFrom: parsed.effectiveFrom,
    reason: parsed.reason,
    components: Object.fromEntries(
      ['followUpFee', 'nursingCharge', 'serviceCharge', 'admissionDeposit']
        .filter((key) => parsed[key] !== undefined)
        .map((key) => [key, toCents(parsed[key])])
    ),
  };
  const response = unwrapOwnerResponse(await ownerBackendApi.catalog(api, { module, itemId }));
  if (!response) throw new Error('Unable to preview price. Catalog record not found.');
  return {
    item: response,
    values: parsed,
    previousCents: response.cents,
    cents: toCents(parsed.newPrice),
    components: payload.components,
    effectiveFrom: parsed.effectiveFrom,
  };
}

export async function publishPrice(api, context, preview) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required for publishing.');
  if (!preview?.item?.id) throw new Error('A pricing record is required for publishing.');
  const result = unwrapOwnerResponse(await ownerBackendApi.createVersion(api, {
    itemId: preview.item.id,
    module: preview.item.module,
    cents: preview.cents,
    components: preview.components,
    effectiveFrom: preview.effectiveFrom,
    reason: preview.values.reason,
  }));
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
