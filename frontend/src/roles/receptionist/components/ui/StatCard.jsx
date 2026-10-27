import { Card } from './Card.jsx'

const accents = {
  blue: 'bg-blue-50 text-primary',
  green: 'bg-green-50 text-green-700',
  amber: 'bg-amber-50 text-amber-700',
  slate: 'bg-slate-100 text-slate-700',
  red: 'bg-red-50 text-danger',
}

export default function StatCard({ label, value, detail, icon: Icon, accent = 'blue' }) {
  return (
    <Card className="p-5">
      <div className="flex items-start justify-between gap-4">
        <div className="min-w-0">
          <p className="text-sm font-medium text-muted">{label}</p>
          <p className="mt-2 text-2xl font-semibold tracking-tight text-ink">{value}</p>
          {detail ? <p className="mt-1 text-xs text-muted">{detail}</p> : null}
        </div>
        {Icon ? (
          <span className={`inline-flex size-10 shrink-0 items-center justify-center rounded-xl ${accents[accent] || accents.blue}`}>
            <Icon aria-hidden="true" size={19} />
          </span>
        ) : null}
      </div>
    </Card>
  )
}

export { StatCard }
