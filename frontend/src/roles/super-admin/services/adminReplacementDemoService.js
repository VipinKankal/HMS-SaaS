import { demoUuid } from '../../../utils/demo-uuid.js';
import { readHospitalOnboarding, hospitalOnboardingStorageKey } from './hospitalOnboardingDemoService.js';

const EVENT = 'hms-super-admin-hospital-onboarding-change';
const WORKFLOW_KEY = 'hms-super-admin-branch-workflow-v1';
const terminal = new Set(['HANDOVER_COMPLETED', 'CANCELLED', 'DECLINED', 'EXPIRED', 'SUSPENDED_BY_EMERGENCY']);
const pending = new Set(['REPLACEMENT_REQUESTED', 'INVITATION_PENDING', 'READY_FOR_HANDOVER']);
const uniqueId = (prefix) => `${prefix}-${demoUuid()}`;
const text = (value) => typeof value === 'string' ? value.trim() : '';
const clone = (value) => JSON.parse(JSON.stringify(value));
const same = (left, right) => JSON.stringify(left) === JSON.stringify(right);
const fenceKey = (replacementId) => `${hospitalOnboardingStorageKey()}:recovery:${replacementId}`;
const atTime = (now) => new Date(now).toISOString();

function scope(context, branchId, storage) {
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((item) => item.id === context?.hospitalId);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  if (!context?.authenticated || context.role !== 'HOSPITAL_OWNER' || !hospital ||
      hospital.organizationId !== context.organizationId || hospital.ownerReferenceId !== context.ownerId ||
      hospital.ownerAccount?.status !== 'ACTIVE' || !branch)
    throw new Error('An authenticated Hospital Owner with authority for this organization and branch is required.');
  const workflow = JSON.parse(storage.getItem(WORKFLOW_KEY) || '{"requests":[]}');
  const request = workflow.requests?.find((item) => item.hospitalId === hospital.id &&
    item.organizationId === hospital.organizationId && item.onboardingBranchId === branch.draftId);
  if (request?.authorization?.status !== 'AUTHORIZED') throw new Error('This branch is not authorized for Admin replacement.');
  return { state, hospital, branch };
}

function event(state, hospital, branch, replacement, type, actor, now, detail = '') {
  const entry = {
    id: uniqueId('REPL-EVENT'), type, actor, actorId: actor,
    organizationId: hospital.organizationId, hospitalId: hospital.id, branchId: branch.branchId,
    replacementId: replacement.id, at: atTime(now), description: detail || type.replaceAll('_', ' '),
  };
  replacement.auditHistory.push(entry);
  hospital.audit = [...(hospital.audit || []), entry];
  const recipients = [
    ['HOSPITAL_OWNER', hospital.ownerReferenceId],
    ['HOSPITAL_ADMIN', replacement.outgoingAdminId],
    ['HOSPITAL_ADMIN', replacement.incomingAdminId],
  ];
  state.notifications = [...(state.notifications || []), ...recipients.map(([recipient, recipientId]) => ({
    id: `${entry.id}-${recipientId}`, eventType: type, title: entry.description,
    body: `${hospital.hospitalName} · ${branch.name}${detail ? `: ${detail}` : ''}`,
    message: `${hospital.hospitalName} · ${branch.name}`, recipient, recipientId,
    organizationId: hospital.organizationId, hospitalId: hospital.id, branchId: branch.branchId,
    replacementId: replacement.id, createdAt: entry.at, read: false, cleared: false,
    relatedPath: recipient === 'HOSPITAL_OWNER' ? '/hospital-owner/admins' : '/hospital-admin',
  }))];
}

function write(state, storage, before) {
  if (before !== undefined && storage.getItem(hospitalOnboardingStorageKey()) !== before)
    throw new Error('The canonical state changed. Refresh and review before confirming again.');
  storage.setItem(hospitalOnboardingStorageKey(), JSON.stringify(state));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(EVENT));
}

function findReplacement(branch, replacementId, storage) {
  const replacement = branch.replacements?.find((item) => item.id === replacementId);
  if (!replacement) throw new Error('Replacement request was not found for this branch.');
  if (storage.getItem(fenceKey(replacementId)))
    throw new Error('RECOVERY_REQUIRED: The last commit outcome could not be verified. Escalate for manual reconciliation.');
  return replacement;
}

