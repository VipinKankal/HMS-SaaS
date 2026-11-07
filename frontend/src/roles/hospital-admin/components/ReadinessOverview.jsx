import { Typography } from '@mui/material';

import { useAdmin } from './AdminContext';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { QueryState, SummaryCards } from './AdminPage';
import { staffReadiness } from '../services/readiness';
import { directory } from '../services/adminService';

export function ReadinessOverview() {
  const context = useAdmin();
  const query = useAdminQuery(
    ['readiness-overview'],
    (ctx) => directory(ctx.api, ctx.session, ctx.branch),
    'USER_VIEW'
  );
  const people = query.data || [];
  const scores = people.map((person) => staffReadiness({ staff: people }, person));
  return (
    <QueryState query={query}>
      <Typography variant="h6">Staff Readiness</Typography>
      <SummaryCards
        entries={[
          ['Ready', scores.filter((row) => row.status === 'READY').length],
          ['Partially Ready', scores.filter((row) => row.status === 'PARTIALLY_READY').length],
          ['Not Ready', scores.filter((row) => row.status === 'NOT_READY').length],
          [
            'Readiness %',
            scores.length
              ? Math.round(scores.reduce((sum, row) => sum + row.score, 0) / scores.length)
              : 0,
          ],
        ]}
      />
    </QueryState>
  );
}
