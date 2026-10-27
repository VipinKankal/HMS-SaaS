import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ipdPricingApi as api } from '../../../api/ipdPricing.api';
import { fieldClass, IpdError, IpdTable } from './IpdPricingComponents';

export default function IpdPackageAdjustments({ admissionId }) {
  const cache = useQueryClient();
  const [requestId, setRequestId] = useState('');
  const [reason, setReason] = useState('');
  const history = useQuery({ queryKey: ['ipd-package-adjustments', admissionId], queryFn: () => api.packageAdjustments(admissionId) });
  const preview = useQuery({ queryKey: ['ipd-package-adjustment-preview', admissionId, requestId], queryFn: () => api.packageAdjustmentPreview(admissionId, requestId), enabled: !!requestId });
  const save = useMutation({ mutationFn: (decision) => decision === 'APPROVE' ? api.approvePackageAdjustment(admissionId, requestId, { confirmedAdjustment: preview.data.adjustmentExact, reason }) : api.rejectPackageAdjustment(admissionId, requestId, reason), onSuccess: () => { setRequestId(''); setReason(''); cache.invalidateQueries({ predicate: (q) => q.queryKey[0]?.startsWith('ipd-') }); } });
  return <section className="space-y-4 border-t pt-4"><h2 className="text-lg font-semibold">Package cancellation and conversion requests</h2><p>Billing staff requests changes after clinical confirmation. Review the reconciliation before an Owner decision. Conversion posting remains blocked until its effective-time and consumed-benefit policies are configured.</p><IpdError error={history.error || preview.error || save.error} /><IpdTable rows={history.data} />
    <label>Pending package request<select className={fieldClass} value={requestId} onChange={(e) => setRequestId(e.target.value)}><option value="">Select a request</option>{(history.data || []).filter((r) => !r.decision).map((r) => <option key={r.id} value={r.id}>{r.request_type} · {new Date(r.created_at).toLocaleString()} · {r.reason}</option>)}</select></label>
    {requestId && <><label>Owner decision reason<textarea required maxLength={500} className={fieldClass} value={reason} onChange={(e) => setReason(e.target.value)} /></label>{preview.data && <><IpdTable rows={[{ package_amount: preview.data.packageAmount, delivered_accommodation: preview.data.deliveredAccommodation, delivered_services: preview.data.deliveredServices, financial_adjustment: preview.data.adjustmentExact }]} /><p>{preview.data.refundPolicy}</p></>}
      <button className="rounded bg-blue-700 p-3 text-white disabled:opacity-50" disabled={!preview.data || !reason.trim() || save.isPending} onClick={() => save.mutate('APPROVE')}>Approve reviewed adjustment</button><button className="ml-4 rounded border p-3 disabled:opacity-50" disabled={!reason.trim() || save.isPending} onClick={() => save.mutate('REJECT')}>Reject request</button></>}{save.isSuccess && <p role="status">Package decision recorded.</p>}
  </section>;
}
