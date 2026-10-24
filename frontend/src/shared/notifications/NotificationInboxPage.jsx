import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { CheckCheck, RefreshCw, Trash2 } from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { notificationApi } from '../../api/notification.api';
import { notificationKeys, useNotificationCenter } from './useNotifications';
import OwnerOnboardingNotificationActions from '../../roles/hospital-owner/management/OwnerOnboardingNotificationActions';

function branchNotificationTarget(item, pathname) {
  if (!String(item.eventType || '').startsWith('BRANCH_') || !item.branchId) return null;
  const eventType = String(item.eventType || '');
  if (pathname.startsWith('/super-admin')) {
    return { pathname: '/super-admin/branch-requests', state: { branchId: item.branchId } };
  }
  const ownerAction = ['BRANCH_APPROVED', 'BRANCH_ADMIN_INVITE_AVAILABLE', 'BRANCH_PLAN_RECOMMENDED'].includes(eventType);
  // The Owner Alerts inbox is organization-wide and intentionally has no branch
  // filter, so notification navigation should not append an unused branchId.
  if (eventType === 'BRANCH_PLAN_RECOMMENDED') return '/hospital-owner/branches';
  return ownerAction ? '/hospital-owner/notifications' : '/hospital-owner/branches';
}

export default function NotificationInboxPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const center = useNotificationCenter();
  const [page, setPage] = useState(0);
  const [filter, setFilter] = useState('ALL');
  const [ownerActionNotificationIds, setOwnerActionNotificationIds] = useState([]);
  const isOwnerInbox = location.pathname.startsWith('/hospital-owner/');
  const unreadOnly = filter === 'UNREAD';
  const inbox = useQuery({
    queryKey: notificationKeys.list(center.scope, page, unreadOnly),
    queryFn: () => notificationApi.list({ page, size: 20, unreadOnly }),
    refetchInterval: 30_000,
    refetchOnWindowFocus: true,
  });
  const result = inbox.data;
  const pages = result?.totalPages || 0;

  return (
    <main className="mx-auto w-full max-w-5xl px-4 py-6 sm:px-6 lg:px-8">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Notifications</h1>
          <p className="mt-1 text-sm text-slate-600">Your account’s authorized notification history.</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button type="button" onClick={() => inbox.refetch()} className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium"><RefreshCw size={15} />Refresh</button>
          <button type="button" disabled={!center.count || center.markAllRead.isPending} onClick={() => center.markAllRead.mutate()} className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium disabled:opacity-50"><CheckCheck size={15} />Mark all read</button>
          <button type="button" disabled={center.clearAll.isPending || !(result?.totalElements)} onClick={() => center.clearAll.mutate()} className="inline-flex items-center gap-2 rounded-lg border border-red-200 px-3 py-2 text-sm font-medium text-red-700 disabled:opacity-50"><Trash2 size={15} />Clear all</button>
        </div>
      </div>

      <section className="mt-5 overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        <div className="flex items-center justify-between border-b border-slate-100 px-4 py-3">
          <div className="flex gap-2">
            <button type="button" onClick={() => { setFilter('ALL'); setPage(0); }} aria-pressed={filter === 'ALL'} className={`rounded-lg px-3 py-1.5 text-sm ${filter === 'ALL' ? 'bg-blue-600 font-semibold text-white' : 'text-slate-600 hover:bg-slate-100'}`}>All</button>
            <button type="button" onClick={() => { setFilter('UNREAD'); setPage(0); }} aria-pressed={filter === 'UNREAD'} className={`rounded-lg px-3 py-1.5 text-sm ${filter === 'UNREAD' ? 'bg-blue-600 font-semibold text-white' : 'text-slate-600 hover:bg-slate-100'}`}>Unread</button>
          </div>
          <span className="text-xs text-slate-500">{result?.totalElements ?? 0} notifications</span>
        </div>
        {inbox.isLoading && <p className="p-6 text-sm text-slate-500">Loading notifications…</p>}
        {inbox.isError && <div className="p-6 text-sm text-red-700">Notifications could not be loaded. <button type="button" onClick={() => inbox.refetch()} className="font-semibold underline">Retry</button></div>}
        {isOwnerInbox && <OwnerOnboardingNotificationActions notifications={result?.content || []} onActionCountChange={setOwnerActionNotificationIds} onMarkRead={(id) => center.markRead.mutate(id)} onClear={(id) => center.clearOne.mutate(id)} />}
        {!inbox.isLoading && !inbox.isError && !(result?.content || []).length && <p className="p-8 text-center text-sm text-slate-500">No {unreadOnly ? 'unread ' : ''}notifications.</p>}
        {(result?.content || []).filter((item) => !ownerActionNotificationIds.includes(item.id)).map((item) => {
          const target = branchNotificationTarget(item, location.pathname);
          return (
            <article key={item.id} className={`border-b border-slate-100 p-4 sm:p-5 ${!item.readAt ? 'bg-blue-50/40' : ''}`}>
              <div className="flex items-start gap-3">
                <span aria-hidden="true" className={`mt-1.5 h-2.5 w-2.5 rounded-full ${item.readAt ? 'bg-slate-200' : 'bg-blue-600'}`} />
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1">
                    {target ? <button type="button" onClick={() => { if (!item.readAt) center.markRead.mutate(item.id); navigate(target); }} className="text-left font-semibold text-blue-700 hover:underline">{item.title || item.eventType || 'Notification'}</button> : <h2 className="font-semibold text-slate-900">{item.title || item.eventType || 'Notification'}</h2>}
                    <time className="text-xs text-slate-500" dateTime={item.createdAt}>{item.createdAt ? new Date(item.createdAt).toLocaleString() : '—'}</time>
                  </div>
                  <p className="mt-1 whitespace-pre-wrap text-sm leading-6 text-slate-600">{item.body || 'No notification details were provided.'}</p>
                  <p className="mt-2 text-xs text-slate-400">{item.eventType || 'IN_APP'} · {item.readAt ? 'Read' : 'Unread'}</p>
                </div>
                <div className="flex shrink-0 items-start gap-1">
                  {!item.readAt && <button type="button" onClick={() => center.markRead.mutate(item.id)} aria-label="Mark as read" title="Mark as read" className="rounded-lg p-2 text-blue-700 hover:bg-blue-100"><CheckCheck size={17} /></button>}
                  <button type="button" onClick={() => center.clearOne.mutate(item.id)} aria-label="Clear notification" title="Clear notification" disabled={center.clearOne.isPending} className="rounded-lg p-2 text-slate-500 hover:bg-red-50 hover:text-red-700 disabled:opacity-50"><Trash2 size={17} /></button>
                </div>
              </div>
            </article>
          );
        })}
        <div className="flex items-center justify-between gap-3 p-4">
          <span className="text-sm text-slate-500">Page {pages ? page + 1 : 0} of {pages}</span>
          <div className="flex gap-2">
            <button type="button" disabled={page <= 0 || inbox.isFetching} onClick={() => setPage((value) => value - 1)} className="rounded-lg border px-3 py-1.5 text-sm disabled:opacity-40">Previous</button>
            <button type="button" disabled={!pages || page + 1 >= pages || inbox.isFetching} onClick={() => setPage((value) => value + 1)} className="rounded-lg border px-3 py-1.5 text-sm disabled:opacity-40">Next</button>
          </div>
        </div>
      </section>
    </main>
  );
}