function validateOriginal(branch, replacement) {
  if (replacement.branchId !== branch.branchId || replacement.outgoingAdminSnapshot?.id !== replacement.outgoingAdminId)
    throw new Error('Replacement assignment identity is inconsistent. Manual review is required.');
  if (branch.admin?.status !== 'ACTIVE' || branch.admin.id !== replacement.outgoingAdminId)
    throw new Error('The outgoing ACTIVE Admin assignment changed. Manual review is required.');
  if (!same(branch.subscription, replacement.subscriptionSnapshot) || !same(branch.plan, replacement.branchPlanSnapshot))
    throw new Error('Subscription information changed. Refresh and review the request; no subscription fields were modified.');
  if ((branch.replacements || []).some((item) => item.id !== replacement.id && !terminal.has(item.status)))
    throw new Error('Another unresolved replacement conflicts with this handover.');
}

function validateVersion(replacement, version) {
  if (version !== replacement.version) throw new Error('This replacement changed. Refresh and review its current version.');
}

export function replacementEligibility(context, branchId, storage = localStorage) {
  try {
    const { branch } = scope(context, branchId, storage);
    if (branch.admin?.status !== 'ACTIVE') return { eligible: false, reason: 'An ACTIVE Hospital Admin is required.' };
    if ((branch.replacements || []).some((item) => !terminal.has(item.status) || storage.getItem(fenceKey(item.id))))
      return { eligible: false, reason: 'Resolve the existing replacement before starting another.' };
    if (!branch.subscription?.id || branch.subscription.status !== 'ACTIVE' || !branch.subscription.startedAt)
      return { eligible: false, reason: 'The existing branch subscription must already be active.' };
    return { eligible: true, reason: '' };
  } catch (error) { return { eligible: false, reason: error.message }; }
}

export function startAdminReplacement(context, branchId, values, storage = localStorage, now = Date.now()) {
  scope(context, branchId, storage);
  // Expiry frees an unused invitation; it never modifies the current Admin assignment.
  expireAdminReplacements(storage, now);
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const { state, hospital, branch } = scope(context, branchId, storage);
  const eligibility = replacementEligibility(context, branchId, storage);
  if (!eligibility.eligible) throw new Error(eligibility.reason);
  const name = text(values.name);
  const email = text(values.email).toLowerCase();
  const reason = text(values.reason);
  const reasonDetails = text(values.reasonDetails);
  const mobile = text(values.mobile);
  if (!values.confirmed || !reason || name.length < 2 || name.length > 100 || reasonDetails.length < 10 || reasonDetails.length > 1000 || !/^\S+@\S+\.\S+$/.test(email))
    throw new Error('Complete the replacement reason, details (10–1000 characters), Admin name (2–100 characters), valid email and Owner confirmation.');
  if (mobile && !/^\+?[\d ()-]{7,30}$/.test(mobile)) throw new Error('Enter a valid incoming Admin mobile number.');
  const accounts = state.hospitals.flatMap((item) => (item.registeredBranches || []).flatMap((candidate) => [
    candidate.admin, candidate.adminInvitation,
    ...(candidate.adminHistory || []),
    ...(candidate.replacements || []).flatMap((replacement) => [replacement.incomingAdmin, replacement.invitation]),
  ]));
  if (accounts.some((account) => account?.email?.toLowerCase() === email))
    throw new Error('This email conflicts with an existing Admin account, assignment or invitation.');
  const incomingAdminId = uniqueId('ADMIN');
  const replacementId = uniqueId('REPLACEMENT');
  const invitationId = uniqueId('ADMIN-REPL-INV');
  const replacement = {
    id: replacementId, replacementId, hospitalId: hospital.id, organizationId: hospital.organizationId,
    branchId, outgoingAdminId: branch.admin.id, incomingAdminId, invitationId,
    replacementType: 'NORMAL', status: 'REPLACEMENT_REQUESTED', reason, reasonDetails,
    requestedByOwnerId: context.ownerId, requestedAt: atTime(now), readyForHandoverAt: null,
    completedAt: null, cancelledAt: null, cancelledBy: null, cancellationReason: '',
    invitation: { id: invitationId, replacementId, organizationId: hospital.organizationId, hospitalId: hospital.id,
      branchId, incomingAdminId, name, email, mobile, status: 'PENDING', issuedAt: atTime(now), expiresAt: atTime(now + 7 * 86400000) },
    incomingAdmin: null, incomingIdentity: { id: incomingAdminId, name, email, mobile },
    outgoingAdminSnapshot: clone(branch.admin), subscriptionSnapshot: clone(branch.subscription),
    branchPlanSnapshot: branch.plan || '', attemptHistory: [], auditHistory: [], version: 1,
  };
  // Bind legacy accepted invitation links to the outgoing identity before an assignment can switch.
  if (branch.adminInvitation?.status === 'ACCEPTED' && !branch.adminInvitation.adminId &&
      branch.adminInvitation.email?.toLowerCase() === branch.admin.email?.toLowerCase())
    branch.adminInvitation = { ...branch.adminInvitation, adminId: branch.admin.id };
  branch.replacements = [...(branch.replacements || []), replacement];
  event(state, hospital, branch, replacement, 'NORMAL_REPLACEMENT_REQUESTED', context.ownerId, now, 'Normal replacement requested');
  replacement.status = 'INVITATION_PENDING';
  event(state, hospital, branch, replacement, 'INCOMING_ADMIN_INVITED', context.ownerId, now, 'Incoming Admin invited');
  write(state, storage, before);
  return replacement;
}

