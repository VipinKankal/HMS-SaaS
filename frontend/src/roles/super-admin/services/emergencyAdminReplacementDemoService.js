import { demoUuid } from '../../../utils/demo-uuid.js';
import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';

const EVENT = 'hms-super-admin-hospital-onboarding-change';
const WORKFLOW_KEY = 'hms-super-admin-branch-workflow-v1';
const text = (value) => typeof value === 'string' ? value.trim() : '';
const clone = (value) => JSON.parse(JSON.stringify(value));
const id = (prefix) => `${prefix}-${demoUuid()}`;
const iso = (now) => new Date(now).toISOString();
const same = (left, right) => JSON.stringify(left) === JSON.stringify(right);

function persist(state, storage, before) {
  if (before !== undefined && storage.getItem(hospitalOnboardingStorageKey()) !== before)
    throw new Error('The emergency recovery changed. Refresh and review before continuing.');
  storage.setItem(hospitalOnboardingStorageKey(), JSON.stringify(state));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(EVENT));
}

function ownerScope(context, branchId, storage) {
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((item) => item.id === context?.hospitalId);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  const workflow = JSON.parse(storage.getItem(WORKFLOW_KEY) || '{"requests":[]}');
  const request = workflow.requests?.find((item) => item.hospitalId === hospital?.id && item.organizationId === hospital?.organizationId && item.onboardingBranchId === branch?.draftId);
  if (!context?.authenticated || context.role !== 'HOSPITAL_OWNER' || !hospital || !branch ||
    context.organizationId !== hospital.organizationId || context.ownerId !== hospital.ownerReferenceId ||
    hospital.ownerAccount?.status !== 'ACTIVE' || request?.authorization?.status !== 'AUTHORIZED')
    throw new Error('An authenticated Hospital Owner with authority for this authorized branch is required.');
  return { state, hospital, branch };
}

function adminScope(context, hospitalId, storage) {
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((item) => item.id === hospitalId);
  if (!context?.authenticated || context.role !== 'SUPER_ADMIN' || !text(context.adminId) || !hospital ||
    context.organizationId !== hospital.organizationId)
    throw new Error('An authenticated SUPER_ADMIN for this organization is required.');
  return { state, hospital };
}

function notify(state, hospital, branch, incident, recovery, type, actor, now, detail, recipients) {
  const entry = { id: id('EMERGENCY-AUDIT'), type, actorId: actor, organizationId: hospital.organizationId,
    hospitalId: hospital.id, branchId: branch.branchId, incidentId: incident.id, recoveryId: recovery.id,
    at: iso(now), description: detail };
  incident.auditHistory.push(entry);
  recovery.auditHistory.push(entry);
  hospital.audit = [...(hospital.audit || []), entry];
  state.notifications = [...(state.notifications || []), ...recipients.map(([recipient, recipientId]) => ({
    id: `${entry.id}-${recipient}-${recipientId}`, eventType: type, title: detail,
    body: `${hospital.hospitalName} · ${branch.name}`, message: `${hospital.hospitalName} · ${branch.name}`,
    recipient, recipientId, organizationId: hospital.organizationId, hospitalId: hospital.id,
    branchId: branch.branchId, incidentId: incident.id, recoveryId: recovery.id, createdAt: entry.at,
    read: false, cleared: false, relatedPath: recipient === 'HOSPITAL_OWNER' ? '/hospital-owner/admins' : '/super-admin/hospitals',
  }))];
}

function find(state, hospitalId, branchId, recoveryId) {
  const hospital = state.hospitals.find((item) => item.id === hospitalId);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  const recovery = branch?.emergencyRecoveries?.find((item) => item.id === recoveryId);
  const incident = hospital?.emergencyIncidents?.find((item) => item.id === recovery?.incidentId);
  if (!hospital || !branch || !recovery || !incident) throw new Error('Emergency recovery was not found for this branch.');
  return { hospital, branch, recovery, incident };
}

