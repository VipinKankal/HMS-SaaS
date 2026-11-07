import { useState } from 'react';
import { toast } from 'react-hot-toast';
import { useQueryClient } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';

import {
  Box,
  Card,
  Alert,
  Stack,
  Avatar,
  Drawer,
  Button,
  Dialog,
  TableRow,
  Checkbox,
  TableHead,
  TableBody,
  TableCell,
  TextField,
  Typography,
  DialogTitle,
  DialogContent,
  DialogActions,
} from '@mui/material';


import { matchesSearch } from 'src/components/search/search';
import { usePageSearch } from 'src/components/search/PageSearchContext';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

import { ShiftPlanner } from './ShiftPlanner';
import { downloadCsv } from '../services/csv';
import { can, useAdmin } from './AdminContext';
import { root, modules } from '../constants/modules';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { HmsRowActionsMenu } from './HmsRowActionsMenu';
import { StaffQuickViewDrawer } from './StaffQuickViewDrawer';
import { accessRisk, staffReadiness } from '../services/readiness';
import { read, write, loadList, staffBase, directory } from '../services/adminService';
import { AdminPage, QueryState, StatusChip, SummaryCards } from './AdminPage';

const requestError = (error) =>
  error?.response?.data?.message || error?.message || 'Unable to complete the request.';

const documentBlob = (grant) => {
  if (!grant?.contentBase64) throw new Error('This document has no file content.');
  const binary = atob(grant.contentBase64);
  return new Blob([Uint8Array.from(binary, (char) => char.charCodeAt(0))], {
    type: grant.mimeType || 'application/octet-stream',
  });
};

