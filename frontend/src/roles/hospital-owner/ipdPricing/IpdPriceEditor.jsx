import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ipdPricingApi as api } from '../../../api/ipdPricing.api';
import { fieldClass, IpdError, IpdTable } from './IpdPricingComponents';
import IpdPackagePanel from './IpdPackagePanel';

const kinds = [['IPD_ADMISSION', 'Admission'], ['IPD_WARD', 'Ward'], ['IPD_ROOM', 'Room'], ['IPD_BED', 'Bed'], ['IPD_PACKAGE', 'Package'], ['IPD_DEPOSIT', 'Deposit requirement']];
const initialKind = { admission: 'IPD_ADMISSION', wards: 'IPD_WARD', rooms: 'IPD_ROOM', beds: 'IPD_BED', packages: 'IPD_PACKAGE' };
export default function IpdPriceEditor({ section, branchId }) {
  const cache = useQueryClient();
  const [kind, setKind] = useState(initialKind[section] || 'IPD_BED');
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState({});
  const [mode, setMode] = useState(section === 'bulk-revision' ? 'REVISION' : 'INITIAL');
  const [action, setAction] = useState('INDIVIDUAL');
  const [amount, setAmount] = useState('');
  const [effective, setEffective] = useState('');
  const [reason, setReason] = useState('');
  const [preview, setPreview] = useState(null);
  const [historyId, setHistoryId] = useState('');
  const catalog = useQuery({ queryKey: ['ipd-catalog', kind, branchId, search, status, page], queryFn: () => api.catalog({ kind, branchId: branchId || undefined, search, status: status || undefined, page, size: 25 }) });
  const history = useQuery({ queryKey: ['ipd-row-history', kind, historyId, branchId], queryFn: () => api.history({ kind, serviceId: historyId, branchId: branchId || undefined }), enabled: !!historyId });
  const validate = useMutation({ mutationFn: (payload) => action === 'INDIVIDUAL' || mode === 'INITIAL' ? api.preview({ mode, rows: payload }) : api.adjustments(payload), onSuccess: setPreview });
  const publish = useMutation({ mutationFn: api.publish, onSuccess: () => { setPreview(null); setSelected({}); cache.invalidateQueries({ predicate: (q) => q.queryKey[0]?.startsWith('ipd-') }); } });
  const rows = catalog.data?.items || [];
  function change() { setPreview(null); publish.reset(); validate.reset(); }
  function clear() { setSelected({}); setPage(0); change(); }
  function submit(e) {
    e.preventDefault();
    const payload = Object.entries(selected).map(([id, price]) => {
      const row = rows.find((r) => r.service_id === id);
      return { kind, serviceId: id, branchId: branchId || null, effectiveFrom: new Date(effective).toISOString(), reason,
        baseVersionId: row.base_version_id || null, definitionVersionId: row.definition_version_id || null,
        ...(action === 'INDIVIDUAL' || mode === 'INITIAL' ? { price: action === 'SET' ? amount : price } : { action, value: amount }) };
    });
    validate.mutate(payload);
  }
  return <section className="space-y-4"><IpdError error={catalog.error || validate.error || publish.error || history.error} />{publish.isSuccess && <p role="status" className="rounded bg-green-50 p-3">Pricing published successfully.</p>}
    {section === 'packages' && <p className="rounded bg-amber-50 p-3">Package prices bind to the displayed catalog definition version. Patient coverage and conversion require approved package rules.</p>}
    <div className="grid gap-4 md:grid-cols-3"><label>Inventory type<select className={fieldClass} value={kind} onChange={(e) => { setKind(e.target.value); clear(); }}>{kinds.map(([id, label]) => <option key={id} value={id}>{label}</option>)}</select></label><label>Search inventory<input className={fieldClass} value={search} onChange={(e) => { setSearch(e.target.value); clear(); }} /></label><label>Pricing status<select className={fieldClass} value={status} onChange={(e) => { setStatus(e.target.value); clear(); }}><option value="">All records</option><option value="PRICING_REQUIRED">Needs direct pricing</option><option value="CONFIGURED">Configured</option></select></label></div>
    {catalog.isLoading ? <p role="status">Loading IPD inventory…</p> : <form className="space-y-4" onSubmit={submit}>
      <div className="flex gap-4"><button type="button" onClick={() => { setSelected(Object.fromEntries(rows.map((r) => [r.service_id, '']))); change(); }}>Select this page</button><button type="button" onClick={() => { setSelected({}); change(); }}>Clear selection</button><span>{Object.keys(selected).length} selected</span></div>
      <div className="overflow-x-auto rounded border"><table className="w-full text-left text-sm"><thead className="bg-slate-50"><tr>{['Select', 'Inventory', 'Branch / ward / room', 'Category', 'Inventory status', 'Pricing status', 'Current direct tariff', 'Scheduled', 'Version / publisher', 'New price', 'Audit'].map((s) => <th className="whitespace-nowrap p-3" key={s}>{s}</th>)}</tr></thead><tbody>{rows.map((row) => <tr className="border-t" key={row.service_id}><td className="p-3"><input aria-label={`Select ${row.name}`} type="checkbox" checked={row.service_id in selected} onChange={(e) => { setSelected((old) => { const next = { ...old }; if (e.target.checked) next[row.service_id] = ''; else delete next[row.service_id]; return next; }); change(); }} /></td><td className="p-3">{row.name}<small className="block text-slate-500">{row.code}</small></td><td className="p-3">{[row.branch_name, row.ward_name, row.room_number].filter(Boolean).join(' / ') || 'Hospital'}</td><td className="p-3">{row.category}</td><td className="p-3">{row.inventory_status}</td><td className="p-3">{row.pricing_status}</td><td className="p-3">{row.current_price == null ? 'Unpriced' : `${row.currency_code || ''} ${row.current_price}`}<small className="block">{row.effective_from ? new Date(row.effective_from).toLocaleString() : ''}</small></td><td className="p-3">{row.scheduled_price ?? '—'}<small className="block">{row.scheduled_from ? new Date(row.scheduled_from).toLocaleString() : ''}</small></td><td className="p-3">{row.version_number ?? '—'}<small className="block">{row.published_by || ''}</small></td><td className="p-3"><input aria-label={`Price for ${row.name}`} className={fieldClass} type="number" min="0" step="0.0001" required={row.service_id in selected && action === 'INDIVIDUAL'} disabled={!(row.service_id in selected) || action !== 'INDIVIDUAL'} value={selected[row.service_id] ?? ''} onChange={(e) => { setSelected({ ...selected, [row.service_id]: e.target.value }); change(); }} /></td><td className="p-3"><button type="button" onClick={() => setHistoryId(row.service_id)}>History</button></td></tr>)}</tbody></table>{!rows.length && <p className="p-4">No matching inventory records.</p>}</div>
      <div className="flex gap-4"><button type="button" disabled={!page} onClick={() => { setPage(page - 1); setSelected({}); change(); }}>Previous</button><span>Page {page + 1} · {catalog.data?.totalElements || 0} records</span><button type="button" disabled={(page + 1) * 25 >= (catalog.data?.totalElements || 0)} onClick={() => { setPage(page + 1); setSelected({}); change(); }}>Next</button></div>
      <fieldset className="grid gap-4 rounded-xl border bg-white p-4 md:grid-cols-2" disabled={validate.isPending || publish.isPending}><legend className="font-semibold">Publication details</legend>
        <label>Publication mode<select className={fieldClass} value={mode} onChange={(e) => { setMode(e.target.value); setAction('INDIVIDUAL'); change(); }}><option value="INITIAL">Initial price in selected scope</option><option value="REVISION">Revise published price in selected scope</option></select></label>
        <label>Pricing action<select className={fieldClass} value={action} onChange={(e) => { setAction(e.target.value); change(); }}>{[['INDIVIDUAL', 'Individual row prices'], ['SET', 'One price for all selected'], ...(mode === 'REVISION' ? [['INCREASE_FIXED', 'Increase fixed amount'], ['DECREASE_FIXED', 'Decrease fixed amount'], ['INCREASE_PERCENT', 'Increase percentage'], ['DECREASE_PERCENT', 'Decrease percentage']] : [])].map(([id, label]) => <option key={id} value={id}>{label}</option>)}</select></label>
        {action !== 'INDIVIDUAL' && <label>Amount / percentage<input className={fieldClass} type="number" required min="0" step="0.0001" value={amount} onChange={(e) => { setAmount(e.target.value); change(); }} /></label>}
        <label>Effective date and time<input required className={fieldClass} type="datetime-local" value={effective} onChange={(e) => { setEffective(e.target.value); change(); }} /><small>Entered in your browser’s local timezone.</small></label><label>Change reason<textarea required maxLength={500} className={fieldClass} value={reason} onChange={(e) => { setReason(e.target.value); change(); }} /></label>
        <button className="rounded-lg bg-blue-700 p-3 text-white disabled:opacity-50" disabled={!Object.keys(selected).length} type="submit">{validate.isPending ? 'Validating…' : 'Preview changes'}</button>
      </fieldset>
    </form>}
    {preview && <section aria-label="Publication preview" className="space-y-3 rounded-xl border border-blue-300 bg-blue-50 p-4"><h2 className="text-lg font-semibold">Confirm proposed prices</h2><IpdTable rows={preview.rows.map((r) => ({ service: r.change?.serviceId, old_price: r.oldPrice, proposed_price: r.change?.price, effective_from: r.change?.effectiveFrom, validation: r.errors.join('; ') || 'Valid' }))} /><p>Published versions are immutable. Existing admissions retain their locked tariffs.</p><button className="rounded bg-blue-700 p-3 text-white disabled:opacity-50" disabled={!preview.valid || publish.isPending} onClick={() => publish.mutate(preview.operationId)}>{publish.isPending ? 'Publishing…' : 'Confirm and publish'}</button><button className="ml-4" disabled={publish.isPending} onClick={() => setPreview(null)}>Cancel preview</button></section>}
    {historyId && <section className="space-y-3"><h2 className="text-lg font-semibold">Immutable price history</h2>{history.isLoading ? <p role="status">Loading price history…</p> : <IpdTable rows={history.data?.items} />}</section>}
    {section === 'packages' && <IpdPackagePanel branchId={branchId} />}
  </section>;
}
