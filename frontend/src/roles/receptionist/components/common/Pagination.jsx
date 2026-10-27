import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '../ui/Button.jsx'

export default function Pagination({ page, pageCount, onPageChange, total, pageSize }) {
  if (pageCount <= 1) return null
  const start = total === 0 ? 0 : (page - 1) * pageSize + 1
  const end = Math.min(page * pageSize, total)

  return (
    <nav aria-label="Patient table pages" className="flex flex-col gap-3 border-t border-border px-5 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-6">
      <p className="text-xs text-muted" aria-live="polite">
        Showing <span className="font-semibold text-ink">{start}–{end}</span> of <span className="font-semibold text-ink">{total}</span> records
      </p>
      <div className="flex items-center gap-2">
        <Button
          aria-label="Previous page"
          disabled={page <= 1}
          onClick={() => onPageChange(page - 1)}
          size="sm"
          variant="secondary"
        >
          <ChevronLeft aria-hidden="true" size={15} />
          Previous
        </Button>
        <span className="min-w-16 text-center text-xs font-medium text-muted" aria-current="page">
          Page {page} of {pageCount}
        </span>
        <Button
          aria-label="Next page"
          disabled={page >= pageCount}
          onClick={() => onPageChange(page + 1)}
          size="sm"
          variant="secondary"
        >
          Next
          <ChevronRight aria-hidden="true" size={15} />
        </Button>
      </div>
    </nav>
  )
}

export { Pagination }
