import { z } from 'zod';

import { requireOwner } from './ownerPortalClient.js';
import { isDemoDataReset } from '../../../services/demoDataReset.js';
import { today, toCents, pricingSchema, pricingModules } from '../schemas/ownerPricingSchema.js';

export const OWNER_WORKSPACE_EVENT = 'hms-owner-workspace-change';
export const workspaceKey = (context) => {
  requireOwner(context);
  return `hms-owner-workspace:v1:${encodeURIComponent(context.organizationId)}`;
};
export function createWorkspace(context) {
  const branches = [
    { id: 'BR-001', name: 'Central Branch' },
    { id: 'BR-002', name: 'East Branch' },
  ];
  const definitions = {
    doctor: [
      ['Dr. Meera Kulkarni', 'DOC-001', 60000],
      ['Dr. Rahul Shah', 'DOC-002', 80000],
    ],
    laboratory: [
      ['Complete Blood Count', 'LAB-CBC', 35000],
      ['HbA1c', 'LAB-HBA1C', 55000],
    ],
    radiology: [
      ['Chest X-Ray', 'RAD-CXR', 50000],
      ['Abdominal Ultrasound', 'RAD-USG', 120000],
    ],
    bed: [
      ['General Bed', 'BED-GEN', 150000],
      ['Private Bed', 'BED-PVT', 350000],
    ],
    package: [
      ['Day Care Package', 'PKG-DAY', 800000],
      ['Recovery Care Package', 'PKG-REC', 1500000],
    ],
  };
  const items = Object.entries(definitions).flatMap(([module, definitionsForModule]) =>
    branches.flatMap((branch) =>
      definitionsForModule.map(([name, code, cents], index) => ({
        id: `${module}-${branch.id}-${index}`,
        module,
        branchId: branch.id,
        branchName: branch.name,
        name,
        code,
        baseCents: cents,
        category: 'Pathology',
        modality: index ? 'Ultrasound' : 'X-Ray',
        wardCategory: index ? 'Private Room' : 'General Ward',
        bedType: index ? 'Private' : 'General',
        coverage: 'Existing approved definition (read-only)',
        duration: 'Not available',
        status: 'ACTIVE',
      }))
    )
  );
  const versions = items.map((item) => ({
    id: `base-${item.id}`,
    itemId: item.id,
    cents: item.baseCents,
    components: {},
    effectiveFrom: '2020-01-01',
    createdAt: '2020-01-01T00:00:00Z',
    actor: 'Demo baseline',
    reason: 'Illustrative starting price',
    cancelledAt: null,
  }));
  return {
    version: 1,
    organizationId: context.organizationId,
    branches,
    items,
    versions,
    history: [],
    notifications: [],
  };
}
const recordSchema = z.object({
  version: z.literal(1),
  organizationId: z.string(),
  branches: z.array(z.object({ id: z.string(), name: z.string() })),
  items: z.array(
    z.object({
      id: z.string(),
      module: z.enum(Object.keys(pricingModules)),
      branchId: z.string(),
      branchName: z.string(),
      name: z.string(),
      code: z.string(),
      baseCents: z.number().int().nonnegative(),
    })
  ),
  versions: z.array(
    z.object({
      id: z.string(),
      itemId: z.string(),
      cents: z.number().int().nonnegative(),
      components: z.record(z.string(), z.number().int().nonnegative()),
      effectiveFrom: z.string().regex(/^\d{4}-\d{2}-\d{2}$/),
      createdAt: z.string(),
      actor: z.string(),
      reason: z.string(),
      cancelledAt: z.string().nullable(),
    })
  ),
  history: z.array(
    z.object({ id: z.string(), itemId: z.string(), action: z.string(), at: z.string() })
  ),
  notifications: z.array(
    z.object({
      id: z.string(),
      title: z.string(),
      body: z.string(),
      read: z.boolean(),
      cleared: z.boolean(),
      relatedPath: z.string(),
      createdAt: z.string(),
      metadata: z.record(z.string(), z.unknown()).optional(),
    })
  ),
});
export function readWorkspace(context, storage = localStorage) {
  const key = workspaceKey(context);
  const raw = storage.getItem(key);
  if (raw === null) {
    const data = createWorkspace(context);
    if (isDemoDataReset(storage)) return { ...data, branches: [], items: [], versions: [], history: [], notifications: [] };
    storage.setItem(key, JSON.stringify(data));
    return data;
  }
  let data;
  try {
    data = JSON.parse(raw);
  } catch {
    throw new Error('Saved Owner workspace is malformed. Existing data has been preserved.');
  }
  if (
    !recordSchema.safeParse(data).success ||
    data.organizationId !== context.organizationId ||
    new Set(data.items.map((item) => item.id)).size !== data.items.length ||
    new Set(data.versions.map((version) => version.id)).size !== data.versions.length ||
    data.items.some((item) => !data.branches.some((branch) => branch.id === item.branchId)) ||
    data.versions.some((version) => !data.items.some((item) => item.id === version.itemId)) ||
    data.items.some(
      (item) =>
        !data.versions.some(
          (version) =>
            version.itemId === item.id && !version.cancelledAt && version.effectiveFrom <= today()
        )
    ) ||
    data.notifications.some((row) => !row.relatedPath.startsWith('/hospital-owner/'))
  )
    throw new Error(
      'Saved Owner workspace is invalid or belongs to another organization. Existing data has been preserved.'
    );
  return data;
}
function persist(context, data, storage) {
  storage.setItem(workspaceKey(context), JSON.stringify(data));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(OWNER_WORKSPACE_EVENT));
  return data;
}
export function currentVersion(data, itemId, onDate = today()) {
  return (data?.versions ?? [])
    .filter(
      (version) =>
        version.itemId === itemId &&
        !version.cancelledAt &&
        (version.backendStatus
          ? version.backendStatus === 'Active'
          : version.effectiveFrom <= onDate)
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
export function previewDemoPrice(context, module, itemId, values, storage = localStorage) {
  const data = readWorkspace(context, storage);
  const item = data.items.find((row) => row.id === itemId && row.module === module);
  const parsed = pricingSchema(module).parse(values);
  if (
    !item ||
    parsed.branchId !== item.branchId ||
    (parsed.serviceId && parsed.serviceId !== item.id)
  )
    throw new Error('Pricing record is outside the selected branch scope.');
  if (
    module === 'bed' &&
    (parsed.wardCategory !== item.wardCategory || parsed.bedType !== item.bedType)
  )
    throw new Error('Choose an existing ward and bed combination from the price list.');
  const base = currentVersion(data, item.id);
  const components = Object.fromEntries(
    ['followUpFee', 'nursingCharge', 'serviceCharge', 'admissionDeposit']
      .filter((key) => parsed[key] !== undefined)
      .map((key) => [key, toCents(parsed[key])])
  );
  if (toCents(parsed.currentPrice) !== base.cents)
    throw new Error('The current price changed. Close the form and reload this record.');
  return {
    item,
    baseVersionId: base.id,
    values: parsed,
    previousCents: base.cents,
    cents: toCents(parsed.newPrice),
    components,
  };
}
export function publishDemoPrice(context, preview, operationId, storage = localStorage) {
  const current = readWorkspace(context, storage);
  if (current.versions.some((row) => row.id === operationId)) return current;
  const checked = previewDemoPrice(
    context,
    preview.item.module,
    preview.item.id,
    preview.values,
    storage
  );
  if (checked.baseVersionId !== preview.baseVersionId)
    throw new Error(
      'This price was changed by another operation. Preview the current version again.'
    );
  if (
    current.versions.some(
      (row) =>
        row.itemId === checked.item.id &&
        !row.cancelledAt &&
        row.effectiveFrom === checked.values.effectiveFrom &&
        !row.id.startsWith('base-')
    )
  )
    throw new Error('A price version already exists for this effective date.');
  const at = new Date().toISOString();
  const version = {
    id: operationId,
    itemId: checked.item.id,
    cents: checked.cents,
    components: checked.components,
    effectiveFrom: checked.values.effectiveFrom,
    reason: checked.values.reason,
    createdAt: at,
    actor: 'Hospital Owner (Demo)',
    cancelledAt: null,
  };
  const entry = {
    id: `audit-${operationId}`,
    itemId: checked.item.id,
    module: pricingModules[checked.item.module].title,
    branch: checked.item.branchName,
    action:
      checked.values.effectiveFrom > today()
        ? 'Scheduled demo price version'
        : 'Published demo price version',
    recordId: operationId,
    oldValue: { cents: checked.previousCents },
    newValue: { cents: checked.cents, components: checked.components },
    actor: version.actor,
    at,
    reason: version.reason,
    result: 'Local demo only',
  };
  const notification = {
    id: `notice-${operationId}`,
    eventType: pricingModules[checked.item.module].eventType,
    title: `Demo: ${entry.action}`,
    body: `${checked.item.name} at ${checked.item.branchName}. No live prices were changed.`,
    read: false,
    cleared: false,
    relatedPath: `/hospital-owner/${pricingModules[checked.item.module].path}`,
    createdAt: at,
  };
  return persist(
    context,
    {
      ...current,
      versions: [...current.versions, version],
      history: [entry, ...current.history],
      notifications: [notification, ...current.notifications],
    },
    storage
  );
}
export function cancelDemoVersion(context, id, storage = localStorage) {
  const data = readWorkspace(context, storage);
  const version = data.versions.find((row) => row.id === id);
  if (!version || versionStatus(data, version) !== 'Scheduled')
    throw new Error('Only a future scheduled version can be cancelled.');
  const at = new Date().toISOString();
  const item = data.items.find((row) => row.id === version.itemId);
  return persist(
    context,
    {
      ...data,
      versions: data.versions.map((row) => (row.id === id ? { ...row, cancelledAt: at } : row)),
      history: [
        {
          id: `cancel-${id}`,
          itemId: item.id,
          module: pricingModules[item.module].title,
          branch: item.branchName,
          recordId: id,
          action: 'Cancelled demo scheduled change',
          oldValue: { status: 'Scheduled' },
          newValue: { status: 'Cancelled' },
          actor: 'Hospital Owner (Demo)',
          at,
          reason: 'Owner confirmed cancellation',
          result: 'Local demo only',
        },
        ...data.history,
      ],
    },
    storage
  );
}
export function updateDemoNotifications(context, action, id, storage = localStorage) {
  const data = readWorkspace(context, storage);
  if (id && !data.notifications.some((row) => row.id === id))
    throw new Error('Notification not found in this organization.');
  if (!['read', 'read-all', 'clear', 'clear-all'].includes(action))
    throw new Error('Unsupported notification action.');
  return persist(
    context,
    {
      ...data,
      notifications: data.notifications.map((row) =>
        id && row.id !== id
          ? row
          : { ...row, ...(action.startsWith('read') ? { read: true } : { cleared: true }) }
      ),
    },
    storage
  );
}

export function addDemoOwnerNotification(context, notification, storage = localStorage) {
  const data = readWorkspace(context, storage);
  const createdAt = new Date().toISOString();
  return persist(
    context,
    {
      ...data,
      notifications: [
        {
          id: `owner-notification-${Date.now()}`,
          title: notification.title,
          body: notification.body,
          read: false,
          cleared: false,
          relatedPath: notification.relatedPath || '/hospital-owner/alerts',
          createdAt,
          metadata: notification.metadata,
        },
        ...data.notifications,
      ],
    },
    storage
  );
}
