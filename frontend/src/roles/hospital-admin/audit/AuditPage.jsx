import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Download, History, RefreshCw } from 'lucide-react';
import { getStaffAudit } from '../../../api/staff.api';
import { formatDateTime } from '../../../shared/utils/utils';
import {
  Badge,
  EmptyState,
  ErrorState,
  LoadingState,
  PageHead,
  Pagination,
  Panel,
  inputClass,
} from '../../../shared/components/ui';

const SIZE = 20;

const MODULES = [
  'STAFF',
  'STAFF_CHECKLIST',
  'STAFF_DOCUMENT',
  'STAFF_INVITATION',
  'STAFF_SHIFT',
  'AUTH',
  'RBAC',
];

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

export default function AuditPage() {
  const [page, setPage] = useState(0);
  const [filters, setFilters] = useState({ branchId: '', from: '', to: '', module: '', action: '' });
  const [dateError, setDateError] = useState('');

  const set = (key) => (event) => {
    const value = event.target.value;
    setFilters((prev) => ({ ...prev, [key]: value }));
    setPage(0);
    if (key === 'from' || key === 'to') {
      const next = { ...filters, [key]: value };
      if (DATE_RE.test(next.from) && DATE_RE.test(next.to) && next.from > next.to) {
        setDateError('The start date must be on or before the end date.');
      } else {
        setDateError('');
      }
    }
  };

  const audit = useQuery({
    queryKey: ['hospital-admin', 'audit', page, filters],
    queryFn: () =>
      getStaffAudit({
        page,
        size: SIZE,
        branchId: filters.branchId || undefined,
        from: filters.from || undefined,
        to: filters.to || undefined,
        module: filters.module || undefined,
        action: filters.action || undefined,
      }),
    retry: false,
  });

  const data = audit.data;
  const rows = data?.content || [];
  const totalPages = Math.max(1, data?.totalPages || 1);

  const reset = () => {
    setFilters({ branchId: '', from: '', to: '', module: '', action: '' });
    setDateError('');
    setPage(0);
  };

  const exportCsv = () => {
    const header = ['timestamp', 'module', 'action', 'entityType', 'entityId', 'branchId'];
    const lines = rows.map((row) =>
      [row.timestamp, row.module, row.action, row.entityType, row.entityId, row.branchId]
        .map((value) => `"${String(value ?? '').replaceAll('"', '""')}"`)
        .join(',')
    );
    const blob = new Blob([[header.join(','), ...lines].join('\n')], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = `staff-audit-page-${page + 1}.csv`;
    anchor.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-5">
      <PageHead
        title="Activity & Audit"
        subtitle="Branch-scoped staff audit history (STAFF_AUDIT_VIEW)."
        actions={
          <>
            <button
              type="button"
              onClick={exportCsv}
              disabled={rows.length === 0}
              className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
            >
              <Download size={15} />
              Export page CSV
            </button>
            <button
              type="button"
              onClick={() => audit.refetch()}
              className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              <RefreshCw size={15} className={audit.isFetching ? 'animate-spin' : ''} />
              Refresh
            </button>
          </>
        }
      />

      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
        <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
          From
          <input type="date" value={filters.from} onChange={set('from')} className={inputClass} />
        </label>
        <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
          To
          <input type="date" value={filters.to} onChange={set('to')} className={inputClass} />
        </label>
        <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
          Module
          <select value={filters.module} onChange={set('module')} className={inputClass}>
            <option value="">All modules</option>
            {MODULES.map((module) => (
              <option key={module} value={module}>{module}</option>
            ))}
          </select>
        </label>
        <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
          Action
          <input
            value={filters.action}
            onChange={set('action')}
            placeholder="e.g. STAFF_PROFILE_UPDATED"
            className={inputClass}
          />
        </label>
        <div className="flex items-end gap-2">
          <button
            type="button"
            onClick={audit.refetch}
            disabled={Boolean(dateError)}
            className="flex-1 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            Apply
          </button>
          <button
            type="button"
            onClick={reset}
            className="rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            Reset
          </button>
        </div>
      </div>

      {dateError && (
        <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{dateError}</p>
      )}

      <Panel
        description="Scoped to your assigned branches; global audit access is never granted to hospital administrators."
        actions={
          <span className="flex items-center gap-1.5 text-xs font-semibold text-slate-400">
            <History size={13} />
            Page {page + 1} of {totalPages}
          </span>
        }
      >
        {audit.isLoading && <LoadingState label="Loading audit history…" />}
        {audit.isError && (
          <ErrorState
            message={audit.error?.message || 'Unable to load the audit history.'}
            onRetry={() => audit.refetch()}
          />
        )}
        {!audit.isLoading && !audit.isError && rows.length === 0 && (
          <EmptyState title="No audit entries" hint="No staff activity matches the current filters." />
        )}
        {rows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">When</th>
                  <th className="px-4 py-2.5">Module</th>
                  <th className="px-4 py-2.5">Action</th>
                  <th className="px-4 py-2.5">Entity</th>
                  <th className="px-4 py-2.5">Request</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((entry) => (
                  <tr key={entry.id} className="border-b border-slate-100 last:border-0">
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-600">{formatDateTime(entry.timestamp)}</td>
                    <td className="px-4 py-3">
                      <Badge status="SENT">{entry.module || '—'}</Badge>
                    </td>
                    <td className="px-4 py-3 font-medium text-slate-800">{entry.action}</td>
                    <td className="px-4 py-3 text-xs text-slate-500">
                      {entry.entityType || '—'}
                      {entry.entityId ? ` · ${String(entry.entityId).slice(0, 8)}…` : ''}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-400">
                      {entry.requestId ? `${String(entry.requestId).slice(0, 8)}…` : '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <Pagination page={page} totalPages={totalPages} totalElements={data?.totalElements} onPage={setPage} />
      </Panel>
    </div>
  );
}
