import { z } from 'zod';

import { demoUuid } from '../../../utils/demo-uuid.js';
import { isDemoDataReset } from '../../../services/demoDataReset.js';
import { createHospitalAdminDemoData } from '../demo/hospitalAdminDemoData.js';
import { requireOwner, requireOwned, unwrapOwnerResponse } from './ownerPortalClient.js';
import { hospitalAdminInvitationSchema } from '../schemas/hospitalAdminInvitationSchema.js';

export const DEMO_RESEND_COOLDOWN_MS = 5 * 60 * 1000;
export function adminStorageKey(context) {
  requireOwner(context);
  return `hms-owner-hospital-admins:v1:${encodeURIComponent(context.organizationId)}`;
}
const isoDate = z.iso.datetime();
const recordSchema = z.object({
  organizationId: z.string(),
  branchId: z.string().min(1),
  branchName: z.string().min(1),
  invitationEligible: z.boolean(),
  eligibilityReason: z.string().nullable(),
  admin: z
    .object({
      name: z.string().min(1),
      email: z.email(),
      accountStatus: z.enum(['ACTIVE', 'INVITED', 'PROVISIONED', 'INACTIVE']),
      firstLoginAt: isoDate.nullable(),
    })
    .nullable(),
  invitation: z
    .object({
      id: z.string().min(1),
      status: z.enum(['PENDING', 'ACCEPTED', 'EXPIRED', 'FAILED', 'REVOKED']),
      sentAt: isoDate,
      expiresAt: isoDate,
      resendEligibleAt: isoDate,
      resendCount: z.number().int().nonnegative(),
    })
    .nullable(),
});
function validateData(data, context) {
  if (
    data?.version !== 1 ||
    data.organizationId !== context.organizationId ||
    !z.array(recordSchema).safeParse(data.records).success ||
    new Set(data.records.map((r) => r.branchId)).size !== data.records.length ||
    data.records.some((r) => r.invitation && !r.admin)
  )
    throw new Error('Saved admin demo data is invalid. It has been preserved.');
  requireOwned(data.records, context);
  return data;
}
export function loadAdminDemo(context, storage = localStorage) {
  const key = adminStorageKey(context);
  const raw = storage.getItem(key);
  if (raw !== null) {
    let data;
    try {
      data = JSON.parse(raw);
    } catch {
      throw new Error('Saved admin demo data is malformed. It has been preserved.');
    }
    return validateData(data, context);
  }
  const data = {
    version: 1,
    organizationId: context.organizationId,
    records: isDemoDataReset(storage) ? [] : createHospitalAdminDemoData(context.organizationId),
  };
  if (!isDemoDataReset(storage)) storage.setItem(key, JSON.stringify(data));
  return data;
}
export function isActiveAdmin(branch) {
  return branch.admin?.accountStatus === 'ACTIVE' && !!branch.admin.firstLoginAt;
}
export function adminFilterStatus(branch) {
  return isActiveAdmin(branch)
    ? 'Active'
    : branch.admin || branch.invitation
      ? 'Invited'
      : 'Not Assigned';
}
export function canInviteAdmin(branch) {
  return branch.invitationEligible === true && !branch.admin && !branch.invitation;
}
export function canResendAdmin(branch, now = Date.now()) {
  return (
    !!branch.invitation &&
    branch.invitation.status === 'PENDING' &&
    branch.admin?.accountStatus === 'INVITED' &&
    !branch.admin.firstLoginAt &&
    Date.parse(branch.invitation.resendEligibleAt) <= now
  );
}
export function adminMetrics(records) {
  return {
    total: records.length,
    active: records.filter(isActiveAdmin).length,
    pending: records.filter((branch) => branch.invitation?.status === 'PENDING').length,
    unassigned: records.filter((branch) => !branch.admin && !branch.invitation).length,
  };
}
export function filterAdmins(records, search, status) {
  const term = search.trim().toLowerCase();
  return records.filter(
    (branch) =>
      [branch.branchName, branch.admin?.name, branch.admin?.email].some((value) =>
        value?.toLowerCase().includes(term)
      ) &&
      (status === 'All Statuses' || adminFilterStatus(branch) === status)
  );
}
export function inviteAdminDemo(context, values, storage = localStorage, now = Date.now()) {
  const payload = hospitalAdminInvitationSchema.parse(values);
  const data = loadAdminDemo(context, storage);
  const branch = data.records.find((item) => item.branchId === payload.branchId);
  if (!branch) throw new Error('Branch is outside your authorized organization.');
  if (!canInviteAdmin(branch))
    throw new Error(
      branch.eligibilityReason || 'This branch is not eligible for a new invitation.'
    );
  if (data.records.some((item) => item.admin?.email.toLowerCase() === payload.email))
    throw new Error('This admin email already has an account or invitation in this organization.');
  const updated = {
    ...branch,
    admin: {
      name: payload.fullName,
      email: payload.email,
      accountStatus: 'INVITED',
      firstLoginAt: null,
    },
    invitation: {
      id: `DEMO-INV-${demoUuid()}`,
      status: 'PENDING',
      sentAt: new Date(now).toISOString(),
      expiresAt: new Date(now + 7 * 86400000).toISOString(),
      resendEligibleAt: new Date(now + DEMO_RESEND_COOLDOWN_MS).toISOString(),
      resendCount: 0,
    },
    invitationEligible: false,
    eligibilityReason: 'An invitation is already pending for this branch.',
    history: [
      {
        id: `invite-history-${demoUuid()}`,
        action: 'Demo admin invitation created',
        module: 'Hospital Admins',
        branch: branch.branchName,
        recordId: branch.branchId,
        oldValue: { admin: null },
        newValue: { name: payload.fullName, email: payload.email },
        actor: 'Hospital Owner (Demo)',
        at: new Date(now).toISOString(),
        reason: 'Eligible branch invitation',
        result: 'Local demo only; no email sent',
      },
      ...(branch.history || []),
    ],
  };
  const next = {
    ...data,
    records: data.records.map((item) => (item.branchId === updated.branchId ? updated : item)),
  };
  storage.setItem(adminStorageKey(context), JSON.stringify(next));
  return next;
}
export function resendAdminDemo(
  context,
  branchId,
  invitationId,
  storage = localStorage,
  now = Date.now()
) {
  const data = loadAdminDemo(context, storage);
  const branch = data.records.find((item) => item.branchId === branchId);
  if (!branch || branch.invitation?.id !== invitationId)
    throw new Error('The invitation no longer matches this branch. Refresh and try again.');
  if (!canResendAdmin(branch, now))
    throw new Error(
      'Resend is not available. Pending invitations have a 5-minute demo cooldown; accepted or active accounts cannot be invited again.'
    );
  const updated = {
    ...branch,
    invitation: {
      ...branch.invitation,
      sentAt: new Date(now).toISOString(),
      expiresAt: new Date(now + 7 * 86400000).toISOString(),
      resendEligibleAt: new Date(now + DEMO_RESEND_COOLDOWN_MS).toISOString(),
      resendCount: branch.invitation.resendCount + 1,
    },
    history: [
      {
        id: `resend-history-${demoUuid()}`,
        action: 'Demo admin invitation resent',
        module: 'Hospital Admins',
        branch: branch.branchName,
        recordId: invitationId,
        oldValue: { resendCount: branch.invitation.resendCount },
        newValue: { resendCount: branch.invitation.resendCount + 1 },
        actor: 'Hospital Owner (Demo)',
        at: new Date(now).toISOString(),
        reason: 'Owner requested eligible resend',
        result: 'Local demo only; no email sent',
      },
      ...(branch.history || []),
    ],
  };
  const next = {
    ...data,
    records: data.records.map((item) => (item.branchId === branchId ? updated : item)),
  };
  storage.setItem(adminStorageKey(context), JSON.stringify(next));
  return next;
}
// Confirmed backend routes; this page does not enable live mutations without authenticated identity and a complete eligibility contract.
export const hospitalOwnerAdminApi = {
  async invitationStatus(api, onboardingId) {
    return unwrapOwnerResponse(
      await api.get(`/api/v1/owner/onboarding/${encodeURIComponent(onboardingId)}/invitation`)
    );
  },
  async sendInvitation(api, onboardingId, email) {
    return unwrapOwnerResponse(
      await api.post(`/api/v1/owner/onboarding/${encodeURIComponent(onboardingId)}/invitation`, {
        email: email.trim().toLowerCase(),
      })
    );
  },
  async resendInvitation(api, invitationId) {
    return unwrapOwnerResponse(
      await api.post(`/api/v1/invitations/${encodeURIComponent(invitationId)}/resend`)
    );
  },
};
