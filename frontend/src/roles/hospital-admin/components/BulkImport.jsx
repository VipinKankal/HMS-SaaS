import { useState } from 'react';
import { Link } from 'react-router-dom';

import {
  Box,
  Alert,
  Button,
  Dialog,
  TableRow,
  TableHead,
  TableBody,
  TableCell,
  DialogTitle,
  DialogContent,
  DialogActions,
} from '@mui/material';

import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

import { useAdmin } from './AdminContext';
import { write } from '../services/adminService';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { parseCsv, downloadCsv } from '../services/csv';
import { saveCatalog } from '../services/catalogService';
import { catalogPath } from '../constants/catalogRoutes';
import { bulkHeaders, validateBulk } from '../services/bulkImport';
import { directory } from '../services/adminService';
import { AdminPage, QueryState, DetailsSection } from './AdminPage';

export function BulkImport({ kind = 'staff' }) {
  const context = useAdmin();
  const permission = kind === 'staff' ? 'USER_CREATE' : 'USER_UPDATE';
  const refQuery = useAdminQuery(
    ['bulk-context', kind],
    async (ctx) => {
      const depts = kind === 'staff' ? await directory(ctx.api, ctx.session, ctx.branch) : [];
      return { departments: depts, catalogs: { wards: [], rooms: [] }, sampleTypes: [], modalities: [] };
    },
    permission
  );
  const [rows, setRows] = useState([]),
    [preview, setPreview] = useState([]),
    [error, setError] = useState(''),
    [confirm, setConfirm] = useState(false),
    [busy, setBusy] = useState(false),
    [done, setDone] = useState(false);
  const headers = bulkHeaders(kind);
  async function run() {
    if (busy) return;
    setBusy(true);
    setConfirm(false);
    const results = [];
    try {
      const current = validateBulk(
        rows,
        kind,
        refQuery.data || { departments: [], catalogs: { wards: [], rooms: [] }, sampleTypes: [], modalities: [] },
        context.branch.id
      );
      for (const entry of current) {
        if (entry.error) {
          results.push(entry);
          continue;
        }
        try {
          if (kind === 'staff')
            await write(context.api, 'post', '/api/v1/staff/onboarding', entry.value);
          else await saveCatalog(context.api, context.session, context.branch, kind, entry.value);
          results.push({ ...entry, status: 'IMPORTED' });
        } catch (failure) {
          results.push({ ...entry, status: 'FAILED', error: failure.message });
        }
      }
      setPreview(results);
      setDone(true);
      await refQuery.refetch();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <AdminPage
      title={kind === 'staff' ? 'Bulk Staff Onboarding' : 'Bulk Catalog Management'}
      permission={permission}
    >
      <QueryState query={refQuery}>
        <Alert severity="info">
          Use exact template headers. Existing records, pricing and account
          activation remain protected by backend validation. For packages, includedServices is a JSON array of existing
          service references.
        </Alert>
        <DetailsSection
          title="Reference IDs for CSV"
          value={
            refQuery.data
              ? {
                  departments: refQuery.data.departments.map((row) => ({
                    id: row.id,
                    name: row.name,
                  })),
                  ...(kind === 'rooms'
                    ? {
                        wards: refQuery.data.catalogs.wards.map((row) => ({
                          id: row.id,
                          name: row.name,
                        })),
                      }
                    : {}),
                  ...(kind === 'beds'
                    ? {
                        rooms: refQuery.data.catalogs.rooms.map((row) => ({
                          id: row.id,
                          number: row.roomNumber,
                        })),
                      }
                    : {}),
                  ...(kind === 'laboratory' ? { sampleTypes: refQuery.data.sampleTypes } : {}),
                  ...(kind === 'radiology' ? { modalities: refQuery.data.modalities } : {}),
                }
              : {}
          }
        />
        {error && <Alert severity="error">{error}</Alert>}
        <Box className="admin-toolbar">
          <Button onClick={() => downloadCsv(kind + '-template.csv', headers, [])}>
            Download Template
          </Button>
          <Button component="label" disabled={busy}>
            Upload CSV
            <input
              hidden
              type="file"
              accept=".csv,text/csv"
              onChange={async (event) => {
                try {
                  const file = event.target.files?.[0];
                  if (!file) return;
                  if (file.size > 1024 * 1024) throw new Error('CSV limit is 1 MB.');
                  const parsed = parseCsv(await file.text());
                  if (parsed.length > 500) throw new Error('Maximum 500 rows per import.');
                  setRows(parsed);
                  setPreview([]);
                  setDone(false);
                  setError('');
                } catch (failure) {
                  setError(failure.message);
                }
                event.target.value = '';
              }}
            />
          </Button>
          <Button
            disabled={!rows.length || busy || done}
            onClick={() => {
              setPreview(validateBulk(rows, kind, refQuery.data, context.branch.id));
              setError('');
            }}
          >
            Validate All
          </Button>
          <Button
            disabled={!preview.some((row) => row.error) || done}
            onClick={() => {
              setRows(preview.filter((row) => !row.error).map((row) => row.source));
              setPreview([]);
            }}
          >
            Remove Invalid Rows
          </Button>
          <Button
            disabled={!preview.length || preview.some((row) => row.error) || busy || done}
            onClick={() => setConfirm(true)}
          >
            Confirm Import
          </Button>
          <Button
            onClick={() =>
              downloadCsv(
                kind + '-errors.csv',
                ['Row', 'Status', 'Error'],
                preview.filter((row) => row.error).map((row) => [row.row, row.status, row.error])
              )
            }
          >
            Download Error Report
          </Button>
          <Button
            component={Link}
            to={kind === 'staff' ? '/hospital-admin/onboarding' : catalogPath(kind)}
          >
            Cancel
          </Button>
        </Box>
        <MinimalsTable>
          <TableHead>
            <TableRow>
              {['Row', ...headers, 'Validation / Result', 'Error'].map((label) => (
                <TableCell key={label}>{label}</TableCell>
              ))}
            </TableRow>
          </TableHead>
          <TableBody>
            {(preview.length
              ? preview
              : rows.map((source, index) => ({ source, row: index + 1, status: 'NOT VALIDATED' }))
            ).map((entry) => (
              <TableRow key={entry.row}>
                <TableCell>{entry.row}</TableCell>
                {headers.map((key) => (
                  <TableCell key={key}>{entry.source[key]}</TableCell>
                ))}
                <TableCell>{entry.status}</TableCell>
                <TableCell>{entry.error}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </MinimalsTable>
        <Dialog open={confirm} onClose={() => setConfirm(false)}>
          <DialogTitle>Confirm import?</DialogTitle>
          <DialogContent>
            {preview.length} validated rows will be imported through backend APIs.
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setConfirm(false)}>Cancel</Button>
            <Button onClick={run}>Import Validated Rows</Button>
          </DialogActions>
        </Dialog>
      </QueryState>
    </AdminPage>
  );
}
