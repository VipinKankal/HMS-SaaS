import { z } from 'zod';

import { requireOwner, unwrapOwnerResponse } from './ownerPortalClient.js';

const isoDate = z.string().datetime();

export function requireOwnerContext(context) {
  requireOwner(context);
  if (typeof context.organizationId !== 'string' || !context.organizationId.trim())
    throw new Error('Authorized Hospital Owner context is required.');
  return context;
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

// Confirmed backend routes; these call real Spring Boot APIs.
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
