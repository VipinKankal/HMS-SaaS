import { useEffect, useRef } from 'react'
import { X } from 'lucide-react'

export default function Modal({
  open,
  onClose,
  title,
  description,
  size = 'md',
  children,
}) {
  const dialogRef = useRef(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return undefined

    if (open && !dialog.open) dialog.showModal()
    if (!open && dialog.open) dialog.close()

    return () => {
      if (dialog.open) dialog.close()
    }
  }, [open])

  if (!open) return null

  return (
    <dialog
      aria-labelledby="modal-title"
      aria-describedby={description ? 'modal-description' : undefined}
      className={`modal-shell ${size === 'drawer' ? 'modal-drawer' : ''}`}
      onCancel={(event) => {
        event.preventDefault()
        onClose?.()
      }}
      ref={dialogRef}
    >
      <div className="flex max-h-full flex-col overflow-hidden rounded-2xl bg-white">
        <header className="flex shrink-0 items-start justify-between gap-4 border-b border-border px-5 py-4 sm:px-6">
          <div>
            <h2 className="text-lg font-semibold text-ink" id="modal-title">{title}</h2>
            {description ? (
              <p className="mt-1 text-sm leading-5 text-muted" id="modal-description">{description}</p>
            ) : null}
          </div>
          <button
            aria-label="Close dialog"
            className="inline-flex size-9 shrink-0 items-center justify-center rounded-lg text-muted hover:bg-slate-100 hover:text-ink"
            onClick={onClose}
            type="button"
          >
            <X aria-hidden="true" size={18} />
          </button>
        </header>
        <div className="min-h-0 overflow-y-auto p-5 sm:p-6">{children}</div>
      </div>
    </dialog>
  )
}

export { Modal }
