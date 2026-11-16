const STORAGE_KEY = 'hms-super-admin-hospital-onboarding:v1';
const EVENT_NAME = 'hms-super-admin-hospital-onboarding-change';
import { demoUuid } from '../../../utils/demo-uuid.js';
import { registerOnboardingBranchRequests } from '../demo/branch-workflow/branchDemoService.js';

const BRANCH_WORKFLOW_KEY = 'hms-super-admin-branch-workflow-v1';

const emptyDraft = () => ({
  activeStep: 0,
  structure: 'single',
  mainBranch: {},
  additionalBranches: [],
  selectedPlan: '',
  ownerEmail: '',
  preferredAdminEmails: {},
  updatedAt: null,
});

const id = (prefix) => `${prefix}-${demoUuid()}`;
const normalize = (value = '') => value.trim();
const normalizeEmail = (value = '') => normalize(value).toLowerCase();

export function hospitalOnboardingStorageKey() {
  return STORAGE_KEY;
}

export function readHospitalOnboarding(storage = localStorage) {
  const raw = storage.getItem(STORAGE_KEY);
  if (!raw) return { version: 1, hospitals: [] };
  try {
    const data = JSON.parse(raw);
    if (data?.version !== 1 || !Array.isArray(data.hospitals)) throw new Error();
    return data;
  } catch {
    throw new Error('Saved hospital onboarding data is invalid. Existing data was preserved.');
  }
}

function persist(data, storage = localStorage) {
  storage.setItem(STORAGE_KEY, JSON.stringify(data));
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(EVENT_NAME));
  return data;
}

export function createHospitalRegistration(values, storage = localStorage) {
  const hospitalName = normalize(values.hospitalName);
  const officialEmail = normalizeEmail(values.officialEmail);
  const ownerEmail = normalizeEmail(values.ownerEmail);
  if (!hospitalName || !values.hospitalType || !officialEmail || !values.contactNumber || !values.address || !values.city || !values.state || !/^\d{6}$/.test(values.pinCode || '') || !normalize(values.ownerName) || !ownerEmail)
    throw new Error('Complete all required registration fields with a valid PIN code.');
  if (!/^\S+@\S+\.\S+$/.test(officialEmail) || !/^\S+@\S+\.\S+$/.test(ownerEmail))
    throw new Error('Enter valid official and Owner email addresses.');
  if ((values.contactNumber || '').replace(/\D/g, '').length < 10)
    throw new Error('Enter a valid contact number.');
  const current = readHospitalOnboarding(storage);
  if (current.hospitals.some((item) => item.officialEmail === officialEmail || (item.hospitalCode && normalize(item.hospitalCode).toLowerCase() === normalize(values.hospitalCode).toLowerCase())))
    throw new Error('A hospital with this official email or hospital code is already registered.');
  const at = new Date().toISOString();
  const hospital = {
    id: id('HOSP'), organizationId: id('ORG'), ownerReferenceId: id('OWNER'),
    hospitalName, hospitalCode: normalize(values.hospitalCode), hospitalType: values.hospitalType,
    establishedYear: normalize(values.establishedYear), gstin: normalize(values.gstin), licenseNumber: normalize(values.licenseNumber),
    officialEmail, contactNumber: normalize(values.contactNumber), website: normalize(values.website),
    address: normalize(values.address), city: normalize(values.city), state: normalize(values.state), pinCode: normalize(values.pinCode), country: normalize(values.country) || 'India',
    ownerName: normalize(values.ownerName), ownerEmail, ownerMobile: normalize(values.ownerMobile), notes: normalize(values.notes),
    registrationStatus: 'REGISTERED', setupStatus: 'SETUP_PENDING', ownerInvitationStatus: 'NOT_SENT',
    createdAt: at, updatedAt: at, setupDraft: emptyDraft(),
  };
  return persist({ ...current, hospitals: [...current.hospitals, hospital] }, storage).hospitals.find((item) => item.id === hospital.id);
}

export function getOnboardedHospital(hospitalId, storage = localStorage) {
  return readHospitalOnboarding(storage).hospitals.find((item) => item.id === hospitalId) || null;
}

