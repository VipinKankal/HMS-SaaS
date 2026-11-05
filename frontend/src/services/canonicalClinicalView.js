const scoped = (record, organizationId, branchId) => record?.organizationId === organizationId && record?.branchId === branchId;
const patientFor = (records, patientId) => records.find((item) => item.patientId === patientId);

export function getCanonicalLaboratoryViews(snapshot, { organizationId, branchId } = {}) {
  const patients = snapshot?.patients || [];
  const orders = (snapshot?.laboratoryOrders || []).filter((order) => scoped(order, organizationId, branchId));
  const samples = (snapshot?.laboratorySamples || []).filter((sample) => scoped(sample, organizationId, branchId));
  return samples.map((sample) => {
    const order = orders.find((item) => item.orderId === sample.laboratoryOrderId || item.orderId === sample.orderId);
    const patient = patientFor(patients, sample.patientId);
    if (!order || !patient || order.patientId !== sample.patientId || order.encounterId !== sample.encounterId) return null;
    return { origin: 'CANONICAL', organizationId, branchId, canonicalPatientId: patient.patientId, canonicalEncounterId: sample.encounterId, canonicalOrderId: order.orderId, canonicalSampleId: sample.sampleId, testCode: order.catalogId || order.testCode || '', lifecycleStatus: sample.status, displayPatientName: patient.name || '', displayOrderLabel: order.name || order.test || order.catalogId || '', provenanceStatus: 'VERIFIED' };
  }).filter(Boolean);
}

export function getCanonicalRadiologyViews(snapshot, { organizationId, branchId } = {}) {
  const patients = snapshot?.patients || [];
  const studies = (snapshot?.radiologyStudies || []).filter((study) => scoped(study, organizationId, branchId));
  return studies.map((study) => {
    const patient = patientFor(patients, study.patientId);
    if (!patient || study.patientId !== patient.patientId || !study.encounterId) return null;
    return { origin: 'CANONICAL', organizationId, branchId, canonicalPatientId: patient.patientId, canonicalEncounterId: study.encounterId, canonicalOrderId: study.orderId, canonicalStudyId: study.studyId, studyCode: study.studyCode || '', lifecycleStatus: study.status, displayPatientName: patient.name || '', displayStudyLabel: study.name || study.examination || study.studyCode || '', provenanceStatus: 'VERIFIED' };
  }).filter(Boolean);
}
