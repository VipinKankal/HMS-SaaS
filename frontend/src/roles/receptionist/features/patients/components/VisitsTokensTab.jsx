import { CalendarClock, Printer, Ticket } from 'lucide-react'
import toast from 'react-hot-toast'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { formatDate } from '../../../utils/formatters.js'

export default function VisitsTokensTab({ patient }) {
  const visits = patient.visits || []

  function handlePrint(visit) {
    if (visit.token?.startsWith('DEMO-')) {
      toast('This is a synthetic demo token. Official reprints require a backend-issued token; no official document was printed.')
      return
    }
    toast.error('A backend-issued print service is not configured; no token was printed.')
  }

  return (
    <div className="flex flex-col gap-5">
      <InfoBanner variant="info" title="Tokens are backend-issued">
        Demo tokens are static, synthetic examples. This interface never creates or increments a real visit token in the browser.
      </InfoBanner>
      <Card>
        <CardHeader>
          <CardTitle>Visit history & tokens</CardTitle>
          <p className="text-sm text-muted">Records are scoped to this patient and the configured branch.</p>
        </CardHeader>
        <CardContent>
          {visits.length ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[690px] text-left text-sm">
                <thead className="border-b border-border text-xs uppercase tracking-wide text-muted">
                  <tr><th className="py-3 pr-4 font-semibold">Visit date</th><th className="py-3 pr-4 font-semibold">Department</th><th className="py-3 pr-4 font-semibold">Provider</th><th className="py-3 pr-4 font-semibold">Visit status</th><th className="py-3 pr-4 font-semibold">Token</th><th className="py-3 font-semibold">Action</th></tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {visits.map((visit) => (
                    <tr key={visit.id}>
                      <td className="py-3 pr-4 text-muted">{formatDate(visit.date)}</td>
                      <td className="py-3 pr-4 font-medium text-ink">{visit.department}</td>
                      <td className="py-3 pr-4 text-muted">{visit.doctor}</td>
                      <td className="py-3 pr-4"><StatusBadge status={visit.status} /></td>
                      <td className="py-3 pr-4"><span className="inline-flex items-center gap-1.5 font-mono text-xs text-muted"><Ticket size={14} aria-hidden="true" />{visit.token || 'Not issued'}</span></td>
                      <td className="py-3"><Button variant="secondary" size="sm" onClick={() => handlePrint(visit)} disabled={!visit.token} aria-label={`Reprint token ${visit.token || 'not issued'}`}><Printer size={14} aria-hidden="true" />Reprint</Button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState icon={CalendarClock} title="No visit records" description="Visit records and tokens will appear here when returned by the backend." />
          )}
        </CardContent>
      </Card>
    </div>
  )
}