export function getAdminReplacement(location, storage = localStorage) {
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((item) => item.id === location?.hospitalId && item.organizationId === location.organizationId);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === location.branchId);
  const replacement = branch?.replacements?.find((item) => item.id === location.replacementId);
  if (!replacement || replacement.hospitalId !== hospital.id || replacement.organizationId !== hospital.organizationId || replacement.branchId !== branch.branchId ||
      replacement.invitation.id !== location.invitationId || replacement.invitation.incomingAdminId !== replacement.incomingAdminId ||
      replacement.invitation.replacementId !== replacement.id || replacement.invitation.hospitalId !== hospital.id ||
      replacement.invitation.organizationId !== hospital.organizationId || replacement.invitation.branchId !== branch.branchId ||
      replacement.invitation.email !== replacement.incomingIdentity.email)
    throw new Error('This replacement invitation is invalid or unavailable.');
  if (storage.getItem(fenceKey(replacement.id))) return { ...replacement, status: 'RECOVERY_REQUIRED' };
  return replacement;
}

export function acceptAdminReplacementInvitation(location, storage = localStorage, now = Date.now()) {
  expireAdminReplacements(storage, now);
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const replacementLookup = getAdminReplacement(location, storage);
  if (replacementLookup.status !== 'INVITATION_PENDING' || replacementLookup.invitation.status !== 'PENDING' || Date.parse(replacementLookup.invitation.expiresAt) <= now)
    throw new Error('This replacement invitation is expired, revoked, already accepted or unavailable.');
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((item) => item.id === location.hospitalId);
  const branch = hospital.registeredBranches.find((item) => item.branchId === location.branchId);
  const replacement = findReplacement(branch, location.replacementId, storage);
  validateOriginal(branch, replacement);
  if (state.hospitals.some((item) => item.registeredBranches?.some((candidate) => candidate.admin?.id === replacement.incomingAdminId)))
    throw new Error('Incoming Admin already has a conflicting active assignment.');
  replacement.invitation.status = 'ACCEPTED';
  replacement.invitation.acceptedAt = atTime(now);
  replacement.incomingAdmin = { ...replacement.incomingIdentity, status: 'READY', firstLoginAt: null, branchEligibility: 'PENDING' };
  replacement.status = 'READY_FOR_HANDOVER';
  replacement.readyForHandoverAt = atTime(now);
  replacement.version += 1;
  event(state, hospital, branch, replacement, 'REPLACEMENT_INVITATION_ACCEPTED', replacement.incomingAdminId, now, 'Invitation accepted');
  event(state, hospital, branch, replacement, 'INCOMING_ADMIN_READY', replacement.incomingAdminId, now, 'Incoming Admin ready for handover');
  write(state, storage, before);
  return replacement;
}

