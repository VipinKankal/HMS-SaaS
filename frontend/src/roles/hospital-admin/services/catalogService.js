import { catalogs, catalogPayload } from '../schemas/catalogSchema.js';
import { read, write, readAll, assertScope, requireAdmin } from './adminService.js';

export async function catalogList(api, session, branch, kind) {
  requireAdmin(session, branch);
  const config = catalogs[kind];
  if (!config) throw new Error('Unsupported catalog.');
  return assertScope(
    await readAll(api, config.path, kind === 'wards' ? { branchId: branch.id } : {}),
    session,
    branch
  );
}
export async function catalogRecord(api, session, branch, kind, id) {
  requireAdmin(session, branch);
  if (!id) throw new Error('Select a catalog record.');
  const record = await read(api, `${catalogs[kind].path}/${encodeURIComponent(id)}`);
  if (!record?.id) throw new Error('Catalog record not found.');
  assertScope([record], session, branch);
  return record;
}
export async function saveCatalog(api, session, branch, kind, values, existing) {
  requireAdmin(session, branch);
  const config = catalogs[kind];
  const payload = catalogPayload(kind, values, existing);
  if ('price' in payload) throw new Error('Owner pricing cannot be changed here.');
  return write(
    api,
    existing && kind !== 'ipd-packages' ? 'put' : 'post',
    existing
      ? `${config.path}/${existing.id}${kind === 'ipd-packages' ? '/versions' : ''}`
      : config.path,
    payload
  );
}
export async function catalogOptions(api, session, branch, kind) {
  const options = {};
  const customOptions = await read(api, '/api/v1/branch/custom-options');
  for (const option of customOptions ?? []) {
    if (option.status !== 'ACTIVE') continue;
    options[option.fieldKey] ??= [];
    options[option.fieldKey].push(option.optionValue);
  }
  for (const field of catalogs[kind].fields) {
    if (!field.customField) continue;
    const predefined = field.options ?? [];
    options[field.name] = [...new Set([...predefined, ...(options[field.name] ?? []), 'OTHER'])];
  }
  if (kind === 'laboratory') {
    const data = await read(api, '/api/v1/laboratory/catalog/options');
    options.labCategory = data.categories;
    options.sample = data.sampleTypes;
  }
  if (kind === 'radiology') options.modality = await readAll(api, '/api/v1/radiology/modalities');
  if (kind === 'rooms') options.ward = await catalogList(api, session, branch, 'wards');
  if (kind === 'beds') {
    options.room = await catalogList(api, session, branch, 'rooms');
    const data = await read(api, '/api/v1/beds/options');
    options.bedType = data.bedTypes.map((row) => ({ id: row.code, name: row.label }));
    options.bedStatus = data.initialStatuses.map((row) => ({ id: row.code, name: row.label }));
    options.equipment = data.equipment.map((row) => ({ id: row.code, name: row.label }));
  }
  if (kind === 'ipd-packages') {
    options.department = await readAll(api, '/api/v1/departments', {
      branchId: branch.id,
      status: 'ACTIVE',
    });
    const [labs, radiology] = await Promise.all([
      catalogList(api, session, branch, 'laboratory'),
      catalogList(api, session, branch, 'radiology'),
    ]);
    options.services = [
      ...labs.map((row) => ({ ...row, type: 'LAB' })),
      ...radiology.map((row) => ({ ...row, type: 'RADIOLOGY' })),
    ];
  }
  return options;
}