export function saveHospitalSetupDraft(hospitalId, draft, storage = localStorage) {
  const current = readHospitalOnboarding(storage);
  const hospital = current.hospitals.find((item) => item.id === hospitalId);
  if (!hospital) throw new Error('Hospital setup record was not found.');
  const draftBranches = [draft.mainBranch, ...(draft.additionalBranches || [])];
  const codes = draftBranches.map((item) => normalize(item.code).toLowerCase()).filter(Boolean);
  if (codes.length !== new Set(codes).size) throw new Error('Branch codes must be unique within this hospital setup.');
  const existingCodes = new Set(
    (hospital.registeredBranches || [])
      .filter((item) => !draftBranches.some((draftBranch) => draftBranch?.id === item.draftId))
      .map((item) => normalize(item.code).toLowerCase())
      .filter(Boolean)
  );
  if (codes.some((code) => existingCodes.has(code)))
    throw new Error('This branch code is already registered for the selected hospital.');
  const isCompleteBranch = (branch) =>
    branch?.name && branch?.code && branch?.contact && branch?.email && branch?.address && branch?.city && branch?.state && branch?.pin &&
    (branch.visitRequired || (branch.waiverReason?.trim() && branch.waiverAuthorized));
  const allDraftFieldsComplete = !!isCompleteBranch(draft.mainBranch) && (draft.additionalBranches || []).every(isCompleteBranch);
  const setupStatus = allDraftFieldsComplete ? 'SETUP_DRAFT_COMPLETE' : 'SETUP_IN_PROGRESS';
  const updated = { ...hospital, setupStatus, setupDraft: { ...emptyDraft(), ...draft, updatedAt: new Date().toISOString() }, updatedAt: new Date().toISOString() };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return updated;
}

export function submitHospitalBranchRegistration(hospitalId, storage = localStorage) {
  const hospital = getOnboardedHospital(hospitalId, storage);
  if (!hospital) throw new Error('Hospital setup record was not found.');
  const draft = hospital.setupDraft;
  const main = { id: `${hospital.id}-main`, ...draft.mainBranch, plan: draft.selectedPlan };
  const branches = [main, ...(draft.additionalBranches || [])];
  if (branches.some((branch) => !branch.name || !branch.code || !branch.contact || !branch.email || !branch.address || !branch.city || !branch.state || !branch.pin || (!branch.visitRequired && (!branch.waiverReason?.trim() || !branch.waiverAuthorized))))
    throw new Error('Complete branch details and every required site-visit waiver before submitting.');
  const current = readHospitalOnboarding(storage);
  const existing = hospital.registeredBranches || [];
  const finalized = branches.map((branch) => {
    const found = existing.find((item) => item.draftId === branch.id);
    if (found?.ownerEmailNotification) return found;
    return {
      ...(found || { draftId: branch.id, branchId: id('BRANCH'), requestId: `BRQ-ONB-${branch.id}`, ...branch, status: branch.visitRequired ? 'VISIT_REQUIRED' : 'WAIVER_PENDING_AUTHORIZATION', authorizationStatus: 'PENDING' }),
      ownerEmailNotification: {
        id: id('NOTIFY'),
        recipient: hospital.ownerEmail,
        status: 'PENDING_INTEGRATION',
        type: 'BRANCH_REGISTRATION_CONFIRMATION',
        createdAt: new Date().toISOString(),
      },
    };
  });
  registerOnboardingBranchRequests(hospital, finalized);
  const waiverAudit = finalized
    .filter((branch) => !branch.visitRequired && !hospital.audit?.some((event) => event.type === 'SITE_VISIT_WAIVER_RECORDED' && event.branchId === branch.branchId))
    .map((branch) => ({
      id: id('AUDIT'),
      type: 'SITE_VISIT_WAIVER_RECORDED',
      at: new Date().toISOString(),
      actor: 'SUPER_ADMIN',
      branchId: branch.branchId,
      justification: branch.waiverReason.trim(),
    }));
  const updated = { ...hospital, registeredBranches: finalized, setupStatus: 'SETUP_DRAFT_COMPLETE', updatedAt: new Date().toISOString(), audit: [...(hospital.audit || []), ...waiverAudit] };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return updated;
}

export function branchSetupStatus(hospital, branch, storage = localStorage) {
  if (branch?.subscription?.status === 'ACTIVE') return 'SUBSCRIPTION_ACTIVE';
  const request = branchRequestsForHospital(hospital, storage).find(
    (item) => item.onboardingBranchId === branch?.draftId || item.branchId === branch?.branchId
  );
  if (
    request?.authorization?.status === 'AUTHORIZED' &&
    hospital.ownerAccount?.status === 'ACTIVE' &&
    branch?.adminInvitation?.status === 'ACCEPTED' &&
    branch?.admin?.status === 'READY'
  )
    return 'READY_FOR_ACTIVATION';
  return 'PENDING_SETUP';
}

export function registeredSetupBranches(storage = localStorage) {
  return readHospitalOnboarding(storage).hospitals.flatMap((hospital) =>
    (hospital.registeredBranches || []).map((branch) => ({
      ...branch,
      id: branch.branchId,
      hospitalId: hospital.id,
      hospital: hospital.hospitalName,
      organizationId: hospital.organizationId,
      setupStatus: branchSetupStatus(hospital, branch, storage),
    }))
  );
}