export function AdminList({ module }) {
  const config = modules[module];
  const { query: pageQuery } = usePageSearch();
  const [params] = useSearchParams();
  const context = useAdmin();
  const { session, api, branch } = context;
  const client = useQueryClient();
  const [weekStart, setWeekStart] = useState(() => {
    const date = new Date();
    date.setDate(date.getDate() - ((date.getDay() + 6) % 7));
    return date.toLocaleDateString('en-CA');
  });
  const filters = {};
  const tableVersion = 0;
  const [confirmation, setConfirmation] = useState(null);
  const [previewDocument, setPreviewDocument] = useState(null);
  const [notification, setNotification] = useState(null);
  const [quickStaff, setQuickStaff] = useState(null);
  const [selectedIds, setSelectedIds] = useState([]);
  const [conflict, setConflict] = useState(null);
  const [auditEvent, setAuditEvent] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const query = useAdminQuery(
    [module, weekStart, filters, params.toString()],
    (ctx) =>
      loadList(ctx.api, ctx.session, ctx.branch, module, {
        weekStart,
        status: params.get('status') || undefined,
        ...filters,
      }),
    config.permission
  );
  const metrics = useAdminQuery(
    ['dashboard'],
    (ctx) => read(ctx.api, '/api/v1/staff/dashboard'),
    'USER_VIEW',
    ['access', 'shifts'].includes(module)
  );
  const directoryQuery = useAdminQuery(
    ['directory-readiness'],
    (ctx) => directory(ctx.api, ctx.session, ctx.branch),
    'USER_VIEW'
  );
  const staffIndex = {};
  (directoryQuery.data || []).forEach((person) => {
    staffIndex[person.id] = person;
  });
  const rows = (query.data || [])
    .filter(
      (row) =>
        !params.get('staffId') ||
        [row.id, row.staffId, row.userId, row.entityId].includes(params.get('staffId'))
    )
    .map((row) => ({
      ...row,
      branchName: branch?.name,
      completedItems: row.checkpoints?.filter((entry) => entry.completed).length,
      totalItems: row.checkpoints?.length,
      checklistStatus:
        row.completionPercent === 100
          ? 'COMPLETED'
          : row.completionPercent > 0
            ? 'IN_PROGRESS'
            : 'PENDING',
      readStatus: row.readAt ? 'Read' : 'Unread',
      id: row.id ?? row.metadataId ?? row.staffId,
      staffName: row.staffName ?? (row.firstName ? `${row.firstName} ${row.lastName}` : undefined),
    }))
    .map((row) => {
      const person = staffIndex[row.staffId || row.userId || row.id] || row;
      const readiness = staffReadiness({ staff: directoryQuery.data || [], checklists: {} }, person);
      return {
        ...row,
        readinessStatus: readiness?.status,
        readinessScore: readiness?.score,
        nextAction: readiness?.nextAction,
        riskIndicator: accessRisk({ staff: directoryQuery.data || [], invitations: [], audit: [] }, person).join(', ') || 'No modeled risk',
        designation: person.designation || undefined,
      };
    })
    .filter((row) =>
      Object.entries(advanced).every(
        ([key, value]) =>
          !value ||
          String(row[key] ?? '')
            .toLowerCase()
            .includes(value.toLowerCase())
      )
    );
  const matchingRows = rows.filter(row => matchesSearch([...config.columns.map(key=>row[key]), row.readinessStatus, row.nextAction, row.riskIndicator], pageQuery));
  const permitted = (permission) => can(session, permission);
  const details = (row) =>
    `${root}/${config.path}/${row.id}${module === 'shifts' ? `?weekStart=${weekStart}` : ''}`;
  const staff = (row) => `${root}/staff/${row.staffId ?? row.userId ?? row.id}`;
  const actions = (row) => {
    const result = [
      {
        label: module === 'directory' ? 'View Profile' : 'View Details',
        to: module === 'notifications' ? undefined : details(row),
        run: module === 'notifications' ? () => setNotification(row) : undefined,
      },
    ];
    if (module === 'directory') result.unshift({ label: 'Quick View', run: () => setQuickStaff(row) });
    if (['directory', 'onboarding', 'access'].includes(module))
      result.push(
        {
          label: 'Edit Staff',
          to: `${root}/staff/${row.id}/edit`,
          allowed: permitted('USER_UPDATE'),
        },
        {
          label: 'Manage Login Access',
          to: `${root}/access/${row.id}/manage`,
          allowed: permitted('USER_UPDATE') || permitted('USER_DISABLE'),
        },
        {
          label: 'Change Department',
          to: root + '/staff/' + row.id + '/department',
          allowed: permitted('USER_UPDATE'),
        },
        {
          label: 'Change Role',
          to: `${root}/staff/${row.id}/role`,
          allowed: permitted('USER_UPDATE'),
        },
        {
          label: 'Assign Shift',
          to: `${root}/shifts/assign?staffId=${row.id}`,
          allowed: permitted('USER_UPDATE'),
        },
        { label: 'Manage Documents', to: `${root}/documents?staffId=${row.id}` },
        { label: 'View Checklist', to: `${root}/checklists/${row.id}` },
        {
          label: 'View Activity History',
          to: `${root}/audit?staffId=${row.id}`,
          allowed: permitted('STAFF_AUDIT_VIEW'),
        }
      );
    if (module === 'onboarding')
      result.push(
        {
          label: 'Continue Onboarding',
          allowed: row.onboardingStatus !== 'COMPLETED',
          to: `${root}/checklists/${row.id}`,
        },
        {
          label: 'View Invitation',
          allowed: !!row.invitationId,
          to: `${root}/invitations/${row.invitationId}`,
        }
      );
    if (module === 'invitations') {
      const mutable = ['PENDING', 'SENT', 'EXPIRED', 'FAILED'].includes(row.status);
      const resendAllowed =
        mutable &&
        (row.resendCount ?? 0) < 10 &&
        (!row.lastSentAt || Date.now() - Date.parse(row.lastSentAt) >= 30000);
      result.push(
        {
          label: 'Resend Invitation',
          allowed: permitted('USER_UPDATE') && mutable,
          disabled: !resendAllowed,
          run: () =>
            setConfirmation({
              label: 'Resend Invitation',
              path: `${staffBase}/invitations/${row.id}/resend`,
            }),
        },
        {
          label: 'Cancel Invitation',
          allowed: permitted('USER_UPDATE') && ['PENDING', 'SENT'].includes(row.status),
          run: () =>
            setConfirmation({
              label: 'Cancel Invitation',
              path: `${staffBase}/invitations/${row.id}/revoke`,
            }),
        },
        { label: 'View Staff', to: staff(row) }
      );
    }
    if (module === 'access')
      result.push(
        {
          label: 'Enable Account',
          allowed:
            permitted('USER_UPDATE') &&
            ['SUSPENDED', 'DISABLED'].includes(row.accountStatus) &&
            row.invitationStatus === 'ACCEPTED',
          to: `${root}/access/${row.id}/manage?action=ACTIVE`,
        },
        {
          label: 'Disable Account',
          allowed: permitted('USER_DISABLE') && row.accountStatus !== 'DISABLED',
          to: `${root}/access/${row.id}/manage?action=DISABLED`,
        }
      );
    if (module === 'audit')
      result.push(
        { label: 'View Activity Details', run: () => setAuditEvent(row) },
        { label: 'View Related Record', allowed: !!row.relatedPath, to: row.relatedPath },
        {
          label: 'View Related Staff',
          allowed: row.module?.startsWith('STAFF'),
          to: `${root}/staff/${row.entityId}`,
        }
      );
    if (module === 'shifts')
      result.push(
        {
          label: 'Resolve Conflict',
          allowed: row.status === 'CONFLICT' || /conflict|overlap|leave/i.test(row.riskIndicator || row.conflictSummary || ''),
          run: () => setConflict(row),
        },
        {
          label: 'Edit Shift',
          to: `${root}/shifts/${row.id}/edit?weekStart=${weekStart}`,
          allowed: permitted('USER_UPDATE') && row.status !== 'CANCELLED',
        },
        {
          label: 'Cancel Assignment',
          allowed: permitted('USER_UPDATE') && row.status !== 'CANCELLED',
          run: () =>
            setConfirmation({
              label: 'Cancel Assignment',
              path: `${staffBase}/shifts/assignments/${row.id}/cancel`,
            }),
        },
        { label: 'View Staff', to: staff(row) }
      );
    if (module === 'documents')
      result.push(
        {
          label: 'Verify / Review',
          to: `${root}/documents/${row.id}/verify`,
          allowed: permitted('USER_UPDATE'),
        },
        {
          label: 'Download Document',
          allowed: permitted('DOCUMENT_VIEW'),
          run: () => download(row),
        },
        { label: 'Preview Document', run: () => setPreviewDocument(row) },
        {
          label: 'Replace Document',
          to: `${root}/documents/upload?staffId=${row.staffId}&replaceId=${row.id}`,
          allowed: permitted('DOCUMENT_UPLOAD'),
        },
        { label: 'View Staff', to: staff(row) }
      );
    if (module === 'checklist')
      result.push(
        {
          label: 'Update Checklist',
          to: `${root}/checklists/${row.id}/edit`,
          allowed: permitted('USER_UPDATE'),
        },
        { label: 'View Staff', to: staff(row) }
      );
    if (
      ['invitations', 'documents', 'checklist', 'shifts'].includes(module) &&
      permitted('STAFF_AUDIT_VIEW')
    )
      result.push({
        label: 'View History',
        to: `${root}/audit?staffId=${row.staffId ?? row.userId ?? row.id}`,
      });
    if (module === 'notifications')
      result.push(
        {
          label: 'Open Related Record',
          allowed: row.relatedPath?.startsWith(root + '/'),
          to: row.relatedPath,
        },
        {
          label: 'Mark Read',
          allowed: !row.readAt,
          run: () =>
            setConfirmation({ label: 'Mark Read', path: `/api/v1/notifications/${row.id}/read` }),
        },
        {
          label: 'Mark Unread',
          allowed: !!row.readAt,
          run: () =>
            setConfirmation({
              label: 'Mark Unread',
              path: '/api/v1/notifications/' + row.id + '/unread',
            }),
        },
        {
          label: 'Clear Notification',
          run: () =>
            setConfirmation({
              label: 'Clear Notification',
              path: `/api/v1/notifications/${row.id}/clear`,
            }),
        }
      );
    return result;
  };
  async function download(row) {
    try {
      setError('');
      const grant = await read(api, `/api/v1/documents/${row.documentId}/download`);
      const url = URL.createObjectURL(documentBlob(grant));
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = grant.fileName || 'document';
      anchor.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (failure) {
      setError(failure?.response?.data?.message || failure?.message || 'Unable to complete the request.');
    }
  }
  async function confirm() {
    if (busy || !confirmation) return;
    setBusy(true);
    try {
      await write(api, 'post', confirmation.path);
      setConfirmation(null);
      toast.success('Action completed.');
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
    } catch (failure) {
      setError(failure?.response?.data?.message || failure?.message || 'Unable to complete the request.');
    } finally {
      setBusy(false);
    }
  }
  const add = ['directory', 'onboarding'].includes(module)
    ? { label: 'Add Staff', path: 'staff/add', permission: 'USER_CREATE' }
    : module === 'shifts'
      ? { label: 'Assign Shift', path: 'shifts/assign', permission: 'USER_UPDATE' }
      : module === 'documents'
        ? { label: 'Upload Document', path: 'documents/upload', permission: 'DOCUMENT_UPLOAD' }
        : null;
  return (
    <AdminPage
      title={config.title}
      permission={config.permission}
      action={
        <Box display="flex" gap={1}>
          <Button onClick={() => query.refetch()}>Refresh</Button>
          {module === 'directory' && (
            <Button
              onClick={() =>
                downloadCsv(
                  'staff-filtered.csv',
                  [...config.labels, 'Readiness'],
                  matchingRows.map((row) => [
                    ...config.columns.map((key) =>
                      Array.isArray(row[key]) ? row[key].join('; ') : row[key]
                    ),
                    row.readinessStatus,
                  ])
                )
              }
            >
              Export Filtered Results CSV
            </Button>
          )}
          {module === 'audit' && permitted('STAFF_AUDIT_EXPORT') && (
            <Button
              onClick={() => {
                setError('Backend audit export API is not yet available.');
              }}
            >
              Export Audit CSV
            </Button>
          )}
          {module === 'shifts' && permitted('USER_UPDATE') && (
            <Button component={Link} to="/hospital-admin/shifts/definitions/add">
              New Shift Definition
            </Button>
          )}
          {['directory', 'shifts'].includes(module) && selectedIds.length > 0 && permitted('USER_UPDATE') && (
            <Button component={Link} to={module === 'shifts' ? `/hospital-admin/shifts/assign?staffIds=${selectedIds.join(',')}&mode=bulk` : '/hospital-admin/staff'}>
              {module === 'shifts' ? `Assign Shift to ${selectedIds.length}` : `Review ${selectedIds.length} Staff`}
            </Button>
          )}
          {add && permitted(add.permission) && (
            <Button component={Link} to={`${root}/${add.path}`} variant="contained">
              {add.label}
            </Button>
          )}
        </Box>
      }
    >
      <QueryState query={query}>
        {module === 'access' && metrics.data && (metrics.data.accessAlerts || metrics.data.suspendedAccounts) > 0 && <Alert severity="error" sx={{ mb: 2 }}>Access &amp; Security Alerts: {metrics.data.accessAlerts || metrics.data.suspendedAccounts} account(s) need review.</Alert>}
        {module === 'audit' && (
          <SummaryCards
            entries={[
              [
                'Total Staff Changes',
                rows.filter((row) => /STAFF|SHIFT|ACCESS|ROLE|DEPARTMENT/.test(row.action)).length,
              ],
              ...['ROLE', 'DEPARTMENT', 'ACCOUNT', 'SHIFT'].map((type) => [
                type + ' Changes',
                rows.filter((row) => row.action?.includes(type)).length,
              ]),
            ]}
          />
        )}
        <SummaryCards
          entries={[
            ['Total Records', matchingRows.length],
            ['Ready', rows.filter((row) => row.readinessStatus === 'READY').length],
            ['Partially Ready', rows.filter((row) => row.readinessStatus === 'PARTIALLY_READY').length],
            ['Not Ready', rows.filter((row) => row.readinessStatus === 'NOT_READY').length],
          ]}
        />
        {module === 'shifts' && <ShiftPlanner weekStart={weekStart} />}
        {error && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {error}
          </Alert>
        )}
        <Card className="admin-section">
          <Box className="admin-toolbar">
            {module === 'shifts' && (
              <TextField
                label="Week starting"
                type="date"
                value={weekStart}
                slotProps={{ inputLabel: { shrink: true } }}
                onChange={(event) => setWeekStart(event.target.value)}
              />
            )}
            {module === 'notifications' && (
              <>
                <Button
                  onClick={() =>
                    setConfirmation({
                      label: 'Mark All Read',
                      path: '/api/v1/notifications/read-all',
                    })
                  }
                >
                  Mark All Read
                </Button>
                <Button
                  onClick={() =>
                    setConfirmation({
                      label: 'Clear All Notifications',
                      path: '/api/v1/notifications/clear-all',
                    })
                  }
                >
                  Clear All
                </Button>
              </>
            )}
          </Box>
          <MinimalsTable key={tableVersion} showSearch={module !== 'directory'} statusColumn={module==='directory'?-1:undefined}>
            <TableHead>
              <TableRow>
                {['directory', 'shifts'].includes(module) && <TableCell padding="checkbox"><Checkbox aria-label="Select all visible" checked={matchingRows.length > 0 && matchingRows.every((row) => selectedIds.includes(row.id))} onChange={(event) => setSelectedIds(event.target.checked ? matchingRows.map((row) => row.id) : [])} /></TableCell>}
                {config.labels.map((label) => (
                  <TableCell key={label}>{label}</TableCell>
                ))}
                {['directory', 'onboarding', 'access'].includes(module) && (
                  <TableCell>
                    {module === 'access' ? 'Risk Indicator' : 'Readiness / Next Action'}
                  </TableCell>
                )}
                {module === 'audit' &&
                  ['Previous Value', 'New Value', 'Change Reason'].map((label) => (
                    <TableCell key={label}>{label}</TableCell>
                  ))}
                {module === 'notifications' && (
                  <>
                    <TableCell>Date Group</TableCell>
                    <TableCell>Priority</TableCell>
                  </>
                )}
                <TableCell>Actions</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {matchingRows.map((row) => (
                <TableRow key={row.id}>
                  {['directory', 'shifts'].includes(module) && <TableCell padding="checkbox"><Checkbox aria-label={`Select ${row.staffName || row.id}`} checked={selectedIds.includes(row.id)} onChange={(event) => setSelectedIds((ids) => event.target.checked ? [...new Set([...ids, row.id])] : ids.filter((id) => id !== row.id))} /></TableCell>}
                  {config.columns.map((column) => (
                    <TableCell key={column}>
                      {/status/i.test(column) ? (
                        <StatusChip value={row[column]} />
                      ) : column === 'staffName' ? (
                        <Box display="flex" alignItems="center" gap={1.5}>
                          <Avatar src={row.photo} sx={{ width: 36, height: 36 }}>
                            {row.staffName?.[0]}
                          </Avatar>
                          <strong>{row.staffName}</strong>
                        </Box>
                      ) : Array.isArray(row[column]) ? (
                        row[column].join(', ')
                      ) : (
                        (row[column] ?? 'Not provided')
                      )}
                    </TableCell>
                  ))}
                  {['directory', 'onboarding', 'access'].includes(module) && (
                    <TableCell>
                      {module === 'access'
                        ? row.riskIndicator
                        : (row.readinessScore ?? 0) +
                          '% ? ' +
                          (row.readinessStatus || 'Not assessed') +
                          ' / ' +
                          (row.nextAction || '')}
                    </TableCell>
                  )}
                  {module === 'audit' &&
                    [row.oldValues, row.newValues, row.reason].map((value, index) => (
                      <TableCell key={index}>
                        {typeof value === 'object'
                          ? JSON.stringify(value)
                          : value || 'Not recorded'}
                      </TableCell>
                    ))}
                  {module === 'notifications' && (
                    <>
                      <TableCell>{new Date(row.createdAt).toLocaleDateString()}</TableCell>
                      <TableCell>{row.priority || 'Not specified'}</TableCell>
                    </>
                  )}
                  <TableCell>
                    <HmsRowActionsMenu actions={actions(row)} />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </MinimalsTable>
        </Card>
      </QueryState>
      <Drawer
        anchor="right"
        open={!!notification}
        onClose={() => setNotification(null)}
        slotProps={{ paper: { sx: { width: { xs: '100%', sm: 520 }, p: 3 } } }}
      >
        <Box display="flex" justifyContent="space-between">
          <Typography variant="h6">Notification Details</Typography>
          <Button onClick={() => setNotification(null)}>Close</Button>
        </Box>
        <Typography variant="h5" sx={{ mt: 3 }}>
          {notification?.title}
        </Typography>
        <Typography sx={{ my: 2 }}>{notification?.body}</Typography>
        <Typography variant="caption">
          {notification?.createdAt && new Date(notification.createdAt).toLocaleString()}
        </Typography>
        <Box sx={{ mt: 3, display: 'flex', gap: 2 }}>
          {!notification?.readAt && (
            <Button
              onClick={async () => {
                try {
                  await write(api, 'post', `/api/v1/notifications/${notification.id}/read`);
                  setNotification({ ...notification, readAt: new Date().toISOString() });
                  toast.success('Notification marked read.');
                } catch (failure) {
                  toast.error(failure?.response?.data?.message || failure?.message || 'Unable to complete the request.');
                }
              }}
            >
              Mark Read
            </Button>
          )}
          {notification?.relatedPath?.startsWith('/hospital-admin/') && (
            <Button
              component={Link}
              to={notification.relatedPath}
              onClick={() => setNotification(null)}
            >
              Open Related Record
            </Button>
          )}
        </Box>
      </Drawer>
      <StaffQuickViewDrawer staff={quickStaff} open={!!quickStaff} onClose={() => setQuickStaff(null)} />
      <Drawer anchor="right" open={!!auditEvent} onClose={() => setAuditEvent(null)} slotProps={{ paper: { sx: { width: { xs: '100%', sm: 480 }, p: 3 } } }}>
        <Typography variant="h6">Administrative Activity Details</Typography>
        <Stack spacing={1} sx={{ mt: 2 }}><Typography><b>Event:</b> {auditEvent?.action || 'Not recorded'}</Typography><Typography><b>Actor:</b> {auditEvent?.actor || 'Not recorded'}</Typography><Typography><b>Timestamp:</b> {auditEvent?.timestamp || 'Not recorded'}</Typography><Typography><b>Branch:</b> {auditEvent?.branchName || branch?.name || 'Assigned branch'}</Typography><Typography><b>Reason:</b> {auditEvent?.reason || 'Not recorded'}</Typography><Typography><b>Changes:</b> {JSON.stringify(auditEvent?.newValues || {})}</Typography><Alert severity="info">Sensitive values are masked.</Alert></Stack>
        <Button sx={{ mt: 2 }} onClick={() => setAuditEvent(null)}>Close</Button>
      </Drawer>
      <Drawer anchor="right" open={!!conflict} onClose={() => setConflict(null)} slotProps={{ paper: { sx: { width: { xs: '100%', sm: 440 }, p: 3 } } }}>
        <Typography variant="h6">Shift Conflict Resolution</Typography>
        <Typography sx={{ mt: 2 }}>{conflict?.staffName || 'Selected assignment'}</Typography>
        <Alert severity="warning" sx={{ mt: 2 }}>{conflict?.conflictSummary || conflict?.riskIndicator || 'This assignment needs review before it can be saved.'}</Alert>
        <Stack direction="row" spacing={1} sx={{ mt: 2 }}><Button component={Link} to={`/hospital-admin/shifts/assign?staffId=${conflict?.userId || conflict?.staffId}`} onClick={() => setConflict(null)}>Correct Assignment</Button><Button onClick={() => setConflict(null)}>Close</Button></Stack>
      </Drawer>
      <Dialog open={!!confirmation} onClose={busy ? undefined : () => setConfirmation(null)}>
        <DialogTitle>{confirmation?.label}?</DialogTitle>
        <DialogContent>
          The backend validates the record state before applying this action.
          {error && <Alert severity="error">{error}</Alert>}
        </DialogContent>
        <DialogActions>
          <Button disabled={busy} onClick={() => setConfirmation(null)}>
            Cancel
          </Button>
          <Button disabled={busy} onClick={confirm}>
            Confirm
          </Button>
        </DialogActions>
      </Dialog>
    </AdminPage>
  );
}
