import { Activity } from 'lucide-react'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { formatDate } from '../../../utils/formatters.js'

export default function TimelineTab({ patient }) {
  const events = [...(patient.timeline || [])].sort((first, second) => new Date(second.date) - new Date(first.date))

  return (
    <Card>
      <CardHeader>
        <CardTitle>Record timeline</CardTitle>
        <p className="text-sm text-muted">An audit-ready view. The production service must provide authoritative event history.</p>
      </CardHeader>
      <CardContent>
        {events.length ? (
          <ol className="flex flex-col">
            {events.map((event, index) => (
              <li key={event.id} className="relative flex gap-4 pb-6 last:pb-0">
                {index < events.length - 1 && <span aria-hidden="true" className="absolute left-[11px] top-7 h-full w-px bg-border" />}
                <span className="relative z-10 mt-0.5 flex size-6 shrink-0 items-center justify-center rounded-full border border-primary/20 bg-blue-50 text-primary"><Activity size={13} aria-hidden="true" /></span>
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="font-semibold text-ink">{event.label}</p>
                    <time dateTime={event.date} className="text-xs text-muted">{formatDate(event.date)}</time>
                  </div>
                  {event.detail && <p className="mt-1 text-sm text-muted">{event.detail}</p>}
                </div>
              </li>
            ))}
          </ol>
        ) : (
          <EmptyState icon={Activity} title="No timeline events" description="This patient has no visible events in the selected branch." />
        )}
      </CardContent>
    </Card>
  )
}
