import { useState } from 'react';
import { billingService } from '../services/billing';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useToast } from '../hooks/useToast';

export default function Refunds() {
  const [refundData, setRefundData] = useState({
    paymentId: '',
    amount: '',
    reason: '',
    method: 'CASH',
    notes: '',
  });
  const [loading, setLoading] = useState(false);
  const { showToast } = useToast();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      await billingService.requestRefund(refundData);
      showToast({ title: 'Success', description: 'Refund request submitted', type: 'success' });
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="p-6 max-w-lg">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Request Refund</h1>
      </div>

      <form onSubmit={handleSubmit} className="bg-white p-6 rounded-lg shadow-sm border border-slate-200 space-y-4">
        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Payment ID</label>
          <Input
            value={refundData.paymentId}
            onChange={(e) => setRefundData({ ...refundData, paymentId: e.target.value })}
            placeholder="Enter payment ID"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Refund Amount</label>
          <Input
            type="number"
            value={refundData.amount}
            onChange={(e) => setRefundData({ ...refundData, amount: e.target.value })}
            placeholder="Amount"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Refund Method</label>
          <Select
            options={[
              { value: 'CASH', label: 'Cash' },
              { value: 'CARD', label: 'Card' },
              { value: 'UPI', label: 'UPI' },
              { value: 'BANK_TRANSFER', label: 'Bank Transfer' },
            ]}
            value={refundData.method}
            onChange={(v) => setRefundData({ ...refundData, method: v })}
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Reason</label>
          <Input
            value={refundData.reason}
            onChange={(e) => setRefundData({ ...refundData, reason: e.target.value })}
            placeholder="Reason for refund"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Notes</label>
          <Input
            value={refundData.notes}
            onChange={(e) => setRefundData({ ...refundData, notes: e.target.value })}
            placeholder="Additional notes"
          />
        </div>

        <Button type="submit" disabled={loading} variant="danger" className="w-full">
          {loading ? 'Submitting...' : 'Request Refund'}
        </Button>
      </form>
    </div>
  );
}