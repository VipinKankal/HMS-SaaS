import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { RefreshCw, Send, XOctagon } from 'lucide-react';
import { listStaffInvitations, resendStaffInvitation, revokeStaffInvitation } from '../../../api/staff.api';
import { formatDateTime } from '../../../shared/utils/utils';
import {
  Badge,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  LoadingState,
  PageHead,
  Pagination,
  Panel,
  inputClass,
} from '../../../shared/components/ui';

const SIZE = 15;

const STATUS_FILTERS = ['', 'PENDING', 'SENT', 'ACCEPTED', 'REVOKED', 'EXPIRED', 'FAILED'];

export default function InvitationsPage() {
  const queryClient = useQueryClient();
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [confirmTarget, setConfirmTarget] = useState(null);
  const [confirmError, setConfirmError] = useState('');

  const invitations = useQuery({
    queryKey: ['hospital-admin', 'invitations', page, status],
    queryFn: () => listStaffInvitations({ page, size: SIZE, status: status || undefined }),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'invitations'] });
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
  };

  const resendMutation = useMutation({
    mutationFn: (invitationId) => resendStaffInvitation(invitationId),
    onSuccess: () => { setConfirmTarget(null); setConfirmError(''); invalidate(); },
    onError: (err) => setConfirmError(err?.message || 'Unable to resend the invitation.'),
  });

  const revokeMutation = useMutation({
    mutationFn: (invitationId) => revokeStaffInvitation(invitationId),
    onSuccess: () => { setConfirmTarget(null); setConfirmError(''); invalidate(); },
    onError: (err) => setConfirmError(err?.message || 'Unable to revoke the invitation.'),
  });

  const data = invitations.data;
  const rows = data?.content || [];
  const totalPages = Math.max(1, data?.totalPages || 1);
  const busy = resendMutation.isPending || revokeMutation.isPending;

  return (
    <div className="space-y-5">
      <PageHead
        title="Invitations"
        subtitle={data ? `${data.totalElements} invitation${data.totalElements === 1 ? '' : 's'} across your branches` : 'Staff invitation lifecycle'}
        actions={
          <button
            type="button"
            onClick={() => invitations.refetch()}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw size={15} className={invitations.isFetching ? 'animate-spin' : ''} />
            Refresh
          </button>
        }
      />

      <div className="flex flex-wrap items-center gap-3">
        <label className="flex items-center gap-2 text-sm text-slate-600">
          Status
          <select
            value={status}
            onChange={(event) => { setStatus(event.target.value); setPage(0); }}
            className={inputClass + ' mt-0 w-auto min-w-40'}
          >
            {STATUS_FILTERS.map((value) => (
              <option key={value || 'all'} value={value}>
                {value ? value.replaceAll('_', ' ') : 'All statuses'}
              </option>
            ))}
          </select>
        </label>
      </div>

      <Panel>
        {invitations.isLoading && <LoadingState label="Loading invitations…" />}
        {invitations.isError && (
          <ErrorState
            message={invitations.error?.message || 'Unable to load invitations.'}
            onRetry={() => invitations.refetch()}
          />
        )}
        {!invitations.isLoading && !invitations.isError && rows.length === 0 && (
          <EmptyState
            title="No invitations"
            hint="Invitations you send while adding staff will appear here."
          />
        )}
        {rows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Email</th>
                  <th className="px-4 py-2.5">Role</th>
                  <th className="px-4 py-2.5">Status</th>
                  <th className="px-4 py-2.5">Expires</th>
                  <th className="px-4 py-2.5">Resends</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((invitation) => {
                  const expired =
                    invitation.status === 'EXPIRED' ||
                    (invitation.expiresAt && new Date(invitation.expiresAt).getTime() < Date.now());
                  return (
                    <tr key={invitation.id} className="border-b border-slate-100 last:border-0">
                      <td className="px-4 py-3 font-medium text-slate-900">{invitation.email}</td>
                      <td className="px-4 py-3 text-slate-700">
                        {(invitation.roleCode || '').replaceAll('_', ' ') || '—'}
                      </td>
                      <td className="px-4 py-3"><Badge status={invitation.status} /></td>
                      <td className="px-4 py-3 text-xs text-slate-500">{formatDateTime(invitation.expiresAt)}</td>
                      <td className="px-4 py-3 tabular-nums text-slate-700">{invitation.resendCount}</td>
                      <td className="px-4 py-3 text-right">
                        <div className="inline-flex gap-1.5">
                          {['PENDING', 'SENT', 'EXPIRED', 'FAILED'].includes(invitation.status) && (
                            <button
                              type="button"
                              onClick={() => { setConfirmError(''); setConfirmTarget({ invitation, action: 'resend' }); }}
                              className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                            >
                              <Send size={12} />
                              Resend
                            </button>
                          )}
                          {['PENDING', 'SENT', 'EXPIRED', 'FAILED'].includes(invitation.status) && (
                            <button
                              type="button"
                              onClick={() => { setConfirmError(''); setConfirmTarget({ invitation, action: 'revoke' }); }}
                              className="inline-flex items-center gap-1 rounded-lg border border-red-300 px-2.5 py-1 text-xs font-semibold text-red-700 hover:bg-red-50"
                            >
                              <XOctagon size={12} />
                              Revoke
                            </button>
                          )}
                          {expired && invitation.status === 'EXPIRED' && (
                            <span className="px-2 py-1 text-xs text-slate-400">Expired</span>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} totalPages={totalPages} totalElements={data?.totalElements} onPage={setPage} />
      </Panel>

      <ConfirmDialog
        open={Boolean(confirmTarget)}
        danger={confirmTarget?.action === 'revoke'}
        title={confirmTarget?.action === 'revoke' ? 'Revoke invitation' : 'Resend invitation'}
        message={
          confirmTarget
            ? confirmTarget.action === 'revoke'
              ? `${confirmTarget.invitation.email} will no longer be able to accept this invitation.`
              : `A fresh single-use invitation link will be emailed to ${confirmTarget.invitation.email}.`
            : ''
        }
        confirmLabel={confirmTarget?.action === 'revoke' ? 'Revoke' : 'Resend'}
        busy={busy}
        error={confirmError}
        onConfirm={() =>
          confirmTarget.action === 'revoke'
            ? revokeMutation.mutate(confirmTarget.invitation.id)
            : resendMutation.mutate(confirmTarget.invitation.id)
        }
        onCancel={() => { if (!busy) { setConfirmTarget(null); setConfirmError(''); } }}
      />
    </div>
  );
}
