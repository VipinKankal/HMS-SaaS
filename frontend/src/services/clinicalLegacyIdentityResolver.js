const scopeMatches = (record, organizationId, branchId) => record?.organizationId === organizationId && record?.branchId === branchId;
const relationshipMatches = (legacyRecord, canonicalRecord) => legacyRecord.patientId === canonicalRecord.patientId
  && (!legacyRecord.encounterId || legacyRecord.encounterId === canonicalRecord.encounterId)
  && (!legacyRecord.orderId || legacyRecord.orderId === canonicalRecord.orderId || legacyRecord.orderId === canonicalRecord.laboratoryOrderId)
  && (!legacyRecord.studyId || legacyRecord.studyId === canonicalRecord.studyId || legacyRecord.studyId === canonicalRecord.orderId);

/** Resolve only evidence-backed legacy identities; never creates or mutates records. */
export function resolveClinicalLegacyIdentity({ legacyId, legacyRecord, canonicalRecords = [], explicitMappings = [], organizationId, branchId }) {
  const explicit = explicitMappings.find((mapping) => mapping.legacyId === legacyId);
  if (explicit) {
    const target = canonicalRecords.find((record) => [record.id, record.orderId, record.studyId, record.sampleId].includes(explicit.canonicalId));
    if (!target || !scopeMatches(target, organizationId, branchId) || (explicit.organizationId && explicit.organizationId !== organizationId) || (explicit.branchId && explicit.branchId !== branchId) || !relationshipMatches(legacyRecord, target)) return { status: 'UNRESOLVED', legacyId, reason: 'Persisted mapping failed canonical scope or relationship validation.' };
    return { status: 'RESOLVED', legacyId, canonicalId: explicit.canonicalId, evidence: 'VALIDATED_EXPLICIT_MAPPING' };
  }
  const embeddedId = legacyRecord?.canonicalId || legacyRecord?.canonicalOrderId || legacyRecord?.canonicalStudyId || legacyRecord?.canonicalSampleId;
  if (embeddedId) {
    const target = canonicalRecords.find((record) => [record.id, record.orderId, record.studyId, record.sampleId].includes(embeddedId));
    if (target && scopeMatches(target, organizationId, branchId) && relationshipMatches(legacyRecord, target)) return { status: 'RESOLVED', legacyId, canonicalId: embeddedId, evidence: 'EMBEDDED_CANONICAL_REFERENCE' };
    return { status: 'UNRESOLVED', legacyId, reason: 'Embedded canonical reference failed validation.' };
  }
  const candidates = canonicalRecords.filter((record) => scopeMatches(record, organizationId, branchId) && relationshipMatches(legacyRecord, record));
  if (candidates.length === 1) return { status: 'RESOLVED', legacyId, canonicalId: candidates[0].id || candidates[0].orderId || candidates[0].studyId || candidates[0].sampleId, evidence: 'UNIQUE_VERIFIED_RELATIONSHIP' };
  if (candidates.length > 1) return { status: 'AMBIGUOUS', legacyId, reason: 'More than one canonical record satisfies the supplied relationship.' };
  return { status: 'UNRESOLVED', legacyId, reason: 'Insufficient provenance; organization, branch, patient and encounter/order relationship are not all available.' };
}
