import './ActionCenterPage.css';

import { Link, useParams } from 'react-router-dom';

import {
  Button,
  TableRow,
  TableHead,
  TableBody,
  TableCell,
} from '@mui/material';

import { matchesSearch } from 'src/components/search/search';
import { usePageSearch } from 'src/components/search/PageSearchContext';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

import { adminTasks } from '../../services/readiness';
import { useAdmin } from '../../components/AdminContext';
import { useAdminQuery } from '../../hooks/useAdminQuery';
import { HmsRowActionsMenu } from '../../components/HmsRowActionsMenu';
import { demoSnapshot, markActionReviewed } from '../../services/adminEnhancements';
import { AdminPage, QueryState, SummaryCards, DetailsSection } from '../../components/AdminPage';

export default function ActionCenterPage({ details = false }) {
  const context = useAdmin();
  const { query: pageQuery } = usePageSearch();
  const { id } = useParams();
  const filters = {};
  const query = useAdminQuery(['action-center'], (ctx) => adminTasks(demoSnapshot(ctx)));
  const tasks = query.data || [];
  const searchedTasks = tasks.filter(task => matchesSearch(task, pageQuery));
  const selected = tasks.find((task) => task.id === id);
  const rows = searchedTasks.filter((task) =>
    Object.entries(filters).every(
      ([key, value]) =>
        !value ||
        String(task[key] || '')
          .toLowerCase()
          .includes(value.toLowerCase())
    )
  );
  return (
    <AdminPage title={details ? 'Action Details' : 'Action Center'}>
      <QueryState query={query}>
        <SummaryCards
          entries={[
            ['Total Pending Actions', tasks.length],
            ['High Priority', tasks.filter((task) => task.priority === 'HIGH').length],
            ...['Onboarding', 'Access', 'Shifts', 'Catalogs'].map((module) => [
              module,
              tasks.filter((task) => task.module === module).length,
            ]),
          ]}
        />
        {details ? (
          selected ? (
            <>
              <DetailsSection title="Task Overview" value={selected} />
              <Button component={Link} to={selected.workflow}>
                Open Related Workflow
              </Button>
              <Button component={Link} to={'/hospital-admin/audit?staffId=' + selected.recordId}>
                View History
              </Button>
            </>
          ) : (
            <DetailsSection
              title="Resolved or unavailable"
              value={{
                message:
                  'The source condition has been resolved or this task is no longer available.',
              }}
            />
          )
        ) : (
          <MinimalsTable>
              <TableHead>
                <TableRow>
                  {[
                    'Action ID',
                    'Task Title',
                    'Related Record',
                    'Module',
                    'Priority',
                    'Status',
                    'Created',
                    'Actions',
                  ].map((label) => (
                    <TableCell key={label}>{label}</TableCell>
                  ))}
                </TableRow>
              </TableHead>
              <TableBody>
                {rows.map((task) => (
                  <TableRow key={task.id}>
                    {['id', 'title', 'record', 'module', 'priority', 'status', 'createdAt'].map(
                      (key) => (
                        <TableCell key={key}>{task[key] || 'Not provided'}</TableCell>
                      )
                    )}
                    <TableCell>
                      <HmsRowActionsMenu
                        actions={[
                          { label: 'View Task', to: '/hospital-admin/action-center/' + task.id },
                          { label: 'Open Related Workflow', to: task.workflow },
                          {
                            label: 'Mark Reviewed',
                            allowed: context.session.permissions.includes('USER_UPDATE'),
                            run: async () => {
                              markActionReviewed(context, task.id);
                              await query.refetch();
                            },
                          },
                          {
                            label: 'View History',
                            to: '/hospital-admin/audit?staffId=' + task.recordId,
                          },
                        ]}
                      />
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </MinimalsTable>
        )}
      </QueryState>
    </AdminPage>
  );
}
