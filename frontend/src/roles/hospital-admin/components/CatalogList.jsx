import { useState } from 'react';
import { toast } from 'react-hot-toast';
import { useQueryClient } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';

import {
  Box,
  Tab,
  Tabs,
  Alert,
  Button,
  Drawer,
  Dialog,
  TableRow,
  TableHead,
  TableBody,
  TableCell,
  Typography,
  DialogTitle,
  DialogContent,
  DialogActions,
} from '@mui/material';

import { requestError } from 'src/roles/hospital-admin/services/demoResponse';

import { usePageSearch } from 'src/components/search/PageSearchContext';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

import { downloadCsv } from '../services/csv';
import { can, useAdmin } from './AdminContext';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { HmsRowActionsMenu } from './HmsRowActionsMenu';
import { catalogReadiness } from '../services/readiness';
import { catalogPath } from '../constants/catalogRoutes';
import { catalogList } from '../services/catalogService';
import { catalogSummary } from '../demo-data/demoSummary';
import { demoSnapshot } from '../services/adminEnhancements';
import { read, write, readAll } from '../services/adminService';
import { catalogs, catalogPayload } from '../schemas/catalogSchema';
import { AdminPage, QueryState, StatusChip, SummaryCards, DetailsSection } from './AdminPage';

export function CatalogTabs({ kind }) {
  const values = ['laboratory', 'radiology'].includes(kind)
    ? [
        ['laboratory', 'Laboratory Tests'],
        ['radiology', 'Radiology Services'],
      ]
    : ['wards', 'rooms', 'beds'].includes(kind)
      ? [
          ['wards', 'Wards'],
          ['rooms', 'Rooms'],
          ['beds', 'Beds'],
        ]
      : [];
  if (!values.length) return null;
  return (
    <Tabs value={kind} variant="scrollable">
      {values.map(([value, label]) => (
        <Tab key={value} value={value} label={label} component={Link} to={catalogPath(value)} />
      ))}
    </Tabs>
  );
}
export function CatalogList({ kind }) {
  const config = catalogs[kind];
  const [params] = useSearchParams();
  const { api, session } = useAdmin();
  const client = useQueryClient();
  const [history, setHistory] = useState(null);
  const [pending, setPending] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const query = useAdminQuery(['catalog', kind], (ctx) =>
    catalogList(ctx.api, ctx.session, ctx.branch, kind)
  );
  const historyQuery = useAdminQuery(
    ['catalog-history', kind, history?.id],
    async (ctx) =>
      kind === 'ipd-packages'
        ? read(ctx.api, `${config.path}/${history.id}/versions`)
        : (await readAll(ctx.api, '/api/v1/audit-logs')).filter(
            (entry) => entry.entityId === history.id
          ),
    kind === 'ipd-packages' ? undefined : 'AUDIT_VIEW',
    Boolean(history?.id)
  );
  const snapshot = useAdminQuery(['catalog-readiness'], (ctx) => demoSnapshot(ctx));
  const { query: search } = usePageSearch();
  const statusFilter = '';
  const rows = (query.data || []).filter(
    (row) =>
      (!params.get('wardId') || row.wardId === params.get('wardId')) &&
      (!params.get('roomId') || row.roomId === params.get('roomId')) &&
      (!statusFilter||row.status===statusFilter) && Object.values(row).some((value) => String(value).toLowerCase().includes(search.toLowerCase()))
  );
  async function deactivate() {
    if (!pending || busy) return;
    setBusy(true);
    try {
      if (['laboratory', 'radiology'].includes(kind))
        await write(
          api,
          'patch',
          `${config.path}/${pending.id}/status`,
          kind === 'laboratory' ? { status: pending.nextStatus || 'INACTIVE' } : undefined,
          kind === 'radiology' ? { status: pending.nextStatus || 'INACTIVE' } : undefined
        );
      else if (kind === 'ipd-packages')
        await write(api, 'patch', `${config.path}/${pending.id}/status`, { status: 'INACTIVE' });
      else {
        const record = await read(api, `${config.path}/${pending.id}`);
        const payload = catalogPayload(kind, record, record);
        if (kind === 'beds') payload.active = false;
        else payload.status = 'INACTIVE';
        await write(api, 'put', `${config.path}/${pending.id}`, payload);
      }
      setPending(null);
      toast.success('Demo catalog updated.');
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
    } catch (failure) {
      setError(requestError(failure));
    } finally {
      setBusy(false);
    }
  }
  return (
    <AdminPage
      title={config.title}
      description="Manage authorized catalog definitions. Pricing remains with Hospital Owner."
      action={
        <Button variant="contained" component={Link} to={`${catalogPath(kind)}/add`}>
          Add{' '}
          {kind === 'ipd-packages'
            ? 'Package'
            : kind === 'laboratory'
              ? 'Test'
              : kind === 'radiology'
                ? 'Service'
                : kind.slice(0, -1)}
        </Button>
      }
    >
      <CatalogTabs kind={kind} />
      <Box className="admin-toolbar">
        <Button
          onClick={() =>
            downloadCsv(
              kind + '-filtered.csv',
              config.labels,
              rows.map((row) => config.columns.map((key) => row[key]))
            )
          }
        >
          Export Filtered Results CSV
        </Button>
        <Button component={Link} to={catalogPath(kind) + '/bulk'}>
          Bulk Management
        </Button>
      </Box>
      <QueryState query={query}>
        <SummaryCards entries={catalogSummary(kind, rows)} />
        <SummaryCards
          entries={[
            [
              'Complete Configuration',
              snapshot.data
                ? rows.filter(
                    (row) => catalogReadiness(snapshot.data, kind, row).status === 'COMPLETE'
                  ).length
                : 0,
            ],
            [
              'Incomplete Configuration',
              snapshot.data
                ? rows.filter(
                    (row) => catalogReadiness(snapshot.data, kind, row).status === 'INCOMPLETE'
                  ).length
                : 0,
            ],
            [
              'Inactive Records',
              rows.filter((row) => row.status === 'INACTIVE' || row.active === false).length,
            ],
            [
              'Missing Required Metadata',
              snapshot.data
                ? rows.reduce(
                    (sum, row) => sum + catalogReadiness(snapshot.data, kind, row).missing.length,
                    0
                  )
                : 0,
            ],
          ]}
        />
        {error && <Alert severity="error">{error}</Alert>}
        <MinimalsTable showSearch={false} statusColumn={-1}>
          <TableHead>
            <TableRow>
              {config.labels.map((label) => (
                <TableCell key={label}>{label}</TableCell>
              ))}
              <TableCell>Catalog Readiness</TableCell>
              <TableCell>Actions</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {rows.map((row) => (
              <TableRow key={row.id}>
                {config.columns.map((column) => (
                  <TableCell key={column}>
                    {/status/i.test(column) ? (
                      <StatusChip value={row[column]} />
                    ) : typeof row[column] === 'boolean' ? (
                      row[column] ? (
                        'Yes'
                      ) : (
                        'No'
                      )
                    ) : (
                      (row[column] ?? 'Not provided')
                    )}
                  </TableCell>
                ))}
                <TableCell>
                  {snapshot.data
                    ? (() => {
                        const result = catalogReadiness(snapshot.data, kind, row);
                        return (
                          result.status +
                          (result.missing.length ? ' ? ' + result.missing.join(', ') : '')
                        );
                      })()
                    : 'Loading'}
                </TableCell>
                <TableCell>
                  <HmsRowActionsMenu
                    actions={[
                      { label: 'View Details', to: `${catalogPath(kind)}/${row.id}` },
                      {
                        label:
                          kind === 'ipd-packages' ? 'Edit Package Definition' : 'Edit Metadata',
                        to: `${catalogPath(kind)}/${row.id}/edit`,
                      },
                      {
                        label: 'Change Availability',
                        allowed: ['laboratory', 'radiology'].includes(kind),
                        run: () =>
                          setPending({
                            ...row,
                            nextStatus: row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
                          }),
                      },
                      {
                        label: 'View Included Services',
                        allowed: kind === 'ipd-packages',
                        to: `${catalogPath(kind)}/${row.id}`,
                      },
                      {
                        label: 'View History',
                        allowed: kind === 'ipd-packages' || can(session, 'AUDIT_VIEW'),
                        run: () => setHistory(row),
                      },
                      {
                        label: 'View Rooms',
                        allowed: kind === 'wards',
                        to: `/hospital-admin/ward-room-bed/rooms?wardId=${row.id}`,
                      },
                      {
                        label: 'Add Room',
                        allowed: kind === 'wards' && row.status === 'ACTIVE',
                        to: `/hospital-admin/ward-room-bed/rooms/add?wardId=${row.id}`,
                      },
                      {
                        label: 'View Beds',
                        allowed: kind === 'rooms',
                        to: `/hospital-admin/ward-room-bed/beds?roomId=${row.id}`,
                      },
                      {
                        label: 'Add Bed',
                        allowed: kind === 'rooms' && row.status === 'ACTIVE',
                        disabled: row.bedCount >= row.capacity,
                        to: `/hospital-admin/ward-room-bed/beds/add?roomId=${row.id}`,
                      },
                      {
                        label: 'Deactivate',
                        allowed: kind !== 'beds' && row.status !== 'INACTIVE',
                        disabled: !!row.hasOperationalBeds,
                        run: () => setPending(row),
                      },
                    ]}
                  />
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </MinimalsTable>
      </QueryState>
      <Drawer
        anchor="right"
        open={!!history}
        onClose={() => setHistory(null)}
        slotProps={{ paper: { sx: { width: { xs: '100%', sm: 640 }, p: 3 } } }}
      >
        <Box display="flex" justifyContent="space-between">
          <Typography variant="h6">Catalog History</Typography>
          <Button onClick={() => setHistory(null)}>Close</Button>
        </Box>
        <QueryState query={historyQuery}>
          {historyQuery.data?.length ? (
            historyQuery.data.map((row, index) => (
              <DetailsSection key={row.id || index} value={row} />
            ))
          ) : (
            <Typography>No authorized history is available.</Typography>
          )}
        </QueryState>
      </Drawer>
      <Dialog open={!!pending} onClose={busy ? undefined : () => setPending(null)}>
        <DialogTitle>
          {pending?.nextStatus === 'ACTIVE'
            ? 'Make this demo catalog item available?'
            : 'Deactivate demo catalog record?'}
        </DialogTitle>
        <DialogContent>
          Referenced and operational records remain protected by demo validation. Historical records
          and invoices are preserved.{error && <Alert severity="error">{error}</Alert>}
        </DialogContent>
        <DialogActions>
          <Button disabled={busy} onClick={() => setPending(null)}>
            Cancel
          </Button>
          <Button disabled={busy} onClick={deactivate}>
            Confirm
          </Button>
        </DialogActions>
      </Dialog>
    </AdminPage>
  );
}
