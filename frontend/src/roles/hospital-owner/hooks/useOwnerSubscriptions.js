import { useQuery } from '@tanstack/react-query';

import { ownerDemoContext } from '../services/ownerPortalClient';
import { getOwnerSubscriptions } from '../services/ownerSubscriptionService';

export function useOwnerSubscriptions(context = ownerDemoContext) {
  return useQuery({
    queryKey: ['owner-subscriptions', 'demo', context.organizationId, context.role],
    queryFn: ({ signal }) => getOwnerSubscriptions(context, { signal }),
  });
}
