import { AlertCircle, RefreshCw } from 'lucide-react'
import { Button } from '../ui/Button.jsx'

export default function ErrorState({ message = 'Could not load this data.', onRetry }) {
  return (
    <div className="rounded-2xl border border-red-200 bg-white p-6" role="alert">
      <div className="flex items-start gap-3">
        <AlertCircle aria-hidden="true" className="mt-0.5 shrink-0 text-danger" size={20} />
        <div className="min-w-0">
          <h2 className="font-semibold text-ink">Data unavailable</h2>
          <p className="mt-1 text-sm leading-5 text-muted">{message}</p>
          {onRetry ? (
            <Button className="mt-4" onClick={onRetry} size="sm" variant="secondary">
              <RefreshCw aria-hidden="true" size={15} />
              Retry
            </Button>
          ) : null}
        </div>
      </div>
    </div>
  )
}

export { ErrorState }
