import { useState } from 'react';
import { toast } from 'react-hot-toast';
import { useQueryClient } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import { usePageSearch } from 'src/components/search/PageSearchContext';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';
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
  MenuItem,
  TextField,
} from '@mui/material';

import { downloadCsv } from '../services/csv';
import { can, useAdmin } from './AdminContext';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { HmsRowActionsMenu } from './HmsRowActionsMenu';
import { catalogReadiness } from '../services/readiness';
import { catalogPath } from '../constants/catalogRoutes';
import { catalogList } from '../services/catalogService';
import { read, write, readAll } from '../services/adminService';
import { catalogs, catalogPayload } from '../schemas/catalogSchema';
import { AdminPage, QueryState, StatusChip, SummaryCards, DetailsSection } from './AdminPage';

export function CatalogTabs({ kind }) {
  if (!['wards', 'rooms', 'beds'].includes(kind)) return null;
  const values = [
    ['wards', 'Wards'],
    ['rooms', 'Rooms'],
    ['beds', 'Beds'],
  ];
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
  const [statusFilter, setStatusFilter] = useState('');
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
  const { query: search } = usePageSearch();
  const rows = (query.data || []).filter(
    (row) =>
      (!params.get('wardId') || row.wardId === params.get('wardId')) &&
      (!params.get('roomId') || row.roomId === params.get('roomId')) &&
      (!statusFilter || row.status === statusFilter) &&
      Object.values(row).some((value) => String(value).toLowerCase().includes(search.toLowerCase()))
  );
  async function deactivate() {
    if (!pending || busy) return;
    setBusy(true);
    try {
      if (pending.action === 'delete')
        await write(api, 'delete', `${config.path}/${pending.id}`);
      else if (['laboratory', 'radiology'].includes(kind))
        await write(
          api,
          'patch',
          `${config.path}/${pending.id}/status`,
          kind === 'laboratory' ? { status: pending.nextStatus || 'INACTIVE' } : undefined,
          kind === 'radiology' ? { status: pending.nextStatus || 'INACTIVE' } : undefined
        );
      else if (kind === 'ipd-packages')
        await write(api, 'patch', `${config.path}/${pending.id}/status`, { status: pending.nextStatus });
      else {
        const record = await read(api, `${config.path}/${pending.id}`);
        const payload = catalogPayload(kind, record, record);
        payload.status = pending.nextStatus;
        await write(api, 'put', `${config.path}/${pending.id}`, payload);
      }
      setPending(null);
      toast.success('Catalog updated.');
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
    } catch (failure) {
      setError(failure?.response?.data?.message || failure?.message || 'Unable to complete the request.');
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
          {kind === 'laboratory'
            ? 'Tests'
            : kind === 'radiology'
              ? 'Radiology Services'
              : kind === 'ipd-packages'
                ? 'IPD Packages'
                : kind[0].toUpperCase() + kind.slice(1)}
        </Button>
      }
    >
      <CatalogTabs kind={kind} />
      <Box className="admin-toolbar">
        <TextField select label="Status" size="small" value={statusFilter}
          onChange={(event) => setStatusFilter(event.target.value)} sx={{ minWidth: 180 }}>
          <MenuItem value="">All statuses</MenuItem>
          {[...new Set((query.data || []).map((row) => row.status).filter(Boolean))].map((status) =>
            <MenuItem key={status} value={status}>{status}</MenuItem>)}
        </TextField>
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
        <SummaryCards
          entries={[
            ['Total Records', rows.length],
            [
              'Complete Configuration',
              rows.filter((row) => catalogReadiness({}, kind, row).status === 'COMPLETE').length,
            ],
            [
              'Incomplete Configuration',
              rows.filter((row) => catalogReadiness({}, kind, row).status === 'INCOMPLETE').length,
            ],
            [
              'Missing Required Metadata',
              rows.reduce((sum, row) => sum + catalogReadiness({}, kind, row).missing.length, 0),
            ],
            [
              'Inactive Records',
              rows.filter((row) => row.status === 'INACTIVE' || row.active === false).length,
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
                  {(() => {
                    const result = catalogReadiness({}, kind, row);
                    return (
                      result.status +
                      (result.missing.length ? ' ? ' + result.missing.join(', ') : '')
                    );
                  })()}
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
                        label: 'Change Status',
                        run: () =>
                          setPending({
                            ...row,
                            nextStatus: kind === 'beds'
                              ? row.status === 'AVAILABLE' ? 'MAINTENANCE' : 'AVAILABLE'
                              : row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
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
                        label: 'Delete',
                        run: () => setPending({ ...row, action: 'delete' }),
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
          {pending?.action === 'delete'
            ? 'Delete this catalog record?'
            : pending?.nextStatus === 'ACTIVE'
            ? 'Make this catalog item available?'
            : 'Deactivate catalog record?'}
        </DialogTitle>
        <DialogContent>
          Referenced and operational records remain protected. Historical records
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
