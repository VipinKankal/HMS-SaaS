import { FileText } from 'lucide-react'
import { PATIENT_DOCUMENT_TYPES } from '../../../constants/clinic.js'

export default function DocumentSelection({ form }) {
  const selected = form.watch('documentSelections') || []

  return (
    <fieldset className="flex flex-col gap-3 rounded-xl border border-border bg-white p-4 sm:p-5">
      <legend className="px-1 text-sm font-semibold text-ink">Optional document selections</legend>
      <p className="flex items-start gap-2 text-xs leading-5 text-muted">
        <FileText aria-hidden="true" className="mt-0.5 shrink-0" size={15} />
        Choose document types to record. Demo mode stores metadata only; it does not upload files or verify identity documents.
      </p>
      <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
        {PATIENT_DOCUMENT_TYPES.map((documentType) => (
          <label className="flex min-h-10 cursor-pointer items-center gap-2 rounded-lg border border-border px-3 text-xs font-medium text-slate-700 hover:bg-slate-50" key={documentType}>
            <input className="accent-primary" type="checkbox" value={documentType} {...form.register('documentSelections')} />
            {documentType}
          </label>
        ))}
      </div>
      <p aria-live="polite" className="text-[11px] text-muted">{selected.length ? `${selected.length} document type${selected.length === 1 ? '' : 's'} selected.` : 'No document type selected.'}</p>
    </fieldset>
  )
}