function branchRequestsForHospital(hospital, storage) {
  try {
    const state = JSON.parse(storage.getItem(BRANCH_WORKFLOW_KEY) || '{"requests":[]}');
    return (state.requests || []).filter((item) => item.source === 'SUPER_ADMIN_ONBOARDING' && item.hospitalId === hospital.id && item.organizationId === hospital.organizationId);
  } catch {
    return [];
  }
}

export function ownerInvitationEligibility(hospitalId, storage = localStorage) {
  const hospital = getOnboardedHospital(hospitalId, storage);
  if (!hospital || !hospital.organizationId || !hospital.ownerReferenceId || !hospital.ownerEmail) return { eligible: false, branches: [] };
  const branches = branchRequestsForHospital(hospital, storage).filter((item) => item.authorization?.status === 'AUTHORIZED');
  const conflicting = ['PENDING', 'ACCEPTED'].includes(hospital.ownerInvitation?.status) || hospital.ownerAccount?.status === 'ACTIVE';
  return { eligible: branches.length > 0 && !conflicting, branches, hospital };
}

export function sendOwnerInvitation(hospitalId, storage = localStorage, now = Date.now()) {
  const { eligible, hospital, branches } = ownerInvitationEligibility(hospitalId, storage);
  if (!eligible) throw new Error('Owner invitation is not eligible or an active invitation/account already exists.');
  const current = readHospitalOnboarding(storage);
  const invitation = { id: id('OWNER-INV'), hospitalId: hospital.id, organizationId: hospital.organizationId, ownerReferenceId: hospital.ownerReferenceId, status: 'PENDING', issuedAt: new Date(now).toISOString(), expiresAt: new Date(now + 7 * 86400000).toISOString(), token: id('demo-token'), eligibleBranchIds: branches.map((branch) => branch.onboardingBranchId) };
  const updated = { ...hospital, ownerInvitationStatus: 'PENDING', ownerInvitation: invitation, ownerAccount: { status: 'SETUP_PENDING', firstLoginAt: null }, updatedAt: new Date(now).toISOString(), audit: [...(hospital.audit || []), { id: id('AUDIT'), type: 'OWNER_INVITATION_SENT', at: new Date(now).toISOString(), actor: 'SUPER_ADMIN (Demo)', invitationId: invitation.id }] };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return updated;
}

export function acceptOwnerInvitation(hospitalId, invitationId, organizationId, storage = localStorage, now = Date.now()) {
  const hospital = getOnboardedHospital(hospitalId, storage);
  const invitation = hospital?.ownerInvitation;
  if (!hospital || !invitation || invitation.id !== invitationId || invitation.organizationId !== organizationId || invitation.status !== 'PENDING' || Date.parse(invitation.expiresAt) <= now) throw new Error('This Owner invitation is invalid, expired or revoked.');
  const current = readHospitalOnboarding(storage);
  const updated = { ...hospital, ownerInvitationStatus: 'ACCEPTED', ownerInvitation: { ...invitation, status: 'ACCEPTED', acceptedAt: new Date(now).toISOString() }, ownerAccount: { status: 'READY', firstLoginAt: hospital.ownerAccount?.firstLoginAt || null }, updatedAt: new Date(now).toISOString() };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return updated;
}

export function recordOwnerFirstLogin(hospitalId, organizationId, storage = localStorage, now = Date.now()) {
  const hospital = getOnboardedHospital(hospitalId, storage);
  if (!hospital || hospital.organizationId !== organizationId || !['READY', 'ACTIVE'].includes(hospital.ownerAccount?.status)) throw new Error('Owner account is not ready for this organization.');
  if (hospital.ownerAccount.firstLoginAt) return hospital;
  const current = readHospitalOnboarding(storage);
  const updated = { ...hospital, ownerAccount: { status: 'ACTIVE', firstLoginAt: new Date(now).toISOString() }, updatedAt: new Date(now).toISOString(), audit: [...(hospital.audit || []), { id: id('AUDIT'), type: 'OWNER_FIRST_LOGIN', at: new Date(now).toISOString(), actor: 'HOSPITAL_OWNER (Demo)' }] };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return updated;
}

