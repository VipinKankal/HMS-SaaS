import { useState } from 'react';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';

export default function PricingTransfer({ branch, onPreview }) {
  const [format, setFormat] = useState('csv');
  const [view, setView] = useState('CURRENT');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  async function download(path) {
    setBusy(true); setError('');
    try {
      const blob = await laboratoryApi.download(path, { branchId: branch || undefined, view, format });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a'); link.href = url; link.download = `laboratory-pricing-${path}.${format}`;
      link.click(); setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  async function upload(event) {
    const file = event.target.files?.[0]; if (!file) return;
    onPreview(null); setError('');
    if (file.size > 2000000) { setError('Maximum file size is 2 MB.'); return; }
    setBusy(true);
    try { onPreview(await laboratoryApi.importPreview(file)); }
    catch (e) { setError(e.response?.data?.message || e.message); }
    finally { setBusy(false); event.target.value = ''; }
  }
  return <section className="rounded-xl border bg-white p-4 space-y-3" aria-label="Import and export prices">
    <h2 className="font-semibold">Import / export</h2>
    <p>Use test IDs and base version IDs from the export. Dates require a timezone. Uploads only create a preview; review it before publishing.</p>
    <div className="flex flex-wrap gap-3">
      <label>File format <select value={format} onChange={(e) => setFormat(e.target.value)}><option value="csv">CSV</option><option value="xlsx">XLSX</option></select></label>
      <label>Export view <select value={view} onChange={(e) => setView(e.target.value)}>{['CURRENT', 'PENDING', 'UPCOMING', 'HISTORY'].map((v) => <option key={v}>{v}</option>)}</select></label>
      <button type="button" disabled={busy} onClick={() => download('template')}>Download template</button>
      <button type="button" disabled={busy} onClick={() => download('export')}>Export prices</button>
      <label>Validate upload <input type="file" accept=".csv,.xlsx" disabled={busy} onChange={upload} /></label>
    </div>
    {busy && <p role="status">Processing file…</p>}{error && <p role="alert">{error}</p>}
  </section>;
}
