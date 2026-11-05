import { useEffect } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';

import { ownerDemoContext } from '../services/ownerPortalClient';
import {
  loadAdminDemo,
  adminStorageKey,
  inviteAdminDemo,
  resendAdminDemo,
} from '../services/hospitalOwnerAdminService';

export function useHospitalOwnerAdmins(context = ownerDemoContext) {
  const client = useQueryClient();
  const key = ['owner-hospital-admins', 'demo', context.organizationId, context.role];
  const query = useQuery({ queryKey: key, queryFn: () => loadAdminDemo(context) });
  const mutation = useMutation({
    mutationFn: async (action) =>
      action.type === 'invite'
        ? inviteAdminDemo(context, action.values)
        : resendAdminDemo(context, action.branchId, action.invitationId),
    onSuccess: (data) => client.setQueryData(key, data),
  });
  useEffect(() => {
    const refresh = (event) => {
      if (event.key === adminStorageKey(context) || event.key === null)
        client.invalidateQueries({
          queryKey: ['owner-hospital-admins', 'demo', context.organizationId, context.role],
        });
    };
    window.addEventListener('storage', refresh);
    return () => window.removeEventListener('storage', refresh);
  }, [client, context]);
  return { ...query, mutation };
}