function accounts(state) {
  return state.hospitals.flatMap((hospital) => (hospital.registeredBranches || []).flatMap((branch) => [
    branch.admin, ...(branch.adminHistory || []), branch.adminInvitation,
    ...(branch.replacements || []).flatMap((item) => [item.incomingAdmin, item.invitation]),
    ...(branch.emergencyRecoveries || []).flatMap((item) => [item.incomingAdmin, item.invitation]),
  ]));
}

export function emergencyEligibility(context, branchId, storage = localStorage) {
  try {
    const { hospital, branch } = ownerScope(context, branchId, storage);
    if (branch.admin?.status !== 'ACTIVE') return { eligible: false, reason: 'This branch has no ACTIVE Hospital Admin to revoke.' };
    if ((hospital.emergencyIncidents || []).some((item) => item.branchId === branchId && item.status !== 'CLOSED'))
      return { eligible: false, reason: 'This branch already has an unresolved emergency incident.' };
    return { eligible: true, reason: '' };
  } catch (error) { return { eligible: false, reason: error.message }; }
}

export function beginEmergencyRevocation(context, branchId, values, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const { state, hospital, branch } = ownerScope(context, branchId, storage);
  const eligibility = emergencyEligibility(context, branchId, storage);
  if (!eligibility.eligible) throw new Error(eligibility.reason);
  const reason = text(values.reason); const details = text(values.details);
  if (!values.confirmed || values.phrase !== 'REVOKE ACCESS' || !reason || details.length < 20 || details.length > 2000)
    throw new Error('Emergency reason, a 20–2000 character explanation, Owner confirmation and REVOKE ACCESS are required.');
  const incident = { id: id('INCIDENT'), hospitalId: hospital.id, organizationId: hospital.organizationId, branchId,
    outgoingAdminId: branch.admin.id, outgoingAdminSnapshot: clone(branch.admin), reason, details, initiatedBy: context.ownerId,
    revokedAt: iso(now), status: 'OPEN', investigationNotes: '', securityHold: { active: false }, closureReason: '',
    closedAt: null, auditHistory: [], version: 1 };
  const recovery = { id: id('EMERGENCY-RECOVERY'), incidentId: incident.id, hospitalId: hospital.id,
    organizationId: hospital.organizationId, branchId, outgoingAdminId: branch.admin.id, status: 'ADMIN_VACANT',
    invitation: null, incomingAdmin: null, incomingIdentity: null, activationAt: null,
    subscriptionSnapshot: clone(branch.subscription), planSnapshot: clone(branch.plan), auditHistory: [], version: 1 };
  (branch.replacements || []).filter((item) => !['HANDOVER_COMPLETED', 'CANCELLED', 'EXPIRED', 'SUSPENDED_BY_EMERGENCY'].includes(item.status)).forEach((item) => {
    item.status = 'SUSPENDED_BY_EMERGENCY'; item.suspendedAt = iso(now); item.suspendedByIncidentId = incident.id;
    if (item.invitation?.status === 'PENDING') item.invitation.status = 'SUSPENDED_BY_EMERGENCY';
    if (item.incomingAdmin) item.incomingAdmin.branchEligibility = 'REMOVED';
    item.auditHistory = [...(item.auditHistory || []), { id: id('REPL-EVENT'), type: 'SUSPENDED_BY_EMERGENCY', actorId: context.ownerId, at: iso(now), incidentId: incident.id, description: 'Normal replacement suspended by emergency revocation.' }];
  });
  branch.adminHistory = [...(branch.adminHistory || []), { ...branch.admin, status: 'EMERGENCY_REVOKED', revokedAt: iso(now), incidentId: incident.id }];
  branch.admin = null;
  branch.adminStatus = 'ADMIN_VACANT_EMERGENCY';
  branch.emergencyRecoveries = [...(branch.emergencyRecoveries || []), recovery];
  hospital.emergencyIncidents = [...(hospital.emergencyIncidents || []), incident];
  notify(state, hospital, branch, incident, recovery, 'EMERGENCY_ADMIN_REVOKED', context.ownerId, now,
    'Emergency Admin access revoked; branch Admin vacancy created.', [['HOSPITAL_OWNER', context.ownerId], ['SUPER_ADMIN', 'SUPER_ADMIN'], ['HOSPITAL_ADMIN', incident.outgoingAdminId]]);
  persist(state, storage, before);
  return recovery;
}

