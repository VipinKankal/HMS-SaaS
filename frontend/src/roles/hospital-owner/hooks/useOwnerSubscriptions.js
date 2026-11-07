import { useQuery } from '@tanstack/react-query';
import { ownerErrorMessage } from '../services/ownerPortalClient';

import { getOwnerSubscriptions } from '../services/ownerSubscriptionService';
import { useOwnerRuntime } from '../components/OwnerRuntimeContext';

export function useOwnerSubscriptions() {
  const { api, identity } = useOwnerRuntime();
  return useQuery({
    queryKey: ['owner-subscriptions', identity?.organizationId, identity?.role],
    queryFn: ({ signal }) => getOwnerSubscriptions(identity, {
      signal,
      mode: 'api',
      api,
      expiryWarningDays: 30,
    }),
    enabled: Boolean(api && identity?.organizationId),
    placeholderData: false,
  });
}