function controlledFailure(mode) {
  if (!mode) return;
  const allowed = import.meta.env?.MODE === 'test' || (typeof process !== 'undefined' && process.env.NODE_ENV === 'test');
  if (!allowed || !['precommit', 'uncertain'].includes(mode)) throw new Error('Failure injection is restricted to test environments.');
}

export function completeAdminHandover(context, branchId, replacementId, values, storage = localStorage, options = {}) {
  const now = options.now ?? Date.now();
  controlledFailure(options.failureMode);
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const { state, hospital, branch } = scope(context, branchId, storage);
  const replacement = findReplacement(branch, replacementId, storage);
  const previousAttempt = replacement.attemptHistory.find((attempt) => attempt.id === values.attemptId);
  if (previousAttempt?.status === 'COMPLETED' && replacement.status === 'HANDOVER_COMPLETED') return replacement;
  if (previousAttempt) throw new Error('This handover attempt was already processed. Review and confirm a fresh attempt.');
  validateVersion(replacement, values.expectedVersion);
  const retry = replacement.attemptHistory.some((attempt) => attempt.status === 'FAILED');
  if (!values.confirmed || values.phrase !== (retry ? 'RETRY' : 'CONFIRM') || !text(values.attemptId))
    throw new Error(`Owner confirmation and the exact phrase ${retry ? 'RETRY' : 'CONFIRM'} are required.`);
  if (replacement.status !== 'READY_FOR_HANDOVER' || replacement.incomingAdmin?.status !== 'READY' || replacement.incomingAdmin.branchEligibility !== 'PENDING')
    throw new Error('This replacement is not ready for handover.');
  if (replacement.incomingAdmin.id !== replacement.incomingAdminId || replacement.incomingAdmin.email !== replacement.incomingIdentity.email ||
      replacement.invitation.status !== 'ACCEPTED' || replacement.invitation.incomingAdminId !== replacement.incomingAdminId)
    throw new Error('Incoming Admin identity and accepted invitation are inconsistent. Manual review is required.');
  validateOriginal(branch, replacement);
  if (state.hospitals.some((item) => item.registeredBranches?.some((candidate) => candidate.admin?.id === replacement.incomingAdminId)))
    throw new Error('Incoming Admin has a conflicting active branch assignment.');
  const attempt = { id: values.attemptId, at: atTime(now), actorId: context.ownerId, status: 'IN_PROGRESS', isRetry: retry };
  replacement.attemptHistory.push(attempt);
  replacement.version += 1;
  if (options.failureMode === 'precommit') {
    attempt.status = 'FAILED';
    attempt.failureReason = 'Controlled pre-commit test failure. Original assignment was preserved.';
    attempt.rollbackVerified = true;
    replacement.status = 'READY_FOR_HANDOVER';
    event(state, hospital, branch, replacement, 'HANDOVER_FAILED', context.ownerId, now, 'Handover failed before commit');
    event(state, hospital, branch, replacement, 'MANUAL_RETRY_AVAILABLE', context.ownerId, now, 'Manual retry available');
    write(state, storage, before);
    const verified = getAdminReplacement({ hospitalId: hospital.id, organizationId: hospital.organizationId, branchId, replacementId, invitationId: replacement.invitationId }, storage);
    validateOriginal(scope(context, branchId, storage).branch, verified);
    if (verified.attemptHistory.at(-1)?.id !== attempt.id) throw new Error('RECOVERY_REQUIRED: Rollback verification failed.');
    return verified;
  }
  if (options.failureMode === 'uncertain') {
    replacement.status = 'RECOVERY_REQUIRED';
    attempt.status = 'UNKNOWN';
    attempt.failureReason = 'Controlled unresolved commit outcome. Manual reconciliation is required.';
    event(state, hospital, branch, replacement, 'RECOVERY_REQUIRED', context.ownerId, now, 'Recovery required; escalate for manual reconciliation');
    write(state, storage, before);
    return replacement;
  }
  replacement.status = 'HANDOVER_IN_PROGRESS';
  branch.adminHistory = [...(branch.adminHistory || []), { ...branch.admin, status: 'REVOKED', revokedAt: atTime(now), replacementId }];
  branch.admin = { ...replacement.incomingAdmin, status: 'ACTIVE', branchEligibility: 'ACTIVE', assignmentActivatedAt: atTime(now) };
  replacement.incomingAdmin = { ...branch.admin };
  replacement.status = 'HANDOVER_COMPLETED';
  replacement.completedAt = atTime(now);
  attempt.status = 'COMPLETED';
  event(state, hospital, branch, replacement, 'HANDOVER_COMPLETED', context.ownerId, now, 'Handover completed');
  try {
    write(state, storage, before);
  } catch (failure) {
    // A storage implementation can throw after accepting a write; never roll back a confirmed commit.
    let saved;
    let savedRaw;
    try { savedRaw = storage.getItem(hospitalOnboardingStorageKey()); saved = readHospitalOnboarding(storage); } catch { saved = null; }
    const savedBranch = saved?.hospitals.find((item) => item.id === hospital.id)?.registeredBranches?.find((item) => item.branchId === branchId);
    const savedReplacement = savedBranch?.replacements?.find((item) => item.id === replacementId);
    if (savedReplacement?.status === 'HANDOVER_COMPLETED' && savedReplacement.attemptHistory.some((item) => item.id === attempt.id && item.status === 'COMPLETED') && savedBranch.admin?.id === replacement.incomingAdminId)
      return savedReplacement;
    if (savedBranch?.admin?.id === replacement.outgoingAdminId && same(savedBranch.subscription, replacement.subscriptionSnapshot) && savedReplacement?.status === 'READY_FOR_HANDOVER') {
      const failedAttempt = { ...attempt, status: 'FAILED', failureReason: failure.message, rollbackVerified: true };
      savedReplacement.attemptHistory.push(failedAttempt);
      savedReplacement.version += 1;
      const savedHospital = saved.hospitals.find((item) => item.id === hospital.id);
      event(saved, savedHospital, savedBranch, savedReplacement, 'HANDOVER_FAILED', context.ownerId, now, 'Handover failed before commit');
      event(saved, savedHospital, savedBranch, savedReplacement, 'MANUAL_RETRY_AVAILABLE', context.ownerId, now, 'Manual retry available');
      write(saved, storage, savedRaw);
      return savedReplacement;
    }
    try { storage.setItem(fenceKey(replacementId), JSON.stringify({ replacementId, attemptId: attempt.id, at: atTime(now) })); } catch { /* Storage failure must still fail closed for the current operation. */ }
    throw new Error('RECOVERY_REQUIRED: Commit outcome could not be verified. Do not retry or cancel; escalate for manual reconciliation.');
  }
  let checked;
  try {
    checked = readHospitalOnboarding(storage).hospitals.find((item) => item.id === hospital.id)?.registeredBranches?.find((item) => item.branchId === branchId);
  } catch {
    storage.setItem(fenceKey(replacementId), JSON.stringify({ replacementId, attemptId: attempt.id, at: atTime(now) }));
    throw new Error('RECOVERY_REQUIRED: Post-commit verification is unavailable. Escalate for manual reconciliation.');
  }
  if (checked?.admin?.id !== replacement.incomingAdminId || !same(checked.subscription, replacement.subscriptionSnapshot)) {
    storage.setItem(fenceKey(replacementId), JSON.stringify({ replacementId, attemptId: attempt.id, at: atTime(now) }));
    throw new Error('RECOVERY_REQUIRED: Post-commit verification failed. Manual reconciliation is required.');
  }
  return replacement;
}

