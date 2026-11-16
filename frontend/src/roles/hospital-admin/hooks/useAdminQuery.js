import { useQuery } from '@tanstack/react-query';

import { requireAdmin } from '../services/adminService';
import { can, useAdmin } from '../components/AdminContext';

export function useAdminQuery(key, loader, permission, enabled = true) {
  const context = useAdmin();
  return useQuery({
    queryKey: [
      'hospital-admin',
      context.session?.user?.organizationId,
      context.branch?.id,
      context.session?.user?.id,
      context.session?.permissions,
      ...key,
    ],
    queryFn: async () => {
      requireAdmin(context.session, context.branch);
      if (!can(context.session, permission))
        throw new Error('Permission denied for this operation.');
      return loader(context);
    },
    enabled,
    retry: false,
  });
}
