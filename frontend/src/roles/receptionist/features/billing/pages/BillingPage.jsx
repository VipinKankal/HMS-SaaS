import { useMemo, useState } from 'react'
import { CreditCard, IndianRupee, Search, ReceiptText, CircleAlert } from 'lucide-react'
import toast from 'react-hot-toast'
import { useInvoices } from '../hooks/useBilling.js'
import { useBillingActions } from '../hooks/useBilling.js'
import { formatDate, formatCurrency } from '../../../utils/formatters.js'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { Modal } from '../../../components/ui/Modal.jsx'

export default function BillingPage() {
  const invoicesQuery = useInvoices()
  const actions = useBillingActions()
  const invoices = invoicesQuery.data ?? []
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('all')
  const [selectedInvoice, setSelectedInvoice] = useState(null)
  const visibleInvoices = useMemo(() => invoices.filter((invoice) => {
    const searchMatch = `${invoice.id} ${invoice.patientName} ${invoice.patientId} ${invoice.department}`.toLowerCase().includes(search.toLowerCase())
    const statusMatch = statusFilter === 'all' || invoice.status.toLowerCase() === statusFilter
    return searchMatch && statusMatch
  }), [invoices, search, statusFilter])
  const billed = invoices.reduce((sum, invoice) => sum + Number(invoice.amount || 0), 0)
  const outstanding = invoices.reduce((sum, invoice) => sum + Math.max(0, Number(invoice.amount || 0) - Number(invoice.paidAmount || 0)), 0)
  const settled = invoices.reduce((sum, invoice) => sum + Number(invoice.paidAmount || 0), 0)

  if (invoicesQuery.isPending) return <LoadingState label="Loading billing records" />
  if (invoicesQuery.isError) return <ErrorState message={invoicesQuery.error.message} onRetry={invoicesQuery.refetch} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader title="Billing & payments" description="Review invoice status. Payment posting is not enabled in this prototype." />
      <InfoBanner variant="warning" title="Payment posting is handled by the authorized finance backend">
        Invoice records are read from the backend. Recording a payment posts to the configured billing service and never changes clinical or financial clearance here.
      </InfoBanner>

      <section aria-label="Billing summary" className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <BillingMetric label="Billed in view" value={formatCurrency(billed)} icon={ReceiptText} />
        <BillingMetric label="Outstanding" value={formatCurrency(outstanding)} icon={CircleAlert} />
        <BillingMetric label="Recorded payments" value={formatCurrency(settled)} icon={IndianRupee} />
      </section>

      <Card>
        <CardHeader className="flex-row flex-wrap items-center justify-between gap-3">
          <div>
            <CardTitle>Invoices</CardTitle>
            <p className="mt-1 text-sm text-muted">Search supports invoice ID, patient name, or demo MRN.</p>
          </div>
          <div className="flex flex-wrap gap-2">
            <label className="relative">
              <Search aria-hidden="true" className="absolute left-3 top-1/2 -translate-y-1/2 text-muted" size={16} />
              <span className="sr-only">Search invoices</span>
              <input aria-label="Search invoices" className="h-10 w-56 rounded-lg border border-border bg-white pl-9 pr-3 text-sm outline-none focus:border-primary" onChange={(event) => setSearch(event.target.value)} placeholder="Search invoices…" type="search" value={search} />
            </label>
            <label className="rounded-lg border border-border bg-white px-3 py-2 text-sm text-slate-700">
              <span className="sr-only">Filter invoice status</span>
              <select aria-label="Filter invoice status" className="border-0 bg-transparent text-sm outline-none" onChange={(event) => setStatusFilter(event.target.value)} value={statusFilter}>
                <option value="all">All statuses</option>
                <option value="unpaid">Unpaid</option>
                <option value="part paid">Part paid</option>
                <option value="paid">Paid</option>
              </select>
            </label>
          </div>
        </CardHeader>
        <CardContent className="p-0">
          {visibleInvoices.length ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[840px] text-left text-sm">
                <caption className="sr-only">Invoice records and payment status</caption>
                <thead className="bg-slate-50 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">
                  <tr><th className="px-5 py-3">Invoice</th><th className="px-5 py-3">Patient</th><th className="px-5 py-3">Department</th><th className="px-5 py-3">Date</th><th className="px-5 py-3">Amount</th><th className="px-5 py-3">Balance</th><th className="px-5 py-3">Status</th><th className="px-5 py-3 text-right">Action</th></tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {visibleInvoices.map((invoice) => (
                    <tr key={invoice.id} className="hover:bg-slate-50/70">
                      <td className="px-5 py-3.5 font-mono text-xs font-semibold text-ink">{invoice.id}</td>
                      <td className="px-5 py-3.5"><p className="font-semibold text-ink">{invoice.patientName}</p><p className="mt-0.5 text-xs text-muted">{invoice.patientId}</p></td>
                      <td className="px-5 py-3.5 text-slate-700">{invoice.department}</td>
                      <td className="px-5 py-3.5 text-slate-700">{formatDate(invoice.invoiceDate)}</td>
                      <td className="px-5 py-3.5 text-slate-700">{formatCurrency(invoice.amount)}</td>
                      <td className="px-5 py-3.5 font-semibold text-ink">{formatCurrency(Math.max(0, Number(invoice.amount) - Number(invoice.paidAmount)))}</td>
                      <td className="px-5 py-3.5"><StatusBadge status={invoice.status} /></td>
                      <td className="px-5 py-3.5 text-right"><Button onClick={() => setSelectedInvoice(invoice)} size="sm" variant="secondary">View</Button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="p-6"><EmptyState icon={CreditCard} title="No invoices match" description="Adjust the search or status filter to see invoice records." /></div>
          )}
        </CardContent>
      </Card>

      <Modal open={Boolean(selectedInvoice)} onClose={() => setSelectedInvoice(null)} title={selectedInvoice ? `Invoice ${selectedInvoice.id}` : 'Invoice details'} description="Read-only billing information.">
        {selectedInvoice ? (
          <div className="flex flex-col gap-5">
            <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
              <Detail label="Patient" value={selectedInvoice.patientName} />
              <Detail label="Patient ID" value={selectedInvoice.patientId} />
              <Detail label="Department" value={selectedInvoice.department} />
              <Detail label="Invoice date" value={formatDate(selectedInvoice.invoiceDate)} />
              <Detail label="Billed" value={formatCurrency(selectedInvoice.amount)} />
              <Detail label="Paid" value={formatCurrency(selectedInvoice.paidAmount)} />
              <Detail label="Balance" value={formatCurrency(Math.max(0, Number(selectedInvoice.amount) - Number(selectedInvoice.paidAmount)))} />
              <Detail label="Status" value={selectedInvoice.status} />
            </dl>
            <div className="flex flex-wrap justify-end gap-2 border-t border-border pt-4">
              <Button
                onClick={() => {
                  const balance = Math.max(0, Number(selectedInvoice.amount) - Number(selectedInvoice.paidAmount))
                  if (!balance) { toast('Nothing outstanding to pay.'); return }
                  actions.recordPayment.mutateAsync({ billId: selectedInvoice.id, amount: balance }).then(() => setSelectedInvoice(null))
                }}
                disabled={actions.recordPayment.isPending}
                variant="secondary"
              ><CreditCard aria-hidden="true" size={16} /> Record payment</Button>
              <Button onClick={() => setSelectedInvoice(null)} variant="ghost">Close</Button>
            </div>
          </div>
        ) : null}
      </Modal>
    </div>
  )
}

function BillingMetric({ label, value, icon: Icon }) {
  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-3">
        <div><p className="text-xs font-semibold text-muted">{label}</p><p className="mt-1 text-xl font-bold tracking-tight text-ink">{value}</p></div>
        <span className="inline-flex size-10 items-center justify-center rounded-xl bg-blue-50 text-primary"><Icon aria-hidden="true" size={18} /></span>
      </div>
    </Card>
  )
}

function Detail({ label, value }) {
  return <div><dt className="text-xs font-medium text-muted">{label}</dt><dd className="mt-1 break-words font-semibold text-ink">{value}</dd></div>
}
