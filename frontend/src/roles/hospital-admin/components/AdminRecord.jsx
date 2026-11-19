import { useParams } from 'react-router-dom';

import { useAdminQuery } from '../hooks/useAdminQuery';
import { useAdmin } from './AdminContext';
import { AdminPage, QueryState, DetailsSection } from './AdminPage';
import { read, assertScope } from '../services/adminService';

export function AdminRecord({ module = 'profile' }) {
  const { id } = useParams();
  const { session, branch } = useAdmin();
  const recordId = id;
  const query = useAdminQuery(
    ['record', module, recordId],
    async (ctx) => {
      const record = await read(ctx.api, `/api/v1/notifications/${recordId}`);
      assertScope([record], ctx.session, ctx.branch);
      return record;
    },
    undefined,
    Boolean(recordId)
  );

  return (
    <AdminPage
      title="Notification Details"
    >
      <QueryState query={query}>
        {query.data && <DetailsSection title="Notification" value={query.data} />}
      </QueryState>
    </AdminPage>
  );
}
