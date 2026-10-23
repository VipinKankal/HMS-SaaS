import { Building2, CircleOff, Sparkles } from 'lucide-react';
export default function BranchSummaryCards({ items, ownerOperational = false }) {
  const active = ownerOperational
    ? items.filter((item) => item.adminLoggedIn && item.subscription?.status === 'ACTIVE').length
    : items.filter((item) => ['ACTIVE', 'ACTIVATED'].includes(String(item.status || '').toUpperCase())).length;
  const inactive = ownerOperational
    ? items.filter((item) => !item.subscription || item.subscription.status !== 'ACTIVE').length
    : items.filter((item) => String(item.status || '').toUpperCase() === 'INACTIVE').length;
  const requests = ownerOperational
    ? 0
    : items.filter((item) => ['PENDING_APPROVAL', 'PENDING_PAYMENT', 'PAYMENT_FAILED'].includes(String(item.status || '').toUpperCase())).length;
  const cards = [
    { label: 'Active Branches', value: active, icon: Building2, tone: 'text-emerald-700 bg-emerald-50' },
    { label: 'Inactive Branches', value: inactive, icon: CircleOff, tone: 'text-amber-700 bg-amber-50' },
    { label: 'New Branch Requests', value: requests, icon: Sparkles, tone: 'text-violet-700 bg-violet-50' },
  ];
  return <div className="grid gap-4 sm:grid-cols-3">{cards.map((card) => <section key={card.label} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"><div className="flex items-center justify-between"><div><p className="text-sm font-medium text-slate-500">{card.label}</p><p className="mt-2 text-3xl font-bold text-slate-900">{card.value}</p></div><span className={`rounded-xl p-3 ${card.tone}`}><card.icon size={22}/></span></div></section>)}</div>;
}
