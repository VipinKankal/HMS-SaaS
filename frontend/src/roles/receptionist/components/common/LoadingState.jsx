export default function LoadingState({ label = 'Loading records' }) {
  return (
    <div aria-busy="true" aria-live="polite" className="rounded-2xl border border-border bg-white p-6">
      <span className="sr-only">{label}</span>
      <div className="flex items-center gap-3">
        <span className="size-5 animate-spin rounded-full border-2 border-blue-100 border-t-primary" aria-hidden="true" />
        <p className="text-sm text-muted">{label}…</p>
      </div>
      <div className="mt-5 grid gap-3">
        <div className="h-4 w-2/5 animate-pulse rounded bg-slate-100" />
        <div className="h-10 animate-pulse rounded bg-slate-100" />
        <div className="h-10 animate-pulse rounded bg-slate-100" />
      </div>
    </div>
  )
}

export { LoadingState }