export function getEmergencyRecovery(location, storage = localStorage) {
  const state = readHospitalOnboarding(storage);
  const result = find(state, location?.hospitalId, location?.branchId, location?.recoveryId);
  if (result.hospital.organizationId !== location.organizationId || result.recovery.invitation?.id !== location.invitationId && location.invitationId)
    throw new Error('This emergency recovery invitation is invalid or unavailable.');
  return result;
}

export function inviteEmergencyReplacement(context, branchId, recoveryId, values, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  ownerScope(context, branchId, storage);
  const state = readHospitalOnboarding(storage); const { hospital, branch, recovery, incident } = find(state, context.hospitalId, branchId, recoveryId);
  const name = text(values.name); const email = text(values.email).toLowerCase(); const mobile = text(values.mobile);
  if (recovery.status !== 'ADMIN_VACANT' || !values.confirmed || name.length < 2 || !/^\S+@\S+\.\S+$/.test(email))
    throw new Error('Complete incoming Admin name, valid email and Owner confirmation.');
  if (accounts(state).some((item) => item?.email?.toLowerCase() === email)) throw new Error('This email conflicts with an existing Admin account, assignment or invitation.');
  const incomingAdminId = id('ADMIN'); const invitationId = id('EMERGENCY-INV');
  recovery.incomingIdentity = { id: incomingAdminId, name, email, mobile };
  recovery.incomingAdminId = incomingAdminId;
  recovery.invitation = { id: invitationId, recoveryId, hospitalId: hospital.id, organizationId: hospital.organizationId, branchId,
    incomingAdminId, name, email, mobile, status: 'PENDING', issuedAt: iso(now), expiresAt: iso(now + 7 * 86400000) };
  recovery.status = 'INVITATION_PENDING'; recovery.version += 1;
  notify(state, hospital, branch, incident, recovery, 'EMERGENCY_REPLACEMENT_INVITED', context.ownerId, now,
    'Emergency replacement Admin invited.', [['HOSPITAL_OWNER', context.ownerId], ['HOSPITAL_ADMIN', incomingAdminId], ['SUPER_ADMIN', 'SUPER_ADMIN']]);
  persist(state, storage, before); return recovery;
}

export function acceptEmergencyReplacementInvitation(location, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  getEmergencyRecovery(location, storage);
  const state = readHospitalOnboarding(storage); const { hospital, branch, recovery, incident } = find(state, location.hospitalId, location.branchId, location.recoveryId);
  if (recovery.status !== 'INVITATION_PENDING' || recovery.invitation?.status !== 'PENDING' || Date.parse(recovery.invitation.expiresAt) <= now)
    throw new Error('This emergency invitation is expired, revoked, already accepted or unavailable.');
  recovery.invitation.status = 'ACCEPTED'; recovery.invitation.acceptedAt = iso(now);
  recovery.incomingAdmin = { ...recovery.incomingIdentity, status: 'READY', branchEligibility: 'PENDING', firstLoginAt: null };
  recovery.status = 'READY_FOR_ACTIVATION'; recovery.readyAt = iso(now); recovery.version += 1;
  notify(state, hospital, branch, incident, recovery, 'EMERGENCY_INCOMING_ADMIN_READY', recovery.incomingAdminId, now,
    'Emergency replacement Admin account is ready for Owner activation.', [['HOSPITAL_OWNER', hospital.ownerReferenceId], ['HOSPITAL_ADMIN', recovery.incomingAdminId], ['SUPER_ADMIN', 'SUPER_ADMIN']]);
  persist(state, storage, before); return recovery;
}