export function cancelAdminReplacement(context, branchId, replacementId, values, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const { state, hospital, branch } = scope(context, branchId, storage);
  const replacement = findReplacement(branch, replacementId, storage);
  validateVersion(replacement, values.expectedVersion);
  if (!pending.has(replacement.status)) throw new Error('Only a pending replacement with a known handover outcome can be cancelled.');
  if (!values.confirmed || values.phrase !== 'CANCEL' || !text(values.reason) || text(values.details).length < 10 || text(values.details).length > 1000)
    throw new Error('Enter a cancellation reason, details (10–1000 characters), confirmation and CANCEL.');
  validateOriginal(branch, replacement);
  replacement.status = 'CANCELLED';
  replacement.cancelledAt = atTime(now);
  replacement.cancelledBy = context.ownerId;
  replacement.cancellationReason = text(values.reason);
  replacement.cancellationDetails = text(values.details);
  replacement.invitation.status = 'REVOKED';
  if (replacement.incomingAdmin) replacement.incomingAdmin.branchEligibility = 'REMOVED';
  replacement.version += 1;
  event(state, hospital, branch, replacement, 'REPLACEMENT_CANCELLED', context.ownerId, now, 'Replacement cancelled');
  write(state, storage, before);
  return replacement;
}

// Local-demo invitation controls. They preserve the outgoing assignment and use
// the same auditable state as the normal replacement lifecycle.
export function declineAdminReplacementInvitation(context, branchId, replacementId, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const { state, hospital, branch } = scope(context, branchId, storage);
  const replacement = findReplacement(branch, replacementId, storage);
  if (replacement.status !== 'INVITATION_PENDING' || replacement.invitation?.status !== 'PENDING')
    throw new Error('Only a pending replacement invitation can be declined.');
  validateOriginal(branch, replacement);
  replacement.status = 'DECLINED';
  replacement.invitation.status = 'DECLINED';
  replacement.declinedAt = atTime(now);
  replacement.version += 1;
  event(state, hospital, branch, replacement, 'REPLACEMENT_INVITATION_DECLINED', replacement.incomingAdminId, now, 'Incoming Admin declined invitation');
  write(state, storage, before);
  return replacement;
}

