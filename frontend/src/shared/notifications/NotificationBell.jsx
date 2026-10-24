import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bell, CheckCheck, ExternalLink, LoaderCircle, RefreshCw, Trash2 } from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { notificationApi } from '../../api/notification.api';
import { notificationKeys, useNotificationCenter } from './useNotifications';

function timeLabel(value) {
  if (!value) return 'Just now';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? 'Recently' : new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

function branchTarget(item, inboxPath) {
  if (!String(item.eventType || '').startsWith('BRANCH_') || !item.branchId) return null;
  const eventType = String(item.eventType || '');
  const isSuperAdminInbox = String(inboxPath).startsWith('/super-admin');
  const ownerAction = ['BRANCH_APPROVED', 'BRANCH_ADMIN_INVITE_AVAILABLE', 'BRANCH_PLAN_RECOMMENDED'].includes(eventType);
  const base = isSuperAdminInbox
    ? '/super-admin/branch-requests'
    : eventType === 'BRANCH_PLAN_RECOMMENDED' ? '/hospital-owner/branches'
      : ownerAction ? '/hospital-owner/notifications' : '/hospital-owner/branches';
  // Owner notifications are organization-wide; the Alerts route does not use a
  // branch filter. Keep branch IDs out of Owner URLs. Super Admin branch review
  // still consumes the branchId query parameter to focus the requested branch.
  return isSuperAdminInbox ? { pathname: base, state: { branchId: item.branchId } } : base;
}

export default function NotificationBell({ className = '', inboxPath = 'notifications' }) {
  const navigate = useNavigate();
  const center = useNotificationCenter();
  const [open, setOpen] = useState(false);
  const [unreadOnly, setUnreadOnly] = useState(false);
  const bellButtonRef = useRef(null);
  const items = useQuery({
    queryKey: notificationKeys.list(center.scope, 0, unreadOnly, 8),
    queryFn: () => notificationApi.list({ page: 0, size: 8, unreadOnly }),
    enabled: open,
    staleTime: 0,
  });
  const count = center.count;
  const viewAll = () => { setOpen(false); navigate(inboxPath); };
  const markAll = async () => { await center.markAllRead.mutateAsync(); };
  const clear = async () => { await center.clearAll.mutateAsync(); };

  useEffect(() => {
    if (!open) return undefined;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        setOpen(false);
        bellButtonRef.current?.focus();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [open]);

  return <div className={`relative ${className}`}>
    <button ref={bellButtonRef} type="button" aria-label={`Notifications${count ? `, ${count} unread` : ''}`} aria-haspopup="dialog" aria-expanded={open} onClick={() => setOpen((value) => !value)} className="relative inline-flex h-10 w-10 items-center justify-center rounded-lg text-slate-600 hover:bg-slate-100 focus-visible:outline focus-visible:outline-2 focus-visible:outline-blue-600">
      <Bell size={19}/>{count > 0 && <span className="absolute -right-1 -top-1 min-w-5 rounded-full bg-red-600 px-1 text-center text-[10px] font-bold leading-5 text-white">{count > 99 ? '99+' : count}</span>}
    </button>
    {open && <>
      <button type="button" aria-label="Close notifications" className="fixed inset-0 z-40 cursor-default" onClick={() => setOpen(false)}/>
      <section role="dialog" aria-label="Notifications" className="absolute right-0 z-50 mt-2 w-[min(24rem,calc(100vw-1.5rem))] overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xl">
        <header className="flex items-center justify-between border-b border-slate-100 px-4 py-3"><div><h2 className="font-semibold text-slate-900">Notifications</h2><p className="text-xs text-slate-500">{count} unread</p></div><button type="button" onClick={() => items.refetch()} aria-label="Refresh notifications" className="rounded-md p-2 text-slate-500 hover:bg-slate-100"><RefreshCw size={16}/></button></header>
        <div className="flex items-center justify-between border-b border-slate-100 px-4 py-2"><div className="flex gap-1"><button type="button" onClick={() => setUnreadOnly(false)} aria-pressed={!unreadOnly} className={`rounded-md px-2.5 py-1 text-xs ${!unreadOnly ? 'bg-blue-50 font-semibold text-blue-700' : 'text-slate-600'}`}>All</button><button type="button" onClick={() => setUnreadOnly(true)} aria-pressed={unreadOnly} className={`rounded-md px-2.5 py-1 text-xs ${unreadOnly ? 'bg-blue-50 font-semibold text-blue-700' : 'text-slate-600'}`}>Unread</button></div><div className="flex gap-2"><button type="button" title="Mark all as read" onClick={markAll} disabled={!count || center.markAllRead.isPending} className="rounded p-1.5 text-slate-500 hover:bg-slate-100 disabled:opacity-40"><CheckCheck size={16}/></button><button type="button" title="Clear all notifications" onClick={clear} disabled={center.clearAll.isPending || (!count && !items.data?.totalElements)} className="rounded p-1.5 text-slate-500 hover:bg-red-50 hover:text-red-700 disabled:opacity-40"><Trash2 size={16}/></button></div></div>
        <div className="max-h-[min(26rem,60vh)] overflow-y-auto">
          {items.isLoading && <p className="flex items-center gap-2 p-5 text-sm text-slate-500"><LoaderCircle size={16} className="animate-spin"/>Loading notifications…</p>}
          {items.isError && <div className="p-5 text-sm text-red-700"><p>Could not load notifications.</p><button type="button" onClick={() => items.refetch()} className="mt-2 inline-flex items-center gap-1 font-semibold"><RefreshCw size={14}/> Retry</button></div>}
          {!items.isLoading && !items.isError && !(items.data?.content || []).length && <p className="p-6 text-center text-sm text-slate-500">No {unreadOnly ? 'unread ' : ''}notifications.</p>}
          {(items.data?.content || []).map((item) => { const target = branchTarget(item, inboxPath); return <article key={item.id} className={`border-b border-slate-100 px-4 py-3 ${!item.readAt ? 'bg-blue-50/60' : ''}`}><div className="flex items-start gap-2"><span className={`mt-1.5 h-2 w-2 shrink-0 rounded-full ${item.readAt ? 'bg-transparent' : 'bg-blue-600'}`}/><div className="min-w-0 flex-1">{target ? <button type="button" onClick={() => { center.markRead.mutate(item.id); setOpen(false); navigate(target); }} className="text-left text-sm font-semibold text-blue-700 hover:underline">{item.title || item.eventType || 'Notification'}</button> : <p className="text-sm font-semibold text-slate-900">{item.title || item.eventType || 'Notification'}</p>}<p className="mt-1 whitespace-pre-wrap text-sm text-slate-600">{item.body || 'No details were provided.'}</p><time className="mt-2 block text-xs text-slate-400" dateTime={item.createdAt}>{timeLabel(item.createdAt)}</time></div><div className="flex shrink-0 items-start gap-1">{!item.readAt && <button type="button" aria-label="Mark as read" title="Mark as read" onClick={() => center.markRead.mutate(item.id)} className="rounded p-1.5 text-blue-700 hover:bg-blue-100"><CheckCheck size={15}/></button>}<button type="button" aria-label="Clear notification" title="Clear notification" onClick={() => center.clearOne.mutate(item.id)} disabled={center.clearOne.isPending} className="rounded p-1.5 text-slate-500 hover:bg-red-50 hover:text-red-700 disabled:opacity-50"><Trash2 size={15}/></button></div></div></article>; })}
        </div>
        <footer className="flex flex-wrap items-center justify-between gap-2 px-4 py-3"><button type="button" onClick={viewAll} className="inline-flex items-center gap-2 text-sm font-semibold text-blue-700 hover:text-blue-800">View all <ExternalLink size={14}/></button><button type="button" onClick={() => setOpen(false)} className="text-sm text-slate-500 hover:text-slate-800">Close</button></footer>
      </section>
    </>}
  </div>;
}