export function activateEmergencyReplacement(context, branchId, recoveryId, values, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  ownerScope(context, branchId, storage);
  const state = readHospitalOnboarding(storage); const { hospital, branch, recovery, incident } = find(state, context.hospitalId, branchId, recoveryId);
  if (!values.confirmed || values.phrase !== 'ACTIVATE') throw new Error('Owner confirmation and the exact phrase ACTIVATE are required.');
  if (recovery.status === 'ADMIN_ACTIVE') return recovery;
  if (recovery.status !== 'READY_FOR_ACTIVATION' || recovery.incomingAdmin?.status !== 'READY' || branch.admin)
    throw new Error('This emergency replacement is not ready for activation.');
  if (incident.securityHold?.active) throw new Error(`Activation is blocked by SUPER_ADMIN security hold: ${incident.securityHold.reason}`);
  if (!same(branch.subscription, recovery.subscriptionSnapshot) || !same(branch.plan, recovery.planSnapshot))
    throw new Error('Subscription information changed. No activation was made.');
  if (state.hospitals.some((item) => item.registeredBranches?.some((candidate) => candidate.branchId !== branchId && candidate.admin?.id === recovery.incomingAdminId)))
    throw new Error('Incoming Admin has a conflicting active branch assignment.');
  branch.admin = { ...recovery.incomingAdmin, status: 'ACTIVE', branchEligibility: 'ACTIVE', assignmentActivatedAt: iso(now) };
  branch.adminStatus = 'ACTIVE'; recovery.incomingAdmin = { ...branch.admin }; recovery.status = 'ADMIN_ACTIVE'; recovery.activationAt = iso(now); recovery.version += 1;
  notify(state, hospital, branch, incident, recovery, 'EMERGENCY_REPLACEMENT_ACTIVATED', context.ownerId, now,
    'Emergency replacement Admin activated.', [['HOSPITAL_OWNER', context.ownerId], ['HOSPITAL_ADMIN', recovery.incomingAdminId], ['SUPER_ADMIN', 'SUPER_ADMIN']]);
  persist(state, storage, before); return recovery;
}

export function updateEmergencyIncident(context, hospitalId, incidentId, action, values, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey()); const { state, hospital } = adminScope(context, hospitalId, storage);
  const incident = hospital.emergencyIncidents?.find((item) => item.id === incidentId); const branch = hospital.registeredBranches?.find((item) => item.branchId === incident?.branchId);
  const recovery = branch?.emergencyRecoveries?.find((item) => item.incidentId === incidentId);
  if (!incident || !branch || !recovery) throw new Error('Security incident was not found.');
  const reason = text(values.reason); if (!values.confirmed || !reason) throw new Error('A reason and SUPER_ADMIN confirmation are required.');
  if (action === 'UNDER_REVIEW') { incident.status = 'UNDER_REVIEW'; incident.investigationNotes = reason; }
  else if (action === 'REMEDIATION_REQUIRED') { incident.status = 'REMEDIATION_REQUIRED'; incident.investigationNotes = reason; }
  else if (action === 'APPLY_HOLD') { incident.securityHold = { active: true, reason, actor: context.adminId, at: iso(now) }; }
  else if (action === 'RELEASE_HOLD') { if (!incident.securityHold?.active) throw new Error('No active security hold exists.'); incident.securityHold = { active: false, releasedReason: reason, releasedBy: context.adminId, releasedAt: iso(now) }; }
  else if (action === 'READY_FOR_CLOSURE') { incident.status = 'READY_FOR_CLOSURE'; incident.investigationNotes = reason; }
  else if (action === 'CLOSE') {
    if (incident.securityHold?.active || !branch.adminHistory?.some((item) => item.id === incident.outgoingAdminId && item.status === 'EMERGENCY_REVOKED'))
      throw new Error('Incident closure requires verified revocation and no active security hold.');
    incident.status = 'CLOSED'; incident.closureReason = reason; incident.closedAt = iso(now);
  } else throw new Error('Unsupported security incident action.');
  incident.version += 1;
  notify(state, hospital, branch, incident, recovery, `INCIDENT_${action}`, context.adminId, now,
    action === 'CLOSE' && recovery.status !== 'ADMIN_ACTIVE' ? 'Security Incident CLOSED – Admin Recovery OPEN' : `Security incident ${action.replaceAll('_', ' ').toLowerCase()}.`,
    [['HOSPITAL_OWNER', hospital.ownerReferenceId], ['SUPER_ADMIN', context.adminId]]);
  persist(state, storage, before); return incident;
}
