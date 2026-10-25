import { useState } from 'react';
import { doctorFeesApi } from '../../../api/doctorFees.api';
import { button, input } from './feePresentation';
export default function FeeImportExport({ onPreview, busy, branchId }) {
  const [file, setFile] = useState(null);
  const [error, setError] = useState(null);
  const [view, setView] = useState('HISTORY');
  const [scope, setScope] = useState('');
  const [doctorId, setDoctorId] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [format, setFormat] = useState('csv');
  async function download(path) { try { setError(null); await doctorFeesApi.download(path, { branchId: branchId || undefined, view, format, pricingScope: scope || undefined, doctorId: doctorId || undefined, from: from ? new Date(from).toISOString() : undefined, to: to ? new Date(to).toISOString() : undefined }); } catch (e) { setError(e.message); } }
  return <section className="space-y-5"><h2 className="text-lg font-semibold">Import / Export</h2><p className="text-sm text-slate-600">Download the template and save your Excel workbook as UTF-8 CSV. Use CENTRAL with an empty Branch, or BRANCH_OVERRIDE with a branch ID. Effective Date requires ISO 8601 with a timezone, such as 2026-11-01T00:00:00+05:30. Revisions require the latest Base Version ID from history. Uploads only validate; publishing requires confirmation.</p>
    <div className="grid gap-3 md:grid-cols-3"><label>Export records<select className={`${input} block w-full`} value={view} onChange={(e) => setView(e.target.value)}>{['HISTORY','CURRENT','PENDING','UPCOMING'].map((v) => <option key={v}>{v}</option>)}</select></label><label>Scope<select className={`${input} block w-full`} value={scope} onChange={(e) => setScope(e.target.value)}><option value="">Both scopes</option><option value="CENTRAL">Central</option><option value="BRANCH_OVERRIDE">Branch override</option></select></label><label>Doctor ID (optional)<input className={`${input} block w-full`} value={doctorId} onChange={(e) => setDoctorId(e.target.value)} /></label><label>Effective from<input className={`${input} block w-full`} type="datetime-local" value={from} onChange={(e) => setFrom(e.target.value)} /></label><label>Effective before<input className={`${input} block w-full`} type="datetime-local" value={to} onChange={(e) => setTo(e.target.value)} /></label></div>
    <div className="flex flex-wrap gap-3"><label>Download format<select className={`${input} ml-2`} value={format} onChange={(e) => setFormat(e.target.value)}><option value="csv">CSV</option><option value="xlsx">Excel (.xlsx)</option></select></label><button type="button" className={input} onClick={() => download('import-template')}>Download import template</button><button type="button" className={input} onClick={() => download('export')}>Export selected records</button></div>
    <form onSubmit={(e) => { e.preventDefault(); onPreview(file, 'import'); }} className="flex flex-wrap items-center gap-4"><label>CSV / Excel file<input className="block py-2" type="file" accept=".csv,.xlsx,text/csv,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" required onChange={(e) => setFile(e.target.files[0])} /></label><button className={button} disabled={!file || busy}>Validate import</button></form>
    {error && <p role="alert" className="text-red-700">{error}</p>}
  </section>;
}
