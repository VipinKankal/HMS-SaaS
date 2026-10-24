import { useState } from 'react';
import { CalendarDays, ClipboardList, Clock3, Download, Info, Users, X } from 'lucide-react';
import { DataTable, Panel } from '../components/ReceptionistUi';

const documents = [
  { id: 'DOC-101', patient: 'Rahul Sharma', type: 'Identity Proof', uploaded: '2026-10-21', status: 'Verified' },
  { id: 'DOC-102', patient: 'Amit Kumar', type: 'Consent Form', uploaded: '2026-10-22', status: 'Pending' },
  { id: 'DOC-103', patient: 'Meena Gupta', type: 'Discharge Summary', uploaded: '2026-10-23', status: 'Available' },
];
const metrics = [
  { label: 'Active Patients', value: 8, Icon: Users },
  { label: 'Appointments', value: 8, Icon: CalendarDays },
  { label: 'Waiting', value: 3, Icon: Clock3 },
  { label: 'Open Tasks', value: 4, Icon: ClipboardList },
];

export default function IdentityDocumentsPage() {
  const [search, setSearch] = useState('');
  const [selected, setSelected] = useState(null);
  const rows = documents.filter((row) => Object.values(row).some((value) => value.toLowerCase().includes(search.trim().toLowerCase())));
  const exportDocuments = () => {
    const csv = [['Document ID', 'Patient', 'Document Type', 'Uploaded', 'Status'], ...rows.map((row) => [row.id, row.patient, row.type, row.uploaded, row.status])]
      .map((row) => row.map((value) => `"${value.replaceAll('"', '""')}"`).join(',')).join('\r\n');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8;' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = 'demo-patient-documents.csv';
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  };

  return <div className="space-y-5">
    <div className="flex items-center gap-2 rounded-lg bg-blue-50 px-3 py-2 text-xs text-blue-700"><Info size={15} aria-hidden="true"/>Demo only — fictional records; changes remain in browser memory. No backend, payments, emails or SMS are sent.</div>
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {metrics.map(({ label, value, Icon }) => <Panel key={label}><div className="flex items-start gap-3 p-4"><span className="rounded-lg bg-blue-50 p-2 text-blue-500"><Icon size={20} aria-hidden="true"/></span><div><p className="text-xs text-slate-500">{label}</p><p className="mt-1 text-xl font-semibold text-slate-900">{value}</p><p className="mt-1 text-xs text-slate-400">Today</p></div></div></Panel>)}
    </div>
    <Panel title="Identity & Documents — Workflow" description="Role-safe receptionist guidance">
      <ol className="space-y-3 p-4 text-sm text-slate-700">{['Aadhaar is optional; do not require it', 'Review document type and verification state', 'Attach only authorized documents in production'].map((item, index) => <li key={item} className="flex items-center gap-3"><span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-blue-50 text-xs font-semibold text-blue-600">{index + 1}</span>{item}</li>)}</ol>
    </Panel>
    <Panel title="Patient Documents" description="3 demo records · branch-scoped layout">
      <div className="space-y-4 p-4">
        <div className="flex flex-wrap items-center gap-3"><input aria-label="Search patient documents" className="min-w-0 flex-1 rounded-lg border border-slate-200 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-100" placeholder="Search patient, document ID, type..." value={search} onChange={(event) => setSearch(event.target.value)}/><button type="button" onClick={exportDocuments} className="inline-flex items-center gap-2 rounded-lg border border-slate-200 px-3 py-2 text-sm text-slate-600 hover:bg-slate-50"><Download size={15}/>Export</button></div>
        <DataTable rows={rows} empty="No documents match your search." columns={[
          { label: 'Document ID', key: 'id' }, { label: 'Patient', key: 'patient' }, { label: 'Document Type', key: 'type' }, { label: 'Uploaded', key: 'uploaded' },
          { label: 'Status', render: (row) => <span className={`rounded-full px-2 py-1 text-xs font-medium ${row.status === 'Pending' ? 'bg-amber-50 text-amber-700' : 'bg-emerald-50 text-emerald-700'}`}>{row.status}</span> },
          { label: 'Actions', render: (row) => <button type="button" onClick={() => setSelected(row)} aria-label={`View ${row.id}`} className="font-medium text-blue-600 hover:underline">View →</button> },
        ]}/>
      </div>
    </Panel>
    {selected && <Panel title={`Document details · ${selected.id}`}><div className="p-4"><button type="button" autoFocus onClick={() => setSelected(null)} className="mb-4 inline-flex items-center gap-1 text-sm text-slate-600"><X size={16}/>Close details</button><dl className="grid gap-4 text-sm sm:grid-cols-2">{[['Patient', selected.patient], ['Document type', selected.type], ['Uploaded', selected.uploaded], ['Status', selected.status]].map(([label, value]) => <div key={label}><dt className="text-slate-500">{label}</dt><dd className="mt-1 font-medium text-slate-800">{value}</dd></div>)}</dl><p className="mt-4 text-xs text-slate-500">Demo metadata only. No document file is attached.</p></div></Panel>}
  </div>;
}
