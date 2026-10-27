import { isRouteErrorResponse, useRouteError } from 'react-router-dom'
import { AlertCircle } from 'lucide-react'
import { Link } from 'react-router-dom'

export default function RouteErrorPage() {
  const error = useRouteError()
  const message = isRouteErrorResponse(error)
    ? `${error.status} ${error.statusText}`
    : 'The requested page could not be loaded.'

  return (
    <section className="mx-auto max-w-2xl rounded-2xl border border-border bg-white p-8 shadow-sm">
      <AlertCircle aria-hidden="true" className="text-warning" size={24} />
      <h1 className="mt-4 text-xl font-semibold text-ink">Page unavailable</h1>
      <p className="mt-2 text-sm text-muted">{message}</p>
      <Link
        className="mt-5 inline-flex min-h-10 items-center rounded-lg bg-primary px-4 text-sm font-semibold text-white hover:bg-primary-hover"
        to="/receptionist/dashboard"
      >
        Return to dashboard
      </Link>
    </section>
  )
}
