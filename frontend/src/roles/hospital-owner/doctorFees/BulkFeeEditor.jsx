import { useState } from 'react';
import { DoctorFeeTable } from './FeeComponents';
import { button, input } from './feePresentation';

export default function BulkFeeEditor({ rows, single, revision, scope, onPreview, busy }) {
  const [selected, setSelected] = useState([]);
  const [values, setValues] = useState({});
  const [effective, setEffective] = useState('');
  const [reason, setReason] = useState('');
  const [method, setMethod] = useState('PERCENT_INCREASE');
  const [target, setTarget] = useState('BOTH');
  const [amount, setAmount] = useState('');
  const scopedRows = scope === 'CENTRAL' ? [...new Map(rows.map((r) => [r.doctorId, r])).values()] : rows;
  const candidates = scopedRows.filter((r) => revision ? Boolean(scope === 'CENTRAL' ? r.centralBaseVersionId : r.branchBaseVersionId) : !(scope === 'CENTRAL' ? r.centralBaseVersionId : r.branchBaseVersionId));
  const chosen = candidates.filter((r) => selected.includes(`${r.doctorId}:${r.branchId}`));
  function submit(e) {
    e.preventDefault();
    const at = new Date(effective).toISOString();
    if (revision) onPreview({ versionIds: [...new Set(chosen.map((r) => scope === 'CENTRAL' ? r.centralBaseVersionId : r.branchBaseVersionId))], method, target, value: Number(amount), effectiveFrom: at, reason }, true);
    else {
      const unique = new Map(chosen.map((r) => [scope === 'CENTRAL' ? r.doctorId : `${r.doctorId}:${r.branchId}`, r]));
      onPreview({ mode: 'INITIAL', rows: [...unique.values()].map((r) => {
        const v = values[`${r.doctorId}:${r.branchId}`] || {};
        return { doctorId: r.doctorId, branchId: scope === 'CENTRAL' ? null : r.branchId, newFee: Number(v.newFee), followUpFee: Number(v.followUpFee), effectiveFrom: at, reason, baseVersionId: null };
      }) });
    }
  }
  return <form onSubmit={submit} className="space-y-5">
    <div className="flex flex-wrap gap-3">{!single && <button type="button" className={input} onClick={() => setSelected(candidates.map((r) => `${r.doctorId}:${r.branchId}`))}>Select all on page</button>}<button type="button" className={input} onClick={() => setSelected([])}>Deselect all</button><p className="self-center text-sm">{chosen.length} selected</p></div>
    {revision && <div className="grid gap-3 md:grid-cols-3"><label>Revision method<select className={`${input} block w-full`} value={method} onChange={(e) => setMethod(e.target.value)}>{[['PERCENT_INCREASE','Percentage increase'],['PERCENT_DECREASE','Percentage decrease'],['FIXED_INCREASE','Fixed increase'],['FIXED_DECREASE','Fixed decrease'],['EXACT','Set exact amount']].map(([id,name]) => <option key={id} value={id}>{name}</option>)}</select></label><label>Apply to<select className={`${input} block w-full`} value={target} onChange={(e) => setTarget(e.target.value)}><option value="BOTH">Both fees</option><option value="NEW">New consultation only</option><option value="FOLLOW_UP">Follow-up only</option></select></label><label>Revision value<input className={`${input} block w-full`} required type="number" min="0" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} /></label></div>}
    <DoctorFeeTable rows={candidates} selected={selected} onSelect={(key) => setSelected((old) => old.includes(key) ? old.filter((k) => k !== key) : single ? [key] : [...old, key])} editable={!revision} values={values} onEdit={(key, field, value) => setValues((old) => ({ ...old, [key]: { ...old[key], [field]: value } }))} />
    <div className="grid gap-4 md:grid-cols-2"><label>Effective from (your local timezone)<input className={`${input} block w-full`} required type="datetime-local" value={effective} onChange={(e) => setEffective(e.target.value)} /></label><label>Change reason<input className={`${input} block w-full`} required maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} /></label></div>
    <button className={button} disabled={!chosen.length || busy}>{busy ? 'Validating…' : 'Validate and preview'}</button>
  </form>;
}
