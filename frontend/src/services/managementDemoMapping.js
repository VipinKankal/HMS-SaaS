import { createConnectedDemoDataset } from './connectedDemoSeed.js';

export const MANAGEMENT_MAPPING_KEY = 'hms-connected-management-mapping-v1';

const LEGACY_OWNER_ORGANIZATION = 'demo-aarogya-001';
const LEGACY_ADMIN_ORGANIZATION = '50000000-0000-4000-8000-000000000001';
const LEGACY_ADMIN_BRANCH = '50000000-0000-4000-8000-000000000002';

const read = (storage) => { try { return JSON.parse(storage?.getItem(MANAGEMENT_MAPPING_KEY) || 'null'); } catch { return null; } };

export function buildManagementDemoMapping(dataset = createConnectedDemoDataset()) {
  const primary = dataset.branches.find((item) => item.organizationId === 'DEMO-HOSP-001' && item.name.endsWith('Main'));
  const cityCare = dataset.organizations.find((item) => item.organizationId === 'DEMO-HOSP-001');
  const unresolvedLegacyBranches = ['demo-east', 'demo-west', 'demo-north', 'demo-south', 'demo-lakeside'];
  return {
    version: 1,
    mappings: {
      superAdminOrganizationId: cityCare.organizationId,
      owner: { legacyOrganizationId: LEGACY_OWNER_ORGANIZATION, canonicalOrganizationId: cityCare.organizationId, status: 'EXPLICIT_DEMO_MAPPING' },
      hospitalAdmin: { legacyOrganizationId: LEGACY_ADMIN_ORGANIZATION, legacyBranchId: LEGACY_ADMIN_BRANCH, canonicalOrganizationId: cityCare.organizationId, canonicalBranchId: primary.branchId, status: 'EXPLICIT_DEMO_MAPPING' },
    },
    branchDecisions: unresolvedLegacyBranches.map((legacyBranchId) => ({ legacyBranchId, legacyOrganizationId: LEGACY_OWNER_ORGANIZATION, canonicalCandidateIds: [], decision: 'UNRESOLVED', confidence: 'NONE', evidence: ['Only legacy branch ID/display name is present; no stable canonical organization, branch code, address, or authorized mapping is supplied.'], fallback: 'LEGACY_MANAGEMENT_WORKFLOW' })),
    conflicts: [{ source: 'HOSPITAL_OWNER', field: 'branchId', values: unresolvedLegacyBranches, reason: 'Legacy Owner subscription branches have no unambiguous canonical CityCare branch mapping.' }],
  };
}

export function installManagementDemoMapping(storage = globalThis.localStorage) {
  const existing = read(storage);
  if (existing?.version === 1) return { ...existing, reused: true };
  const mapping = buildManagementDemoMapping();
  try { storage?.setItem(MANAGEMENT_MAPPING_KEY, JSON.stringify(mapping)); return { ...mapping, reused: false }; } catch { return { ...mapping, status: 'STORAGE_UNAVAILABLE' }; }
}

export function validateManagementDemoMapping(mapping = buildManagementDemoMapping()) {
  const errors = [];
  if (mapping.mappings.owner.canonicalOrganizationId !== mapping.mappings.hospitalAdmin.canonicalOrganizationId) errors.push('Owner and Hospital Admin organization mappings diverge');
  if (!mapping.mappings.hospitalAdmin.canonicalBranchId) errors.push('Hospital Admin has no canonical branch mapping');
  const targets = (mapping.branchDecisions || []).filter((item) => item.decision === 'VERIFIED').map((item) => item.canonicalBranchId).filter(Boolean);
  if (new Set(targets).size !== targets.length) errors.push('Duplicate canonical branch target without explicit validity');
  return { valid: errors.length === 0, errors, warnings: mapping.conflicts || [], mapping };
}

export function isConnectedManagementBranchAllowed(mapping, legacyBranchId) {
  return (mapping?.branchDecisions || []).some((item) => item.legacyBranchId === legacyBranchId && item.decision === 'VERIFIED');
}

export { LEGACY_ADMIN_BRANCH, LEGACY_ADMIN_ORGANIZATION, LEGACY_OWNER_ORGANIZATION };

