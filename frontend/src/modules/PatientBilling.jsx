import { useQuery } from '@tanstack/react-query';
import { billingService } from '../services/billing';
import { Button } from '../components/Button';
import { formatDateTime } from '../lib/utils';

export default function PatientBilling() {
  const { data, isLoading, error } = useQuery({
    queryKey: ['patient-bills'],
    queryFn: () => billingService.listBills(),
  });

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading bills...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8 text-center">
        <h2 className="text-xl font-bold text-slate-900 mb-2">Error loading bills</h2>
        <p className="text-slate-600 mb-4">{error.message}</p>
        <Button onClick={() => window.location.reload()} variant="primary">
          Retry
        </Button>
      </div>
    );
  }

  const bills = data?.items || data?.data || [];

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Patient Bills</h1>
        <Button variant="primary">Create Bill</Button>
      </div>

      <div className="overflow-x-auto">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Bill #</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Patient</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Date</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Gross</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Discount</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Tax</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Grand Total</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Paid</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Balance</th>
              <th className="px-6 py-3 text-left text-xs font-medium text-slate-500 uppercase">Status</th>
              <th className="px-6 py-3 text-right text-xs font-medium text-slate-500 uppercase">Actions</th>
            </tr>
          </thead>
          <tbody className="bg-white divide-y divide-slate-200">
            {bills.map((bill) => (
              <tr key={bill.billNumber || bill.id}>
                <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-slate-900">
                  {bill.billNumber || bill.id}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-900">
                  {bill.patientName || '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500">
                  {bill.date ? formatDateTime(bill.date) : '—'}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500 text-right">
                  ${bill.grossAmount || 0}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500 text-right">
                  ${bill.discount || 0}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500 text-right">
                  ${bill.tax || 0}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm font-medium text-slate-900 text-right">
                  ${bill.grandTotal || 0}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500 text-right">
                  ${bill.paidAmount || 0}
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-sm text-slate-500 text-right">
                  ${bill.balance || 0}
                </td>
                <td className="px-6 py-4 whitespace-nowrap">
                  <span className={`inline-flex items-center rounded-full px-2 py-1 text-xs font-medium ${
                    bill.status === 'PAID' ? 'bg-green-100 text-green-800' :
                    bill.status === 'PARTIAL' ? 'bg-amber-100 text-amber-800' :
                    bill.status === 'OUTSTANDING' ? 'bg-red-100 text-red-800' :
                    'bg-slate-100 text-slate-800'
                  }`}>
                    {bill.status || 'OUTSTANDING'}
                  </span>
                </td>
                <td className="px-6 py-4 whitespace-nowrap text-right text-sm font-medium">
                  <Button variant="link" size="sm">View</Button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}