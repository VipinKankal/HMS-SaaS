import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { radiologyService } from '../../../api/radiology.api';
import { radiologyPricingApi } from '../../../api/radiologyPricing.api';
import { billingService } from '../../../api/billing.api';

export default function RadiologyBillingPanel() {
  const client = useQueryClient();
  const [order, setOrder] = useState(null);
  const [preview, setPreview] = useState(null);
  const [charge, setCharge] = useState(null);
  const orders = useQuery({ queryKey: ['radiology-billing', 'orders'], queryFn: () => radiologyService.listOrders({ page: 0, size: 100 }) });
  const validate = useMutation({ mutationFn: (id) => radiologyPricingApi.chargePreview(id), onSuccess: setPreview });
  const createCharge = useMutation({ mutationFn: () => radiologyPricingApi.charge(order.id), onSuccess: setCharge });
  const invoice = useMutation({ mutationFn: () => billingService.createBill({ patientId: charge.patient_id, chargeIds: [charge.id],
    opdVisitId: charge.opd_visit_id, admissionId: charge.admission_id }), onSuccess: () => { client.invalidateQueries({ queryKey: ['bills'] }); setOrder(null); setPreview(null); setCharge(null); } });
  const data = orders.data?.content || orders.data?.items || [];
  const error = orders.error || validate.error || createCharge.error || invoice.error;
  return <section className="space-y-3 rounded-xl border bg-white p-4"><h2 className="text-lg font-semibold">Imaging order billing</h2><p>Review the applicable branch price, create a charge, then create an invoice for authorized collection below.</p>
    {error && <p role="alert">{error.response?.data?.message || error.message}</p>}
    {orders.isLoading ? <p>Loading imaging orders…</p> : <label>Imaging order <select className="rounded border p-2" disabled={validate.isPending || createCharge.isPending || invoice.isPending} value={order?.id || ''} onChange={(e) => {
      const selected = data.find((r) => r.id === e.target.value); setOrder(selected || null); setPreview(null); setCharge(null); invoice.reset();
      if (selected) validate.mutate(selected.id);
    }}><option value="">Select order</option>{data.filter((r) => r.status !== 'CANCELLED').map((r) => <option key={r.id} value={r.id}>{r.accessionNumber || r.id} — {r.procedureName || r.procedureId}</option>)}</select></label>}
    {!orders.isLoading && !data.length && <p>No imaging orders available in this branch.</p>}
    {preview && <div><p>Applied amount: {preview.currency || preview.radiology_currency_code} {preview.price ?? preview.unit_price}. Version: {preview.versionId || preview.radiology_pricing_version_id}</p><button className="rounded bg-blue-700 px-4 py-2 text-white" disabled={createCharge.isPending || !!charge} onClick={() => createCharge.mutate()}>Confirm imaging charge</button></div>}
    {charge && <div><p>Charge snapshot saved. Amount: {charge.radiology_currency_code} {charge.gross_amount}</p><button className="rounded border px-4 py-2" disabled={invoice.isPending || charge.status !== 'ACTIVE'} onClick={() => invoice.mutate()}>Create imaging invoice</button>{charge.status !== 'ACTIVE' && <p>This charge is already billed. Use its existing invoice.</p>}</div>}
    {invoice.isSuccess && <p role="status">Imaging invoice created. Select it below to collect payment.</p>}
  </section>;
}
