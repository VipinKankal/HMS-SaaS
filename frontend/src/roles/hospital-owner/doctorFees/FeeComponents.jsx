import { useState } from 'react';
import { input, button, money, dateTime } from './feePresentation';

export function FeeTable({ headings, children }) {
  return <div className="overflow-x-auto rounded-xl border border-slate-200"><table className="w-full text-left text-sm"><thead className="bg-slate-100"><tr>{headings.map((h) => <th key={h} className="whitespace-nowrap p-3">{h}</th>)}</tr></thead><tbody className="divide-y">{children}</tbody></table></div>;
}
export function FeeState({ query, children }) {
  if (query.isLoading) return <p role="status">Loading doctor fees…</p>;
  if (query.isError) return <div role="alert" className="rounded-lg bg-red-50 p-4 text-red-800">{query.error.message}<button type="button" className="ml-4 underline" onClick={() => query.refetch()}>Retry</button></div>;
  return children;
}
export function FeePreviewModal({ preview, onClose, onPublish, publishing, error }) {
  const [confirmed, setConfirmed] = useState(false);
  return <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-5"><section role="dialog" aria-modal="true" aria-labelledby="fee-preview-title" className="max-h-[90vh] w-full max-w-5xl space-y-5 overflow-auto rounded-2xl bg-white p-6 shadow-xl">
    <h2 id="fee-preview-title" className="text-xl font-bold">Review consultation fee changes</h2>
    <p className="text-sm text-slate-600">All selected rows publish together. Published versions remain in the fee history. Times below use India Standard Time.</p>
    <FeeTable headings={['Row', 'Doctor', 'Scope', 'New consultation', 'Follow-up', 'Effective from', 'Validation']}>
      {preview.rows.map((r) => <tr key={r.row}><td className="p-3">{r.row} · V{r.versionNumber || 1}</td><td className="p-3">{r.change?.doctorId || 'Invalid row'}</td><td className="p-3">{r.change?.branchId || 'Central'}</td><td className="p-3"><p className="text-xs text-slate-500">Previous: {money(r.previousNewFee)}</p>{money(r.change?.newFee)}</td><td className="p-3"><p className="text-xs text-slate-500">Previous: {money(r.previousFollowUpFee)}</p>{money(r.change?.followUpFee)}</td><td className="p-3">{dateTime(r.change?.effectiveFrom)}</td><td className="p-3">{r.errors.length ? <span className="text-red-700">{r.errors.join('; ')}</span> : 'Valid'}</td></tr>)}
    </FeeTable>
    {preview.valid && <label className="flex items-center gap-2"><input type="checkbox" checked={confirmed} onChange={(e) => setConfirmed(e.target.checked)} />I confirm these amounts, scope and effective dates.</label>}
    {error && <p role="alert" className="text-red-700">{error.message}</p>}
    <div className="flex gap-3"><button type="button" className={button} disabled={!preview.valid || !confirmed || publishing} onClick={() => onPublish(preview.operationId)}>{publishing ? 'Publishing…' : 'Publish confirmed fees'}</button><button type="button" disabled={publishing} className={input} onClick={onClose}>Back to edit</button></div>
  </section></div>;
}
export function DoctorFeeTable({ rows, selected, onSelect, editable, values, onEdit }) {
  return <FeeTable headings={['Select', 'Doctor / Specialty', 'Branch', 'Status', 'New consultation', 'Follow-up']}>
    {rows.map((r) => {
      const key = `${r.doctorId}:${r.branchId}`;
      return <tr key={key}><td className="p-3">{onSelect && <input aria-label={`Select ${r.name} at ${r.branchName}`} type="checkbox" checked={selected.includes(key)} onChange={() => onSelect(key)} />}</td><td className="p-3"><p className="font-semibold">{r.name}</p><p className="text-xs text-slate-500">{r.specialization} · {r.doctorId}</p></td><td className="p-3">{r.branchName}</td><td className="p-3">{r.pricingStatus === 'PENDING_FEE_SETUP' ? 'Pending fee setup' : 'Configured'}</td>{['newFee', 'followUpFee'].map((field) => <td key={field} className="p-3">{editable ? <input aria-label={`${r.name} ${field}`} className={`${input} w-32`} type="number" min="0.01" step="0.01" required={selected.includes(key)} value={values[key]?.[field] ?? ''} onChange={(e) => onEdit(key, field, e.target.value)} /> : money(r.effective?.[field])}</td>)}</tr>;
    })}
    {rows.length === 0 && <tr><td className="p-6 text-slate-500" colSpan={6}>No doctors match these filters.</td></tr>}
  </FeeTable>;
}
export function FeeHistoryTable({ rows }) {
  return <FeeTable headings={['Doctor', 'Scope', 'Version', 'Status', 'New consultation', 'Follow-up', 'Effective from', 'Reason / actor']}>
    {rows.map((r) => <tr key={r.id}><td className="p-3">{r.doctor_name}</td><td className="p-3">{r.branch_name || 'Central'}</td><td className="p-3">V{r.version_number}</td><td className="p-3">{r.derived_status}</td><td className="p-3">{money(r.price)}</td><td className="p-3">{money(r.follow_up_price)}</td><td className="p-3">{dateTime(r.effective_from)}</td><td className="p-3">{r.change_reason}<p className="text-xs text-slate-500">{r.created_by}</p></td></tr>)}
    {!rows.length && <tr><td colSpan={8} className="p-6">No published versions match these filters.</td></tr>}
  </FeeTable>;
}
