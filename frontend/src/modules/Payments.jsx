import { useState } from 'react';
import { billingService } from '../services/billing';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useToast } from '../hooks/useToast';

export default function Payments() {
  const [paymentData, setPaymentData] = useState({
    billId: '',
    amount: '',
    method: 'CASH',
    reference: '',
  });
  const [loading, setLoading] = useState(false);
  const { showToast } = useToast();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      await billingService.recordPayment(paymentData.billId, {
        amount: paymentData.amount,
        method: paymentData.method,
        reference: paymentData.reference,
      });
      showToast({ title: 'Success', description: 'Payment recorded successfully', type: 'success' });
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="p-6 max-w-lg">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Record Payment</h1>
      </div>

      <form onSubmit={handleSubmit} className="bg-white p-6 rounded-lg shadow-sm border border-slate-200 space-y-4">
        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Bill ID</label>
          <Input
            value={paymentData.billId}
            onChange={(e) => setPaymentData({ ...paymentData, billId: e.target.value })}
            placeholder="Enter bill ID"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Amount</label>
          <Input
            type="number"
            value={paymentData.amount}
            onChange={(e) => setPaymentData({ ...paymentData, amount: e.target.value })}
            placeholder="Amount"
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Payment Method</label>
          <Select
            options={[
              { value: 'CASH', label: 'Cash' },
              { value: 'CARD', label: 'Card' },
              { value: 'UPI', label: 'UPI' },
              { value: 'BANK_TRANSFER', label: 'Bank Transfer' },
              { value: 'ONLINE', label: 'Online Gateway' },
            ]}
            value={paymentData.method}
            onChange={(v) => setPaymentData({ ...paymentData, method: v })}
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Reference Number</label>
          <Input
            value={paymentData.reference}
            onChange={(e) => setPaymentData({ ...paymentData, reference: e.target.value })}
            placeholder="Reference (optional)"
          />
        </div>

        <Button type="submit" disabled={loading} variant="primary" className="w-full">
          {loading ? 'Processing...' : 'Record Payment'}
        </Button>
      </form>
    </div>
  );
}