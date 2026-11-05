import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';

const HOUR = 3600000;
const eventName = 'hms-super-admin-hospital-onboarding-change';
const validTime = (value) => value && Number.isFinite(Date.parse(value)) ? Date.parse(value) : null;
const dayBucket = (time) => new Date(time).toISOString().slice(0, 10);

// Explicit foreground demo reconciliation. This is NOT a background scheduler.
// Only a verified SUPER_ADMIN may reconcile notifications for their organization.
export function reconcilePhase6Reminders(context, storage = localStorage, now = Date.now()) {
  if (!context?.authenticated || context.role !== 'SUPER_ADMIN' || !context.organizationId || !context.adminId)
    throw new Error('Authorized SUPER_ADMIN is required to reconcile demo reminders.');
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const state = readHospitalOnboarding(storage);
  const notifications = state.notifications || [];
  const emitted = [];
  const queue = (hospital, branch, type, recipient, recipientId, milestone, title, relatedPath) => {
    if (!recipientId) return;
    const dedupeKey = `PHASE6:${hospital.organizationId}:${hospital.id}:${branch.branchId}:${type}:${recipientId}:${milestone}`;
    if ([...notifications, ...emitted].some((entry) => entry.dedupeKey === dedupeKey)) return;
    emitted.push({ id: dedupeKey, dedupeKey, eventType: type, title, body: `${hospital.hospitalName || hospital.id} · ${branch.name || branch.branchId}`,
      message: title, recipient, recipientId, organizationId: hospital.organizationId, hospitalId: hospital.id,
      branchId: branch.branchId, createdAt: new Date(now).toISOString(), read: false, cleared: false, relatedPath });
  };
  for (const hospital of state.hospitals || []) {
    if (hospital.organizationId !== context.organizationId) continue;
    for (const branch of hospital.registeredBranches || []) {
      const admin = branch.admin?.status === 'ACTIVE' ? branch.admin : null;
      if (admin) {
        const activated = validTime(admin.assignmentActivatedAt || admin.firstLoginAt);
        for (const task of branch.pendingTaskReviews || []) {
          if (task.organizationId !== hospital.organizationId || task.branchId !== branch.branchId || !['PENDING', 'UNDER_REVIEW', 'RESPONSIBILITY_ACCEPTED'].includes(task.status)) continue;
          const taskKey = task.id;
          if (activated && now >= activated + 24 * HOUR && !task.currentResponsibleAdminId)
            queue(hospital, branch, 'PENDING_TASK_24H', 'HOSPITAL_ADMIN', admin.id, `${taskKey}:${activated}`, `Pending task needs responsibility review: ${task.title || taskKey}`, '/hospital-admin/pending-tasks');
          if (activated && now >= activated + 72 * HOUR && !task.currentResponsibleAdminId)
            queue(hospital, branch, 'PENDING_TASK_OWNER_72H', 'HOSPITAL_OWNER', hospital.ownerReferenceId, `${taskKey}:${activated}`, `Pending task remains unassigned: ${task.title || taskKey}`, '/hospital-owner/admins');
          const due = validTime(task.followUpAt);
          if (task.status === 'UNDER_REVIEW' && due && now > due)
            queue(hospital, branch, 'PENDING_TASK_OVERDUE', 'HOSPITAL_ADMIN', admin.id, `${taskKey}:${dayBucket(now)}`, `Overdue task review: ${task.title || taskKey}`, '/hospital-admin/pending-tasks');
        }
      }
      const vacancy = (branch.emergencyRecoveries || []).filter((r) => r.status !== 'ADMIN_ACTIVE' && !admin);
      for (const recovery of vacancy) {
        const incident = (hospital.emergencyIncidents || []).find((item) => item.id === recovery.incidentId);
        const revoked = validTime(incident?.revokedAt);
        if (!revoked) continue;
        const age = now - revoked;
        for (const [milestone, threshold] of [['IMMEDIATE', 0], ['24H', 24 * HOUR], ['48H', 48 * HOUR]]) {
          if (age >= threshold) queue(hospital, branch, `EMERGENCY_VACANCY_${milestone}`, 'SUPER_ADMIN', 'SUPER_ADMIN', `${recovery.id}:${milestone}`, `Emergency branch Admin vacancy (${milestone})`, '/super-admin/hospitals');
        }
        if (age >= 48 * HOUR)
          queue(hospital, branch, 'EMERGENCY_VACANCY_DAILY', 'SUPER_ADMIN', 'SUPER_ADMIN', `${recovery.id}:${dayBucket(now)}`, 'Emergency branch Admin vacancy remains unresolved', '/super-admin/hospitals');
      }
    }
  }
  if (!emitted.length) return { created: 0, notifications: [] };
  if (storage.getItem(hospitalOnboardingStorageKey()) !== before) throw new Error('Branch State Has Changed. Refresh before reconciling.');
  state.notifications = [...notifications, ...emitted];
  storage.setItem(hospitalOnboardingStorageKey(), JSON.stringify(state));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(eventName));
  return { created: emitted.length, notifications: emitted };
}
