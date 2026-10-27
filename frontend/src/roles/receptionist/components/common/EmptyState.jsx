import { Inbox } from 'lucide-react'

export default function EmptyState({ title = 'No records found', description, action, icon: Icon = Inbox }) {
  return (
    <div className="flex flex-col items-center justify-center px-6 py-12 text-center">
      <span className="inline-flex size-12 items-center justify-center rounded-2xl bg-slate-100 text-muted">
        <Icon aria-hidden="true" size={22} />
      </span>
      <h3 className="mt-4 text-base font-semibold text-ink">{title}</h3>
      {description ? <p className="mt-1 max-w-md text-sm leading-5 text-muted">{description}</p> : null}
      {action ? <div className="mt-4">{action}</div> : null}
    </div>
  )
}

export { EmptyState }
