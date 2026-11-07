import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { unwrapOwnerResponse, ownerErrorMessage } from '../services/ownerPortalClient';
import { useOwnerRuntime } from '../components/OwnerRuntimeContext';

export function useHospitalOwnerAdmins() {
  const client = useQueryClient();
  const { api, identity } = useOwnerRuntime();
  const key = ['owner-hospital-admins', identity?.organizationId, identity?.role];

  const query = useQuery({
    queryKey: key,
    queryFn: async () => {
      if (!identity) throw new Error('Hospital Owner identity required');
      if (!api) throw new Error('API client required for admin data');
      const response = await api.get('/api/v1/owner/onboarding');
      const records = unwrapOwnerResponse(response);
      return (records || []).map((record) => {
        const hasInvitation = !!record.invitationId;
        const isInvited = hasInvitation && record.status === 'INVITED';
        const isAccepted = hasInvitation && record.status === 'ACCEPTED';
        return {
          id: record.branchId,
          branchId: record.branchId,
          branchName: record.branchName || record.hospitalName,
          hospitalName: record.hospitalName || '',
          organizationId: record.organizationId,
          status: record.status,
          invitationId: record.invitationId,
          invitedAt: record.invitedAt,
          reviewedAt: record.reviewedAt,
          adminEmail: record.adminEmail || null,
          invitationLocked: Boolean(record.invitationLocked),
          invitationEligible: Boolean(record.invitationEligible),
          branchCode: record.branchCode || null,
          planName: record.planName || null,
          admin: hasInvitation
            ? {
                name: '',
                email: record.adminEmail || '',
                accountStatus: isAccepted ? 'ACTIVE' : isInvited ? 'INVITED' : 'PROVISIONED',
                firstLoginAt: null,
              }
            : null,
          invitation: hasInvitation
            ? {
                id: record.invitationId,
                status: isAccepted ? 'ACCEPTED' : isInvited ? 'PENDING' : 'NOT_SENT',
                sentAt: record.invitedAt || null,
                expiresAt: null,
                resendEligibleAt: null,
                resendCount: 0,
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
        const { values, branchId } = action;
        if (!identity) throw new Error('Hospital Owner identity required');
        const response = await api.post('/api/v1/invitations', {
          organizationId: identity.organizationId,
          email: values.email.trim().toLowerCase(),
          roleCode: 'HOSPITAL_ADMIN',
          branchId,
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
