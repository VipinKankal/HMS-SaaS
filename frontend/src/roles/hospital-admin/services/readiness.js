import { staffName } from './staffName.js';
import { catalogPath } from '../constants/catalogRoutes.js';

export function staffReadiness(data, person) {
  const checks = data.checklists[person.id]?.checkpoints || [];
  const missing = checks.filter((item) => !item.completed).map((item) => item.label || item.key);
  if (!person.departmentId) missing.push('Department assignment');
  if (person.accountStatus !== 'ACTIVE') missing.push('Account active (staff workflow)');
  const total = checks.length + 2;
  const score = Math.round(((total - missing.length) / total) * 100);
  return {
    score,
    status: score === 100 ? 'READY' : score > 0 ? 'PARTIALLY_READY' : 'NOT_READY',
    missing,
    nextAction: missing[0] || 'Ready',
  };
}
export function catalogReadiness(data, kind, record) {
  const missing = [];
  if (!(record.name || record.number || record.bedNumber || record.roomNumber))
    missing.push('Name / number');
  if (['laboratory', 'radiology', 'wards', 'ipd-packages'].includes(kind) && !record.code)
    missing.push('Code');
  if (kind === 'laboratory' && !record.sampleTypeId) missing.push('Sample type');
  if (kind === 'radiology' && !record.modalityId) missing.push('Modality');
  if (kind === 'rooms' && !data.catalogs.wards.some((row) => row.id === record.wardId))
    missing.push('Valid ward');
  if (kind === 'beds' && !data.catalogs.rooms.some((row) => row.id === record.roomId))
    missing.push('Valid room');
  if (kind === 'ipd-packages' && !record.includedServices?.length)
    missing.push('Included services');
  return { status: missing.length ? 'INCOMPLETE' : 'COMPLETE', missing };
}
export function accessRisk(data, person) {
  const risks = [];
  const invites = data.invitations.filter((row) => row.userId === person.id);
  if (person.accountStatus === 'ACTIVE' && !invites.some((row) => row.status === 'ACCEPTED'))
    risks.push('Active account without accepted invitation');
  if (
    invites.some(
      (row) =>
        ['SENT', 'PENDING', 'EXPIRED'].includes(row.status) &&
        Date.parse(row.expiresAt) < Date.now()
    )
  )
    risks.push('Stale pending invitation');
  if (
    data.audit.filter((row) => row.entityId === person.id && row.outcome === 'DENIED').length >= 3
  )
    risks.push('Repeated simulated denied actions');
  return risks;
}
export function adminTasks(data) {
  const tasks = [];
  for (const person of data.staff) {
    const readiness = staffReadiness(data, person);
    const name = staffName(person);
    if (readiness.score < 100)
      tasks.push({
        id: 'onboard-' + person.id,
        title: 'Complete onboarding',
        record: name,
        module: 'Onboarding',
        priority: 'MEDIUM',
        workflow: '/hospital-admin/onboarding/' + person.id,
        recordId: person.id,
        explanation: readiness.missing.join(', '),
        createdAt: person.createdAt,
      });
    if (!data.shifts.some((row) => row.userId === person.id && row.status !== 'CANCELLED'))
      tasks.push({
        id: 'shift-' + person.id,
        title: 'Assign duty shift',
        record: name,
        module: 'Shifts',
        priority: 'MEDIUM',
        workflow: '/hospital-admin/shifts/assign?staffId=' + person.id,
        recordId: person.id,
        explanation: 'No non-cancelled assignment exists. Existing assignments remain unchanged.',
        createdAt: person.createdAt,
      });
    const risks = accessRisk(data, person);
    if (risks.length)
      tasks.push({
        id: 'access-' + person.id,
        title: 'Review demo access risk',
        record: name,
        module: 'Access',
        priority: 'HIGH',
        workflow: '/hospital-admin/access/' + person.id,
        recordId: person.id,
        explanation: risks.join(', '),
        createdAt: person.createdAt,
      });
  }
  for (const [kind, records] of Object.entries(data.catalogs))
    for (const record of records) {
      const readiness = catalogReadiness(data, kind, record);
      if (readiness.missing.length)
        tasks.push({
          id: kind + '-' + record.id,
          title: 'Complete catalog metadata',
          record: record.name || record.number || record.id,
          module: 'Catalogs',
          priority: 'MEDIUM',
          workflow: catalogPath(kind) + '/' + record.id + '/edit',
          recordId: record.id,
          explanation: readiness.missing.join(', '),
          createdAt: record.createdAt,
        });
    }
  return tasks.map((task) => ({
    ...task,
    status: data.reviewedActions?.[task.id] ? 'REVIEWED' : 'PENDING',
  }));
}
