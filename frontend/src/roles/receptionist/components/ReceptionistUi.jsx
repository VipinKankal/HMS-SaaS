import { Badge, EmptyState, ErrorState, LoadingState, Panel } from '../../../shared/components/ui';
import { Link } from 'react-router-dom';

export { Badge, EmptyState, ErrorState, LoadingState, Panel };

export function PageIntro({ title, description, action }) {
  return <div className="flex flex-wrap items-start justify-between gap-3"><div><h1 className="text-2xl font-bold tracking-tight text-slate-900">{title}</h1><p className="mt-1 text-sm text-slate-500">{description}</p></div>{action}</div>;
}

export function Unavailable({ title = 'Not available yet' }) {
  return <Panel><EmptyState title={title} hint="This action has no authorized backend operation available for a receptionist." /></Panel>;
}

export function ActionLink({ to, children, className = '' }) {
  return <Link to={to} className={`inline-flex items-center rounded-lg bg-blue-600 px-3 py-2 text-sm font-semibold text-white hover:bg-blue-700 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:ring-offset-2 ${className}`}>{children}</Link>;
}

export function DataTable({ columns, rows, empty = 'No records found' }) {
  if (!rows?.length) return <EmptyState title={empty} />;
  return <div className="overflow-x-auto"><table className="min-w-full text-left text-sm"><thead className="border-b border-slate-100 bg-slate-50 text-xs uppercase tracking-wide text-slate-500"><tr>{columns.map((c) => <th key={c.label} className="whitespace-nowrap px-4 py-3 font-semibold">{c.label}</th>)}</tr></thead><tbody className="divide-y divide-slate-100">{rows.map((row, index) => <tr key={row.id || index} className="text-slate-700">{columns.map((c) => <td key={c.label} className="whitespace-nowrap px-4 py-3">{c.render ? c.render(row) : row[c.key] ?? '—'}</td>)}</tr>)}</tbody></table></div>;
}