export function resendAdminReplacementInvitation(context, branchId, replacementId, storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const { state, hospital, branch } = scope(context, branchId, storage);
  const replacement = findReplacement(branch, replacementId, storage);
  if (!['EXPIRED', 'DECLINED'].includes(replacement.status))
    throw new Error('Only an expired or declined invitation can be resent.');
  validateOriginal(branch, replacement);
  replacement.status = 'INVITATION_PENDING';
  replacement.invitation.status = 'PENDING';
  replacement.invitation.issuedAt = atTime(now);
  replacement.invitation.expiresAt = atTime(now + 7 * 86400000);
  replacement.resendCount = (replacement.resendCount || 0) + 1;
  replacement.version += 1;
  event(state, hospital, branch, replacement, 'REPLACEMENT_INVITATION_RESENT', context.ownerId, now, 'Incoming Admin invitation resent');
  write(state, storage, before);
  return replacement;
}

export function expireAdminReplacements(storage = localStorage, now = Date.now()) {
  const before = storage.getItem(hospitalOnboardingStorageKey());
  const state = readHospitalOnboarding(storage);
  let changed = false;
  state.hospitals.forEach((hospital) => (hospital.registeredBranches || []).forEach((branch) => (branch.replacements || []).forEach((replacement) => {
    if (replacement.status !== 'INVITATION_PENDING' || replacement.invitation.status !== 'PENDING' || Date.parse(replacement.invitation.expiresAt) > now || storage.getItem(fenceKey(replacement.id))) return;
    replacement.status = 'EXPIRED';
    replacement.invitation.status = 'EXPIRED';
    replacement.expiredAt = atTime(now);
    replacement.version += 1;
    event(state, hospital, branch, replacement, 'REPLACEMENT_INVITATION_EXPIRED', 'SYSTEM', now, 'Invitation expired');
    changed = true;
  })));
  if (changed) write(state, storage, before);
  return state;
}

export function assertOnboardingAdminAccess(session, storage = localStorage) {
  if (session?.authenticated !== true || session.role !== 'HOSPITAL_ADMIN') throw new Error('Hospital Admin branch access denied.');
  const state = readHospitalOnboarding(storage);
  const hospital = state.hospitals.find((item) => item.id === session.hospitalId && item.organizationId === session.organizationId);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === session.branchId);
  if (!branch || branch.admin?.id !== session.adminId || branch.admin?.status !== 'ACTIVE')
    throw new Error('Hospital Admin branch access denied. Owner handover is required or this assignment has been revoked.');
  return branch;
}
