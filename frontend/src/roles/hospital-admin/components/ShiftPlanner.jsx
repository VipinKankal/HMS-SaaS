import { useState } from 'react';
import { Link } from 'react-router-dom';

import { Box, Card, Alert, Button, MenuItem, TextField, Typography } from '@mui/material';

import { SummaryCards } from './AdminPage';
import { useAdmin } from './AdminContext';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { directory } from '../services/adminService';
import { loadList } from '../services/adminService';

export function ShiftPlanner({ weekStart }) {
  const context = useAdmin();
  const [view, setView] = useState('TABLE'),
    department = '',
    [unassigned, setUnassigned] = useState(false);
  const staffQuery = useAdminQuery(
    ['shift-planner-staff'],
    (ctx) => directory(ctx.api, ctx.session, ctx.branch),
    'USER_VIEW'
  );
  const shiftsQuery = useAdminQuery(
    ['shift-planner-shifts'],
    (ctx) => loadList(ctx.api, ctx.session, ctx.branch, 'shifts', { weekStart }),
    'USER_VIEW'
  );
  const data = staffQuery.data || [];
  const shifts = shiftsQuery.data || [];
  const base = new Date(weekStart + 'T12:00:00');
  const month = base.getMonth();
  const assignments = shifts.filter(
    (row) =>
      row.status !== 'CANCELLED' &&
      (!department ||
        data.find((person) => person.id === row.userId)?.departmentId === department)
  );
  const conflicts = assignments.filter((row) =>
    assignments.some(
      (other) =>
        other.id !== row.id &&
        other.userId === row.userId &&
        Date.parse(row.startAt) < Date.parse(other.endAt) &&
        Date.parse(other.startAt) < Date.parse(row.endAt)
    )
  );
  const people = data.filter((person) => !department || person.departmentId === department);
  const days = Array.from(
    { length: view === 'MONTHLY' ? new Date(base.getFullYear(), month + 1, 0).getDate() : 7 },
    (_, index) => {
      const date = new Date(base);
      if (view === 'MONTHLY') date.setDate(index + 1);
      else date.setDate(base.getDate() + index);
      return date.toLocaleDateString('en-CA');
    }
  );
  return (
    <>
      <SummaryCards
        entries={[
          ['Assigned Staff', new Set(assignments.map((row) => row.userId)).size],
          [
            'Unassigned Staff',
            people.filter((person) => !assignments.some((row) => row.userId === person.id)).length,
          ],
          [
            'Upcoming Shifts',
            assignments.filter((row) => Date.parse(row.startAt) > Date.now()).length,
          ],
          ['Scheduling Conflicts', conflicts.length],
          [
            'Shift Coverage',
            people.length
              ? Math.round(
                  (new Set(assignments.map((row) => row.userId)).size / people.length) * 100
                ) + '%'
              : '0%',
          ],
        ]}
      />
      <Box className="admin-toolbar">
        <TextField
          select
          label="Planner View"
          value={view}
          onChange={(event) => setView(event.target.value)}
        >
          {['TABLE', 'WEEKLY', 'MONTHLY'].map((value) => (
            <MenuItem value={value} key={value}>
              {value === 'TABLE'
                ? 'Table View'
                : value === 'WEEKLY'
                  ? 'Weekly Calendar'
                  : 'Monthly Calendar'}
            </MenuItem>
          ))}
        </TextField>
        <Button onClick={() => setUnassigned(!unassigned)}>
          {unassigned ? 'Hide' : 'Show'} Unassigned Staff
        </Button>
      </Box>
      {conflicts.length > 0 && (
        <Alert severity="warning">
          Conflicting assignments require review. No shifts are changed automatically.
        </Alert>
      )}
      {unassigned && (
        <Card className="admin-section">
          {people
            .filter((person) => !assignments.some((row) => row.userId === person.id))
            .map((person) => (
              <Box key={person.id}>
                <Typography>
                  {person.firstName} {person.lastName} - No assignment in schedule
                </Typography>
                <Button component={Link} to={'/hospital-admin/shifts/assign?staffId=' + person.id}>
                  Assign Shift
                </Button>
              </Box>
            ))}
        </Card>
      )}
      {view !== 'TABLE' && (
        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: { xs: '1fr', md: 'repeat(7,minmax(0,1fr))' },
            gap: 1,
          }}
        >
          {days.map((date) => (
            <Card className="admin-section" key={date}>
              <Typography variant="subtitle2">{date}</Typography>
              {assignments
                .filter((row) => row.shiftDate === date)
                .map((row) => (
                  <Button
                    key={row.id}
                    component={Link}
                    to={'/hospital-admin/shifts/' + row.id + '?weekStart=' + weekStart}
                  >
                    {data.find((person) => person.id === row.userId)?.firstName} -{' '}
                    {row.startAt?.slice(11, 16)} / {row.endAt?.slice(11, 16)}
                  </Button>
                ))}
              {!assignments.some((row) => row.shiftDate === date) && (
                <Typography variant="caption">No assignments</Typography>
              )}
            </Card>
          ))}
        </Box>
      )}
    </>
  );
}
