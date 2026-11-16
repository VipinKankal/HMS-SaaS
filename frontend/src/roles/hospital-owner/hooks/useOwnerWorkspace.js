import { useEffect } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';

import { useOwnerRuntime } from '../components/OwnerRuntimeContext';
import { fetchWorkspaceFromApi } from '../services/ownerWorkspaceService';

export function useOwnerWorkspace(enabled = true) {
  const client = useQueryClient();
  const { identity } = useOwnerRuntime();
  const key = [
    'owner-workspace',
    identity?.organizationId,
    identity?.role,
  ];

  const query = useQuery({
    queryKey: key,
    queryFn: async () => {
      if (!identity) throw new Error('Hospital Owner identity required');
      const api = identity.api || 
        (() => { throw new Error('API client required for workspace data'); })();
      return fetchWorkspaceFromApi(api, identity);
    },
    enabled: Boolean(identity?.organizationId) && enabled,
    placeholderData: false,
  });

  useEffect(() => {
    const refresh = () => {
      client.invalidateQueries({
        queryKey: ['owner-workspace', identity?.organizationId, identity?.role],
      });
    };
    window.addEventListener('storage', refresh);
    return () => window.removeEventListener('storage', refresh);
  }, [client, identity?.organizationId, identity?.role]);

  return query;
}
