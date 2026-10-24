import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { patientService } from '../../../api/patient.api';
import { receptionistService } from '../../../api/receptionist.api';
import { ErrorState, PageIntro, Panel } from '../components/ReceptionistUi';
import { inputClass } from '../../../shared/components/ui';

export default function AdmissionRequestPage() {
  const client = useQueryClient();
  const [search, setSearch] = useState('');
  const [patientId, setPatientId] = useState('');
  const [adviceId, setAdviceId] = useState('');
  const [form, setForm] = useState({ attendantName: '', attendantPhone: '', attendantRelationship: '', emergencyContactName: '', emergencyContactPhone: '', reason: '' });
  const patients = useQuery({ queryKey: ['receptionist', 'admission-patient-search', search], queryFn: () => patientService.list({ q: search, page: 0, size: 10 }), enabled: search.trim().length >= 2 });
  const advice = useQuery({ queryKey: ['receptionist', 'doctor-advice', patientId], queryFn: () => receptionistService.doctorAdvice(patientId), enabled: Boolean(patientId) });
  const submit = useMutation({ mutationFn: async () => {
    const selectedAdvice = (advice.data || []).find((row) => row.id === adviceId);
    if (!selectedAdvice) throw new Error('Select an active doctor-authored admission advice.');
    const created = await receptionistService.createAdmission({ ...form, patientId, doctorId: selectedAdvice.doctorId, doctorAdviceId: selectedAdvice.id });
    return receptionistService.submitAdmission(created.id);
  }, onSuccess: () => { setPatientId(''); setAdviceId(''); setSearch(''); setForm({ attendantName: '', attendantPhone: '', attendantRelationship: '', emergencyContactName: '', emergencyContactPhone: '', reason: '' }); client.invalidateQueries({ queryKey: ['admission-requests'] }); } });
  const patientRows = patients.data?.content || [];
  return <div className="space-y-6"><PageIntro title="New admission request" description="A request can be submitted only for a patient with active, doctor-authored admission advice. This does not approve or finalize an admission."/>
    <Panel title="Verify patient and doctor advice"><div className="grid gap-4 p-4 md:grid-cols-2"><label className="text-sm font-medium">Find patient by name or MRN<input className={inputClass} value={search} onChange={(event) => { setSearch(event.target.value); setPatientId(''); setAdviceId(''); }} placeholder="Search at least 2 characters" autoComplete="off"/>{patientRows.length > 0 && <select className={inputClass} value={patientId} onChange={(event) => { setPatientId(event.target.value); setAdviceId(''); }}><option value="">Select patient</option>{patientRows.map((row) => <option key={row.id} value={row.id}>{row.uhid} · {[row.firstName, row.lastName].filter(Boolean).join(' ')}</option>)}</select>}</label>
      <label className="text-sm font-medium">Active doctor advice<select className={inputClass} required value={adviceId} onChange={(event) => setAdviceId(event.target.value)} disabled={!patientId || advice.isLoading}><option value="">{advice.isLoading ? 'Loading advice…' : 'Select active advice'}</option>{(advice.data || []).filter((row) => row.status === 'ACTIVE').map((row) => <option key={row.id} value={row.id}>{row.adviceType} · {row.priority || 'Normal'}</option>)}</select>{advice.isError && <span className="mt-1 block text-xs text-red-700">{advice.error.message}</span>}</label></div></Panel>
    <Panel title="Admission request details"><form className="grid gap-4 p-4 md:grid-cols-2" onSubmit={(event) => { event.preventDefault(); submit.mutate(); }}>{[['attendantName','Attendant name'],['attendantPhone','Attendant phone'],['attendantRelationship','Attendant relationship'],['emergencyContactName','Emergency contact'],['emergencyContactPhone','Emergency phone'],['reason','Administrative notes']].map(([key,label]) => <label key={key} className="text-sm font-medium">{label}{key === 'reason' ? <textarea maxLength={2000} className={inputClass} value={form[key]} onChange={(event) => setForm({ ...form, [key]: event.target.value })}/> : <input maxLength={key.includes('Phone') ? 50 : 200} className={inputClass} value={form[key]} onChange={(event) => setForm({ ...form, [key]: event.target.value })}/>}</label>)}
      {submit.isError && <div className="md:col-span-2"><ErrorState message={submit.error.message}/></div>}{submit.isSuccess && <p role="status" className="md:col-span-2 text-sm text-emerald-700">Admission request submitted for authorized review. No bed was assigned and no clinical approval was created.</p>}
      <button disabled={!patientId || !adviceId || submit.isPending} className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{submit.isPending ? 'Submitting…' : 'Submit for review'}</button>
    </form></Panel>
  </div>;
}
