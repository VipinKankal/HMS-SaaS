import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';

import { useOwnerRuntime } from '../components/OwnerRuntimeContext';
import { unwrapOwnerResponse } from '../services/ownerPortalClient';

export function useHospitalOwnerAdmins() {
  const client = useQueryClient();
  const { api, identity } = useOwnerRuntime();
  const key = ['owner-hospital-admins', identity?.organizationId, identity?.role];

  const query = useQuery({
    queryKey: key,
    queryFn: async () => {
      if (!identity) throw new Error('Hospital Owner identity required');
      if (!api) throw new Error('API client required for admin data');
      const [onboardingResponse, invitationResponse] = await Promise.all([
        api.get('/api/v1/owner/onboarding'),
        api.get('/api/v1/invitations', {
          params: { organizationId: identity.organizationId, size: 100 },
        }),
      ]);
      const records = unwrapOwnerResponse(onboardingResponse);
      const invitationPage = unwrapOwnerResponse(invitationResponse);
      const invitations = invitationPage?.content || [];
      const invitationsById = new Map(
        invitations.map((invitation) => [String(invitation.id), invitation])
      );
      return (records || []).map((record) => {
        const invitation = record.invitationId
          ? invitationsById.get(String(record.invitationId))
          : invitations.find(
              (candidate) =>
                String(candidate.branchId) === String(record.branchId) &&
                candidate.roleCode === 'HOSPITAL_ADMIN'
            );
        const invitationStatus = invitation?.status || null;
        const isAccepted = invitationStatus === 'ACCEPTED';
        return {
          onboardingId: record.id,
          id: record.branchId,
          branchId: record.branchId,
          branchName: record.branchName || record.hospitalName,
          hospitalName: record.hospitalName || '',
          organizationId: record.organizationId,
          status: record.status,
          invitationId: invitation?.id || record.invitationId,
          invitedAt: invitation?.createdAt || record.invitedAt,
          reviewedAt: record.reviewedAt,
          adminEmail: record.adminEmail || null,
          adminName: record.adminName || null,
          invitationLocked: Boolean(record.invitationLocked),
          invitationEligible: Boolean(record.invitationEligible),
          branchCode: record.branchCode || null,
          planName: record.planName || null,
          admin: isAccepted
            ? {
                name: record.adminName || '',
                email: invitation.email || record.adminEmail || '',
                accountStatus: 'ACTIVE',
                firstLoginAt: null,
              }
            : null,
          invitation: invitation
            ? {
                id: invitation.id,
                status: invitation.status,
                sentAt: invitation.createdAt || null,
                expiresAt: invitation.expiresAt || null,
                resendEligibleAt: invitation.createdAt
                  ? new Date(new Date(invitation.createdAt).getTime() + 5 * 60 * 1000).toISOString()
                  : null,
                resendCount: invitation.resendCount || 0,
              }
            : null,
          history: [],
        };
      });
    },
    enabled: Boolean(identity?.organizationId) && Boolean(api),
    placeholderData: false,
  });

  const mutation = useMutation({
    mutationFn: async (action) => {
      const { type } = action;
      if (type === 'invite') {
        const { values, onboardingId } = action;
        if (!identity) throw new Error('Hospital Owner identity required');
        const response = await api.post(`/api/v1/owner/onboarding/${encodeURIComponent(onboardingId)}/invitation`, {
          email: values.email.trim().toLowerCase(),
          adminName: values.fullName.trim(),
        });
        return unwrapOwnerResponse(response);
      }
      if (type === 'resend') {
        const response = await api.post(
          `/api/v1/invitations/${encodeURIComponent(action.invitationId)}/resend`
        );
        return unwrapOwnerResponse(response);
      }
      throw new Error('Unsupported action');
    },
    onSuccess: () => client.invalidateQueries({ queryKey: key }),
  });

  return { ...query, mutation };
}