export function inviteOnboardingAdmin(hospitalId, organizationId, branchId, values, storage = localStorage, now = Date.now()) {
  const hospital = getOnboardedHospital(hospitalId, storage);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  const request = branchRequestsForHospital(hospital || {}, storage).find((item) => item.onboardingBranchId === branch?.draftId);
  if (!hospital || hospital.organizationId !== organizationId || hospital.ownerAccount?.status !== 'ACTIVE' || !branch || request?.authorization?.status !== 'AUTHORIZED') throw new Error('This branch is not eligible for Hospital Admin onboarding.');
  if (branch.admin?.status === 'ACTIVE' || branch.adminInvitation?.status === 'PENDING' || branch.adminInvitation?.status === 'ACCEPTED') throw new Error('This branch already has an active or pending Hospital Admin assignment.');
  const email = normalizeEmail(values.email);
  if (!normalize(values.name) || !/^\S+@\S+\.\S+$/.test(email)) throw new Error('Enter a valid Hospital Admin name and email.');
  if (hospital.registeredBranches.some((item) => item.admin?.email === email || item.adminInvitation?.email === email)) throw new Error('This Hospital Admin email is already used by this organization.');
  const invitation = { id: id('ADMIN-INV'), adminId: id('ADMIN'), organizationId, hospitalId, branchId, name: normalize(values.name), email, status: 'PENDING', issuedAt: new Date(now).toISOString(), expiresAt: new Date(now + 7 * 86400000).toISOString() };
  const current = readHospitalOnboarding(storage);
  const updated = { ...hospital, registeredBranches: hospital.registeredBranches.map((item) => item.branchId === branchId ? { ...item, subscription: { ...(item.subscription || { id: id('SUB') }), status: 'ACTIVE_PENDING_START', startedAt: null }, adminInvitation: invitation } : item), updatedAt: new Date(now).toISOString() };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return invitation;
}

export function acceptOnboardingAdminInvitation(hospitalId, organizationId, branchId, invitationId, storage = localStorage, now = Date.now()) {
  const hospital = getOnboardedHospital(hospitalId, storage);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  const invitation = branch?.adminInvitation;
  if (!hospital || hospital.organizationId !== organizationId || !branch || invitation?.branchId !== branchId || invitation?.organizationId !== organizationId || !invitation || invitation.id !== invitationId || invitation.status !== 'PENDING' || Date.parse(invitation.expiresAt) <= now) throw new Error('This Hospital Admin invitation is invalid, expired or revoked.');
  const adminId = invitation.adminId || id('ADMIN');
  const current = readHospitalOnboarding(storage);
  const updated = { ...hospital, registeredBranches: hospital.registeredBranches.map((item) => item.branchId === branchId ? { ...item, adminInvitation: { ...invitation, adminId, status: 'ACCEPTED', acceptedAt: new Date(now).toISOString() }, admin: { id: adminId, name: invitation.name, email: invitation.email, status: 'READY', firstLoginAt: null } } : item) };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return updated;
}

export function recordOnboardingAdminFirstLogin(hospitalId, organizationId, branchId, adminId, storage = localStorage, now = Date.now()) {
  const hospital = getOnboardedHospital(hospitalId, storage);
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  const request = branchRequestsForHospital(hospital || {}, storage).find((item) => item.onboardingBranchId === branch?.draftId);
  if (!hospital || hospital.organizationId !== organizationId || !branch || branch.admin?.id !== adminId || !['READY', 'ACTIVE'].includes(branch.admin.status) || request?.authorization?.status !== 'AUTHORIZED' || branch.adminInvitation?.status !== 'ACCEPTED' || branch.adminInvitation?.adminId !== adminId || branch.adminInvitation?.branchId !== branchId) throw new Error('Hospital Admin is not eligible to activate this branch.');
  // Never restart a subscription during repeat logins or subsequent admin handovers.
  if (branch.subscription?.startedAt) return hospital;
  if (branch.admin.status !== 'READY' || branch.admin.firstLoginAt || branch.subscription?.status !== 'ACTIVE_PENDING_START' || !branch.subscription?.id) throw new Error('Initial activation requires a ready Admin and an authorized pending-start subscription.');
  const at = new Date(now).toISOString();
  const current = readHospitalOnboarding(storage);
  const updated = { ...hospital, registeredBranches: hospital.registeredBranches.map((item) => item.branchId === branchId ? { ...item, admin: { ...item.admin, status: 'ACTIVE', firstLoginAt: at }, subscription: { ...item.subscription, status: 'ACTIVE', startedAt: at } } : item), audit: [...(hospital.audit || []), { id: id('AUDIT'), type: 'BRANCH_SUBSCRIPTION_STARTED', at, actor: 'HOSPITAL_ADMIN (Demo)', branchId }] };
  persist({ ...current, hospitals: current.hospitals.map((item) => item.id === hospitalId ? updated : item) }, storage);
  return updated;
}

export function listenHospitalOnboardingEvent(callback) {
  if (typeof window === 'undefined') return undefined;
  window.addEventListener(EVENT_NAME, callback);
  window.addEventListener('storage', callback);
  return () => { window.removeEventListener(EVENT_NAME, callback); window.removeEventListener('storage', callback); };
}

