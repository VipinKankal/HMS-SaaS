import { Typography } from '@mui/material';

import { useAdminQuery } from '../hooks/useAdminQuery';
import { QueryState, SummaryCards } from './AdminPage';
import { staffReadiness } from '../services/readiness';
import { demoSnapshot } from '../services/adminEnhancements';

export function ReadinessOverview() {
  const query = useAdminQuery(['readiness-overview'], (ctx) => demoSnapshot(ctx));
  const data = query.data;
  const people = data?.staff || [];
  const scores = people.map((person) => staffReadiness(data, person));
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
