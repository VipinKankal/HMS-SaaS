import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ipdPricingApi as api } from '../../../api/ipdPricing.api';
import { fieldClass, IpdError, IpdTable } from './IpdPricingComponents';

export default function IpdPackagePanel({ branchId }) {
  const cache = useQueryClient();
  const [packageId, setPackageId] = useState('');
  const [admissionId, setAdmissionId] = useState('');
  const [kind, setKind] = useState('IPD_WARD');
  const [form, setForm] = useState({ includesAdmissionFee: '', includesAccommodation: '', upgradesAllowed: '', accommodationServiceId: '', approvalReference: '' });
  const [clinicalId, setClinicalId] = useState('');
  const [authorization, setAuthorization] = useState('');
  const [activationKey, setActivationKey] = useState(() => crypto.randomUUID());
  const [confirm, setConfirm] = useState(false);
  const catalog = useQuery({ queryKey: ['ipd-package-options', branchId], queryFn: () => api.catalog({ kind: 'IPD_PACKAGE', branchId: branchId || undefined, size: 100 }) });
  const selected = catalog.data?.items?.find((p) => p.service_id === packageId);
  const accommodation = useQuery({ queryKey: ['ipd-package-accommodation', kind, selected?.branch_id], queryFn: () => api.catalog({ kind, branchId: selected?.branch_id, size: 100 }), enabled: !!selected });
  const coverage = useQuery({ queryKey: ['ipd-package-coverage', packageId], queryFn: () => api.packageCoverage(packageId), enabled: !!packageId });
  const admissions = useQuery({ queryKey: ['ipd-package-admissions', branchId], queryFn: () => api.reconciliation({ branchId: branchId || undefined, size: 100 }) });
  const preview = useQuery({ queryKey: ['ipd-package-preview', admissionId, packageId], queryFn: () => api.packagePreview(admissionId, packageId), enabled: !!admissionId && !!packageId });
  const activations = useQuery({ queryKey: ['ipd-package-activations', admissionId], queryFn: () => api.activations(admissionId), enabled: !!admissionId });
  const clinical = useQuery({ queryKey: ['ipd-package-clinical', admissionId], queryFn: () => api.clinicalConfirmations(admissionId), enabled: !!admissionId });
  const refresh = () => cache.invalidateQueries({ predicate: (q) => q.queryKey[0]?.startsWith('ipd-') });
  const save = useMutation({ mutationFn: () => api.publishCoverage({ packageId, definitionVersionId: selected.definition_version_id,
    includesAdmissionFee: form.includesAdmissionFee === 'true', includesAccommodation: form.includesAccommodation === 'true', upgradesAllowed: form.upgradesAllowed === 'true',
    accommodationKind: form.includesAccommodation === 'true' ? kind : null, accommodationServiceId: form.includesAccommodation === 'true' ? form.accommodationServiceId : null, approvalReference: form.approvalReference }), onSuccess: refresh });
  const activate = useMutation({ mutationFn: () => api.activatePackage(admissionId, { packageId, clinicalConfirmationId: clinicalId, authorizationReference: authorization, idempotencyKey: activationKey }), onSuccess: () => { setConfirm(false); refresh(); } });
  function changeSelection() { setConfirm(false); setClinicalId(''); setActivationKey(crypto.randomUUID()); }
  return <section className="space-y-4 border-t pt-6"><h2 className="text-xl font-semibold">Validated package coverage and activation</h2><p>Coverage starts when authorized activation succeeds. Earlier admission fees and services remain separately billable. Clinical approval and activation permissions are checked by the backend.</p>
    <IpdError error={catalog.error || accommodation.error || coverage.error || admissions.error || preview.error || activations.error || clinical.error || save.error || activate.error} />
    <label className="block max-w-xl">Package to review<select className={fieldClass} value={packageId} onChange={(e) => { setPackageId(e.target.value); changeSelection(); }}><option value="">Select a package</option>{(catalog.data?.items || []).map((p) => <option key={p.service_id} value={p.service_id}>{p.name} · {p.branch_name}</option>)}</select></label>
    {selected && <><form className="grid gap-4 rounded border bg-white p-4 md:grid-cols-2" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}><h3 className="font-semibold md:col-span-2">Validate structured coverage</h3>
      {[['includesAdmissionFee', 'Explicit admission-fee inclusion'], ['includesAccommodation', 'Include defined accommodation'], ['upgradesAllowed', 'Allow eligible upgrade differential']].map(([id, label]) => <label key={id}>{label}<select required className={fieldClass} value={form[id]} onChange={(e) => setForm({ ...form, [id]: e.target.value })}><option value="">Select an explicit rule</option><option value="false">No</option><option value="true">Yes</option></select></label>)}
      {form.includesAccommodation === 'true' && <><label>Included accommodation type<select className={fieldClass} value={kind} onChange={(e) => { setKind(e.target.value); setForm({ ...form, accommodationServiceId: '' }); }}><option value="IPD_WARD">Ward category</option><option value="IPD_ROOM">Room category</option></select></label><label>Included accommodation category<select required className={fieldClass} value={form.accommodationServiceId} onChange={(e) => setForm({ ...form, accommodationServiceId: e.target.value })}><option value="">Select the approved catalog category</option>{(accommodation.data?.items || []).map((r) => <option key={r.service_id} value={r.service_id}>{r.name} · {r.category}</option>)}</select></label></>}
      <label>Coverage approval reference<textarea required maxLength={500} className={fieldClass} value={form.approvalReference} onChange={(e) => setForm({ ...form, approvalReference: e.target.value })} /></label><p>Included duration and service quantities come from the selected package definition. No free-text terms are interpreted as financial coverage.</p><button disabled={save.isPending} className="rounded bg-blue-700 p-3 text-white disabled:opacity-50">Publish validated coverage</button></form>
      {save.isSuccess && <p role="status">Structured package coverage published.</p>}<h3 className="font-semibold">Coverage version history</h3><IpdTable rows={coverage.data} /></>}
    <label className="block max-w-xl">Admission for package preview<select className={fieldClass} value={admissionId} onChange={(e) => { setAdmissionId(e.target.value); changeSelection(); }}><option value="">Select an admission</option>{(admissions.data?.items || []).map((a) => <option key={a.id} value={a.id}>{a.admission_number || a.id} · {a.status}</option>)}</select></label>
    {preview.data && <div className="space-y-3 rounded border bg-slate-50 p-4"><h3 className="font-semibold">Activation preview</h3><p>Package price: {preview.data.price?.currency || ''} {preview.data.price?.amount ?? 'Unpriced'}. Coverage starts at authorized activation time.</p><ul className="list-inside list-disc">{preview.data.postingBlockers.map((b) => <li key={b}>{b}</li>)}</ul><IpdTable rows={preview.data.includedServices} />
      <label>Doctor eligibility confirmation<select className={fieldClass} value={clinicalId} onChange={(e) => { setClinicalId(e.target.value); setConfirm(false); }}><option value="">Select an existing clinical confirmation</option>{(clinical.data || []).filter((c) => c.package_id === packageId && c.definition_version_id === selected?.definition_version_id).map((c) => <option key={c.id} value={c.id}>{new Date(c.confirmed_at).toLocaleString()} · {c.reason}</option>)}</select></label><label>Activation authorization reference<input className={fieldClass} value={authorization} onChange={(e) => { setAuthorization(e.target.value); setConfirm(false); }} /></label>
      <button disabled={!!preview.data.postingBlockers.length || !clinicalId || !authorization || activate.isPending} className="rounded border p-3 disabled:opacity-50" onClick={() => setConfirm(true)}>Review activation</button>{confirm && <div className="rounded border border-blue-300 p-3"><p>Confirm package activation at the server’s current time and its published price. This creates an immutable activation and a single package charge.</p><button disabled={activate.isPending} className="mt-3 rounded bg-blue-700 p-3 text-white" onClick={() => activate.mutate()}>Confirm authorized activation</button></div>}
    </div>}{activate.isSuccess && <p role="status">Package activated.</p>}{admissionId && <><h3 className="font-semibold">Admission package history</h3><IpdTable rows={activations.data} /></>}
  </section>;
}
