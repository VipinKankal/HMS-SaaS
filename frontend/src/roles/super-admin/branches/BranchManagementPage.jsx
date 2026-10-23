import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { RefreshCw } from 'lucide-react';
import { apiClient, unwrapApiResponse } from '../../../api/client';
import BranchCard from './components/BranchCard';
import BranchDetailsDrawer from './components/BranchDetailsDrawer';
import BranchFilters from './components/BranchFilters';
import BranchSummaryCards from './components/BranchSummaryCards';
import BranchTabs from './components/BranchTabs';
import {
  ActivateBranchDialog,
  ClientInterestDialog,
  CompleteVisitDialog,
  ScheduleVisitDialog,
} from './components/BranchActionDialogs';
import { displayStatus } from './components/BranchStatusBadge';

const list = async () => unwrapApiResponse(await apiClient.get('/owner/onboarding/management'));
const schedule = async ({ id, payload }) =>
  unwrapApiResponse(await apiClient.post(`/owner/onboarding/${id}/schedule-visit`, payload));
const complete = async ({ id, payload }) =>
  unwrapApiResponse(await apiClient.post(`/owner/onboarding/${id}/complete-visit`, payload));
const activate = async (id) =>
  unwrapApiResponse(await apiClient.post(`/owner/onboarding/${id}/approve`));
const updateInterest = async ({ id, payload }) =>
  unwrapApiResponse(
    await apiClient.post(`/owner/onboarding/management/${id}/client-interest`, payload),
  );

export default function BranchManagementPage() {
  const client = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const notificationBranchId = searchParams.get('branchId');
  const [tab, setTab] = useState('ALL');
  const [search, setSearch] = useState('');
  const [view, setView] = useState('grid');
  const [details, setDetails] = useState(null);
  const [action, setAction] = useState(null);
  const branches = useQuery({
    queryKey: ['super-admin', 'branch-management'],
    queryFn: list,
    refetchInterval: 5000,
    refetchOnWindowFocus: true,
  });
  useEffect(() => {
    if (!notificationBranchId || !Array.isArray(branches.data)) return;
    const item = branches.data.find((entry) => entry.branchId === notificationBranchId);
    if (!item) return;
    setDetails(item);
    setSearchParams((current) => {
      const next = new URLSearchParams(current);
      next.delete('branchId');
      return next;
    }, { replace: true });
  }, [branches.data, notificationBranchId, setSearchParams]);
  const refresh = () =>
    client.invalidateQueries({ queryKey: ['super-admin', 'branch-management'] });
  const scheduleMutation = useMutation({
    mutationFn: schedule,
    onSuccess: () => {
      refresh();
      setAction(null);
    },
  });
  const completeMutation = useMutation({
    mutationFn: complete,
    onSuccess: () => {
      refresh();
      setAction(null);
    },
  });
  const closeCompletePage = () => {
    completeMutation.reset();
    setAction(null);
  };
  const activateMutation = useMutation({
    mutationFn: activate,
    onSuccess: () => {
      refresh();
      setAction(null);
    },
  });
  const interestMutation = useMutation({
    mutationFn: updateInterest,
    onSuccess: () => {
      refresh();
      setAction(null);
    },
  });
  const filtered = useMemo(
    () =>
      (branches.data || []).filter((item) => {
        const matchesTab = tab === 'ALL' || displayStatus(item) === tab;
        const haystack = [item.branchName, item.hospitalName, item.city, item.state]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        return matchesTab && haystack.includes(search.trim().toLowerCase());
      }),
    [branches.data, search, tab],
  );
  if (action?.type === 'complete') {
    return (
      <CompleteVisitDialog
        item={action.item}
        pending={completeMutation.isPending}
        error={completeMutation.error?.message}
        onSave={(payload) => completeMutation.mutate({ id: action.item.id, payload })}
        onClose={closeCompletePage}
        onClearError={() => completeMutation.reset()}
      />
    );
  }
  return (
    <div className="mx-auto max-w-7xl space-y-6 p-1">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold text-slate-900">Branch Management</h1>
          <p className="mt-2 text-sm text-slate-500">
            Review branch onboarding, required visits and capacity reports.
          </p>
        </div>
        <button
          onClick={() => branches.refetch()}
          disabled={branches.isFetching}
          className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 shadow-sm hover:bg-slate-50"
        >
          <RefreshCw size={16} className={branches.isFetching ? 'animate-spin' : ''} />
          Refresh
        </button>
      </header>
      <BranchSummaryCards items={branches.data || []} />
      <BranchTabs tab={tab} onChange={setTab} />
      <BranchFilters search={search} onSearch={setSearch} view={view} onView={setView} />
      {branches.isLoading && (
        <div className="grid gap-4 md:grid-cols-3">
          {[1, 2, 3].map((key) => (
            <div key={key} className="h-64 animate-pulse rounded-2xl bg-slate-200" />
          ))}
        </div>
      )}
      {branches.isError && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
        >
          {branches.error?.message || 'Unable to load branch management data.'}
        </div>
      )}
      {!branches.isLoading && !branches.isError && !filtered.length && (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center text-sm text-slate-500">
          No branches match the selected view.
        </div>
      )}
      {Boolean(filtered.length) && (
        <div className={view === 'grid' ? 'grid gap-4 md:grid-cols-2 xl:grid-cols-3' : 'space-y-3'}>
          {filtered.map((item) => (
            <BranchCard
              key={item.id}
              item={item}
              onDetails={setDetails}
              onSchedule={(value) => setAction({ type: 'schedule', item: value })}
              onComplete={(value) => {
                completeMutation.reset();
                setAction({ type: 'complete', item: value });
              }}
              onActivate={(value) => setAction({ type: 'activate', item: value })}
              onClientInterest={(value) => setAction({ type: 'client-interest', item: value })}
            />
          ))}
        </div>
      )}
      <BranchDetailsDrawer item={details} onClose={() => setDetails(null)} />
      {action?.type === 'schedule' && (
        <ScheduleVisitDialog
          item={action.item}
          pending={scheduleMutation.isPending}
          error={scheduleMutation.error?.message}
          onSave={(payload) => scheduleMutation.mutate({ id: action.item.id, payload })}
          onClose={() => setAction(null)}
        />
      )}{' '}
      {action?.type === 'complete' && (
        <CompleteVisitDialog
          item={action.item}
          pending={completeMutation.isPending}
          error={completeMutation.error?.message}
          onSave={(payload) => completeMutation.mutate({ id: action.item.id, payload })}
          onClose={closeCompletePage}
          onClearError={() => completeMutation.reset()}
        />
      )}{' '}
      {action?.type === 'activate' && (
        <ActivateBranchDialog
          item={action.item}
          pending={activateMutation.isPending}
          error={activateMutation.error?.message}
          onSave={() => activateMutation.mutate(action.item.id)}
          onClose={() => setAction(null)}
        />
      )}{' '}
      {action?.type === 'client-interest' && (
        <ClientInterestDialog
          pending={interestMutation.isPending}
          error={interestMutation.error?.message}
          onSave={(payload) => interestMutation.mutate({ id: action.item.id, payload })}
          onClose={() => setAction(null)}
        />
      )}
    </div>
  );
}
