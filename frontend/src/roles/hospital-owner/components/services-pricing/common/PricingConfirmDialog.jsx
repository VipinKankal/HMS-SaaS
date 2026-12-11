import { X } from 'lucide-react';

export default function PricingConfirmDialog({
  open,
  title,
  eyebrow,
  subtitle,
  children,
  onConfirm,
  onCancel,
  confirmIcon,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  confirmDisabled = false,
}) {
  if (!open) return null;

  return (
    <div className="modal-backdrop" onClick={onCancel}>
      <section
        className="dialog"
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onClick={(event) => event.stopPropagation()}
      >
        <div className="dialog-head">
          <div>
            <span className="eyebrow">{eyebrow}</span>
            <h2>{title}</h2>
            <p>{subtitle}</p>
          </div>
          <button className="icon-button" onClick={onCancel} aria-label="Close">
            <X size={18} />
          </button>
        </div>
        {children}
        <div className="dialog-actions">
          <button type="button" className="secondary-button" onClick={onCancel}>
            {cancelLabel}
          </button>
          <button
            type="button"
            className="primary-button"
            disabled={confirmDisabled}
            onClick={onConfirm}
          >
            {confirmIcon}
            {confirmLabel}
          </button>
        </div>
      </section>
    </div>
  );
}
