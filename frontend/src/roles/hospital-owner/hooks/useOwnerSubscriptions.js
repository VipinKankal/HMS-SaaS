import { useQuery } from '@tanstack/react-query';

import { useOwnerRuntime } from '../components/OwnerRuntimeContext';
import { getOwnerSubscriptions } from '../services/ownerSubscriptionService';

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
