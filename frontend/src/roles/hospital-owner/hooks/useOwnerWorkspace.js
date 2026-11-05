import { useEffect } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';

import { ownerDemoContext } from '../services/ownerPortalClient';
import {
  workspaceKey,
  readWorkspace,
  OWNER_WORKSPACE_EVENT,
} from '../services/ownerWorkspaceService';

export function useOwnerWorkspace(context = ownerDemoContext, enabled = true) {
  const client = useQueryClient();
  const key = ['owner-workspace', context.organizationId, context.role];
  const query = useQuery({ queryKey: key, queryFn: () => readWorkspace(context), enabled });
  useEffect(() => {
    const refresh = (event) => {
      if (
        event.type === OWNER_WORKSPACE_EVENT ||
        event.key === workspaceKey(context) ||
        event.key === null
      )
        client.invalidateQueries({
          queryKey: ['owner-workspace', context.organizationId, context.role],
        });
    };
    window.addEventListener(OWNER_WORKSPACE_EVENT, refresh);
    window.addEventListener('storage', refresh);
    return () => {
      window.removeEventListener(OWNER_WORKSPACE_EVENT, refresh);
      window.removeEventListener('storage', refresh);
    };
  }, [context, client]);
  return query;
}
