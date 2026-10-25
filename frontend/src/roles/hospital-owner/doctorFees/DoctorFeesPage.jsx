import { useState } from 'react';
import { NavLink, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { doctorFeesApi } from '../../../api/doctorFees.api';
import { listBranches } from '../../../api/owner.api';
import { DoctorFeeTable, FeeHistoryTable, FeePreviewModal, FeeState } from './FeeComponents';
import { input } from './feePresentation';
import BulkFeeEditor from './BulkFeeEditor';
import FeeImportExport from './FeeImportExport';
import PricingAnalytics from './PricingAnalytics';
const tabs = [['overview','Overview & Fee Status'],['pending','Pending Doctor Fee Setup'],['all','All Doctor Fees'],['initial','Add Initial Fee'],['bulk-add','Bulk Add Fees'],['revision','Bulk Fee Revision'],['import-export','Import / Export'],['upcoming','Upcoming Fee Versions'],['history','Fee History & Audit'],['analytics','Pricing Impact Monitoring']];
export default function DoctorFeesPage() {
  const { section = 'overview' } = useParams();
  const client = useQueryClient();
  const [branchId, setBranchId] = useState('');
  const [scope, setScope] = useState('BRANCH_OVERRIDE');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [preview, setPreview] = useState(null);
  const [doctorFilter, setDoctorFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [scopeFilter, setScopeFilter] = useState('');
  const [historyFrom, setHistoryFrom] = useState('');
  const [historyTo, setHistoryTo] = useState('');
  const branches = useQuery({ queryKey: ['owner-fee-branches'], queryFn: () => listBranches({ size: 100 }) });
  const catalog = useQuery({ queryKey: ['doctor-fees', branchId, search, section, page], queryFn: () => doctorFeesApi.list({ branchId: branchId || undefined, search, pending: section === 'pending', page, size: 25 }) });
  const history = useQuery({ queryKey: ['doctor-fee-history', branchId, section, page, doctorFilter, statusFilter, scopeFilter, historyFrom, historyTo], queryFn: () => doctorFeesApi.history({ branchId: branchId || undefined, doctorId: doctorFilter || undefined, pricingScope: scopeFilter || undefined, status: statusFilter || undefined, from: historyFrom ? new Date(historyFrom).toISOString() : undefined, to: historyTo ? new Date(historyTo).toISOString() : undefined, page, size: 50 }, section === 'upcoming'), enabled: ['history','upcoming','analytics'].includes(section) });
  const validate = useMutation({ mutationFn: ({ payload, type }) => type === 'import' ? doctorFeesApi.import(payload) : type === true ? doctorFeesApi.revise(payload) : doctorFeesApi.preview(payload), onSuccess: (value) => { publish.reset(); setPreview(value); } });
  const publish = useMutation({ mutationFn: doctorFeesApi.publish, onSuccess: () => { toast.success('Doctor fees published'); setPreview(null); client.invalidateQueries({ queryKey: ['doctor-fees'] }); client.invalidateQueries({ queryKey: ['doctor-fee-history'] }); client.invalidateQueries({ queryKey: ['notifications'] }); } });
  const rows = catalog.data?.items || [];
  const branchRows = branches.data?.content || branches.data?.items || (Array.isArray(branches.data) ? branches.data : []);
  const editor = ['initial','bulk-add','revision'].includes(section);
  const historyView = ['history','upcoming'].includes(section);
  return <div className="space-y-6"><header><p className="text-sm font-semibold text-blue-700">Hospital Owner</p><h1 className="text-2xl font-bold text-slate-900">Doctor Fee Management</h1><p className="mt-1 text-sm text-slate-500">Consultation and follow-up fees · immutable versions · central and branch pricing</p></header>
    <nav aria-label="Doctor Fee Management" className="flex flex-wrap gap-2">{tabs.map(([key,label]) => <NavLink key={key} to={`/hospital-owner/doctor-fees/${key}`} onClick={() => { setPage(0); validate.reset(); }} className={({ isActive }) => `${input} ${isActive ? 'border-blue-600 bg-blue-50 text-blue-800' : ''}`}>{label}</NavLink>)}</nav>
    <section className="space-y-5 rounded-2xl border bg-white p-5 shadow-sm"><div className="flex flex-wrap gap-4"><label>Branch<select className={`${input} ml-2`} value={branchId} onChange={(e) => { setBranchId(e.target.value); setPage(0); }}><option value="">All authorized branches</option>{branchRows.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}</select></label>{!historyView && <label>Search<input className={`${input} ml-2`} value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); }} placeholder="Doctor name or specialty" /></label>}{editor && <label>Pricing scope<select className={`${input} ml-2`} value={scope} onChange={(e) => setScope(e.target.value)}><option value="BRANCH_OVERRIDE">Branch override</option><option value="CENTRAL">Central</option></select></label>}</div>
      {branches.isError && <p role="alert">Branches could not be loaded: {branches.error.message}</p>}
      {historyView && <div className="flex flex-wrap gap-3"><label>Doctor<select className={`${input} ml-2`} value={doctorFilter} onChange={(e) => { setDoctorFilter(e.target.value); setPage(0); }}><option value="">All doctors on branch</option>{[...new Map(rows.map((r) => [r.doctorId,r])).values()].map((r) => <option key={r.doctorId} value={r.doctorId}>{r.name}</option>)}</select></label><label>Scope<select className={`${input} ml-2`} value={scopeFilter} onChange={(e) => { setScopeFilter(e.target.value); setPage(0); }}><option value="">Both scopes</option><option value="CENTRAL">Central</option><option value="BRANCH_OVERRIDE">Branch override</option></select></label><label>Status<select className={`${input} ml-2`} value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value); setPage(0); }}><option value="">All statuses</option>{['ACTIVE','SCHEDULED','SUPERSEDED'].map((s) => <option key={s}>{s}</option>)}</select></label><label>Effective from<input className={`${input} ml-2`} type="datetime-local" value={historyFrom} onChange={(e) => { setHistoryFrom(e.target.value); setPage(0); }} /></label><label>Effective before<input className={`${input} ml-2`} type="datetime-local" value={historyTo} onChange={(e) => { setHistoryTo(e.target.value); setPage(0); }} /></label></div>}
      {validate.isError && <p role="alert" className="text-red-700">{validate.error.message}</p>}
      {section === 'import-export' ? <FeeImportExport branchId={branchId} busy={validate.isPending} onPreview={(payload,type) => validate.mutate({ payload,type })} /> : historyView ? <FeeState query={history}><FeeHistoryTable rows={history.data || []} /></FeeState> : section === 'analytics' ? <FeeState query={history}><PricingAnalytics versions={history.data || []} branchId={branchId} /></FeeState> : <FeeState query={catalog}>
        {section === 'overview' && <div className="rounded-xl bg-blue-50 p-5"><p className="text-2xl font-semibold">{catalog.data?.totalElements || 0} doctor branch assignments</p><p className="text-sm">{rows.filter((r) => r.pricingStatus === 'PENDING_FEE_SETUP').length} pending on this page. Future-dated fees remain separate until effective.</p></div>}
        {editor ? <BulkFeeEditor key={`${section}:${branchId}:${scope}:${page}:${catalog.dataUpdatedAt}`} rows={rows} scope={scope} single={section === 'initial'} revision={section === 'revision'} busy={validate.isPending} onPreview={(payload,type) => validate.mutate({ payload,type })} /> : <DoctorFeeTable rows={rows} selected={[]} />}
      </FeeState>}
      {section !== 'import-export' && <div className="flex items-center gap-4"><button className={input} disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Previous</button><span>Page {page + 1}</span><button className={input} disabled={historyView || section === 'analytics' ? (history.data?.length || 0) < 50 : (page + 1) * 25 >= (catalog.data?.totalElements || 0)} onClick={() => setPage((p) => p + 1)}>Next</button></div>}
    </section>
    {preview && <FeePreviewModal key={preview.operationId || 'invalid'} preview={preview} onClose={() => setPreview(null)} onPublish={(id) => publish.mutate(id)} publishing={publish.isPending} error={publish.error} />}
  </div>;
}
