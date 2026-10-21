import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ClipboardCheck, RefreshCw } from 'lucide-react';
import {
  getStaffChecklist,
  getStaffDirectory,
  getStaffOnboardingSummary,
  updateStaffChecklist,
} from '../../../api/staff.api';
import {
  Badge,
  ErrorState,
  LoadingState,
  PageHead,
  Panel,
  ProgressBar,
} from '../../../shared/components/ui';

function ChecklistCard({ checklist, onToggle, busyKey }) {
  return (
    <Panel title="Onboarding checklist" description="Derived checkpoints update automatically; the orientation task is manual.">
      <div className="space-y-4 px-4 py-4">
        <ProgressBar percent={checklist.completionPercent} />
        <ul className="divide-y divide-slate-100">
          {(checklist.checkpoints || []).map((checkpoint) => {
            const toggleable = checkpoint.key === 'ORIENTATION_COMPLETED' && !checkpoint.derived;
            return (
              <li key={checkpoint.key} className="flex flex-wrap items-center justify-between gap-3 py-3">
                <div className="min-w-0">
                  <p className="text-sm font-medium text-slate-800">{checkpoint.label}</p>
                  <p className="text-xs text-slate-400">
                    {checkpoint.derived ? 'Derived from authoritative records' : 'Manual task'}
                    {checkpoint.completedAt ? ` · completed ${new Date(checkpoint.completedAt).toLocaleString()}` : ''}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <Badge status={checkpoint.completed ? 'COMPLETED' : 'PENDING'}>
                    {checkpoint.completed ? 'Done' : 'Pending'}
                  </Badge>
                  {toggleable && (
                    <button
                      type="button"
                      disabled={busyKey === checkpoint.key}
                      onClick={() => onToggle(checkpoint.key, !checkpoint.completed)}
                      className={
                        checkpoint.completed
                          ? 'rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-600 hover:bg-slate-50 disabled:opacity-50'
                          : 'rounded-lg border border-emerald-300 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50 disabled:opacity-50'
                      }
                    >
                      {busyKey === checkpoint.key
                        ? 'Saving…'
                        : checkpoint.completed
                          ? 'Mark incomplete'
                          : 'Mark complete'}
                    </button>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      </div>
    </Panel>
  );
}

function SummaryCard({ summary }) {
  if (!summary) return null;
  return (
    <Panel title="Progress summary" description="Derived from the same authoritative records">
      <div className="px-4 py-4">
        <ProgressBar percent={summary.completionPercent} />
        <ul className="mt-4 space-y-1.5">
          {(summary.checkpoints || []).map((checkpoint) => (
            <li key={checkpoint.key} className="flex items-center justify-between text-sm">
              <span className={checkpoint.completed ? 'text-slate-700' : 'text-slate-500'}>{checkpoint.label}</span>
              <Badge status={checkpoint.completed ? 'COMPLETED' : 'PENDING'}>
                {checkpoint.completed ? 'Done' : 'Pending'}
              </Badge>
            </li>
          ))}
        </ul>
      </div>
    </Panel>
  );
}

export default function ChecklistPage() {
  const queryClient = useQueryClient();
  const [staffId, setStaffId] = useState('');
  const [busyKey, setBusyKey] = useState('');
  const [error, setError] = useState('');

  const staff = useQuery({
    queryKey: ['hospital-admin', 'checklist-staff'],
    queryFn: () => getStaffDirectory({ page: 0, size: 100 }),
  });

  const checklist = useQuery({
    queryKey: ['hospital-admin', 'checklist', staffId],
    queryFn: () => getStaffChecklist(staffId),
    enabled: Boolean(staffId),
  });

  const summary = useQuery({
    queryKey: ['hospital-admin', 'onboarding-summary', staffId],
    queryFn: () => getStaffOnboardingSummary(staffId),
    enabled: Boolean(staffId),
  });

  const mutation = useMutation({
    mutationFn: ({ task, completed }) =>
      updateStaffChecklist(staffId, { task: task === 'ORIENTATION_COMPLETED' ? 'ORIENTATION' : task, completed }),
    onSuccess: () => {
      setError('');
      setBusyKey('');
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'checklist', staffId] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'onboarding-summary', staffId] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
    },
    onError: (err) => {
      setBusyKey('');
      setError(err?.message || 'Unable to update the checklist.');
    },
  });

  const staffRows = staff.data?.content || [];

  const toggle = (task, completed) => {
    setError('');
    setBusyKey(task);
    mutation.mutate({ task, completed });
  };

  return (
    <div className="space-y-5">
      <PageHead
        title="Onboarding Checklist"
        subtitle="Track and complete onboarding tasks for each staff member."
        actions={
          <button
            type="button"
            onClick={() => { checklist.refetch(); summary.refetch(); }}
            disabled={!staffId}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
          >
            <RefreshCw size={15} className={checklist.isFetching ? 'animate-spin' : ''} />
            Refresh
          </button>
        }
      />

      <div className="flex flex-wrap items-center gap-3">
        <label className="flex items-center gap-2 text-sm text-slate-600">
          Staff member
          <select
            value={staffId}
            onChange={(event) => { setStaffId(event.target.value); setError(''); }}
            className="mt-0 w-auto min-w-60 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-blue-500 focus:outline-none focus:ring-1 focus:ring-blue-500"
          >
            <option value="">Select staff member</option>
            {staffRows.map((member) => (
              <option key={member.id} value={member.id}>
                {member.firstName} {member.lastName} — {member.email}
              </option>
            ))}
          </select>
        </label>
        <span className="flex items-center gap-1.5 text-xs text-slate-500">
          <ClipboardCheck size={14} className="text-slate-400" />
          Manual checkpoints can be toggled; derived ones are read-only.
        </span>
      </div>

      {error && (
        <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
      )}

      {!staffId && (
        <Panel>
          <p className="px-4 py-8 text-center text-sm text-slate-500">Select a staff member to view their checklist.</p>
        </Panel>
      )}

      {staffId && checklist.isLoading && <LoadingState label="Loading checklist…" />}
      {staffId && checklist.isError && (
        <ErrorState message={checklist.error?.message || 'Unable to load the checklist.'} onRetry={() => checklist.refetch()} />
      )}
      {staffId && checklist.data && (
        <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
          <ChecklistCard checklist={checklist.data} onToggle={toggle} busyKey={busyKey} />
          {summary.isLoading && <LoadingState label="Loading summary…" />}
          {summary.data && <SummaryCard summary={summary.data} />}
        </div>
      )}
    </div>
  );
}
