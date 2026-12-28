'use strict';

import { useRef, useState, useEffect } from 'react';
import { X, FolderOpen, AlertCircle, ChevronDown, UploadCloud, ExternalLink } from 'lucide-react';

import { formatFileSize } from '../../lib/format';
import { MAX_DOCUMENT_COUNT } from './definitions';

export function Field({ id, label, required, error, hint, className = '', children }) {
  return (
    <div className={`flex min-w-0 flex-col gap-1.5 ${className}`}>
      <label htmlFor={id} className="text-[12.5px] font-semibold tracking-[0.005em] text-ink-soft">
        {label}
        {required && (
          <span className="ml-0.5 text-signal" aria-hidden="true">
            *
          </span>
        )}
      </label>
      {children}
      {error ? (
        <p
          id={`${id}-error`}
          role="alert"
          className="text-[12px] font-medium leading-snug text-signal-strong"
        >
          {error}
        </p>
      ) : hint ? (
        <p className="text-[12px] leading-snug text-ink-faint">{hint}</p>
      ) : null}
    </div>
  );
}
export function TextInput({ error, className = '', ...props }) {
  const describedBy = [props['aria-describedby'], error ? `${props.id}-error` : '']
    .filter(Boolean)
    .join(' ') || undefined;
  return (
    <input
      {...props}
      aria-invalid={error ? true : void 0}
      aria-describedby={describedBy}
      className={`input ${className}`}
    />
  );
}
export function TextAreaInput({ error, className = '', ...props }) {
  const describedBy = [props['aria-describedby'], error ? `${props.id}-error` : '']
    .filter(Boolean)
    .join(' ') || undefined;
  return (
    <textarea
      {...props}
      aria-invalid={error ? true : void 0}
      aria-describedby={describedBy}
      className={`input ${className}`}
    />
  );
}
export function SelectInput({ error, placeholder, options, className = '', ...props }) {
  const describedBy = [props['aria-describedby'], error ? `${props.id}-error` : '']
    .filter(Boolean)
    .join(' ') || undefined;
  return (
    <div className="relative">
      <select
        {...props}
        aria-invalid={error ? true : void 0}
        aria-describedby={describedBy}
        className={`input ${className}`}
      >
        <option value="">{placeholder}</option>
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <ChevronDown
        size={15}
        aria-hidden="true"
        className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-ink-faint"
      />
    </div>
  );
}
export function PhoneInput({ error, prefix, className = '', ...props }) {
  const describedBy = [props['aria-describedby'], error ? `${props.id}-error` : '']
    .filter(Boolean)
    .join(' ') || undefined;
  return (
    <div className={`phone-input ${prefix ? 'phone-input-with-prefix' : ''}`}>
      {prefix && (
        <span className="phone-input-prefix" aria-hidden="true">
          {prefix}
        </span>
      )}
      <input
        {...props}
        inputMode="numeric"
        autoComplete="off"
        aria-invalid={error ? true : void 0}
        aria-describedby={describedBy}
        className={`input phone-input-control ${className}`}
      />
    </div>
  );
}
function DocumentRow({ document: document2, documentType, onView, onRemove }) {
  const isPdf = document2.file.type === 'application/pdf';
  return (
    <li className="document-row">
      <div className="document-row-info">
        {isPdf ? (
          <span className="grid h-11 w-10 shrink-0 place-items-center rounded-md border border-brand-line bg-brand-tint font-mono text-[10px] font-semibold text-brand">
            PDF
          </span>
        ) : document2.previewUrl ? (
          <img
            src={document2.previewUrl}
            alt=""
            className="h-11 w-10 shrink-0 rounded-md border border-line object-cover"
          />
        ) : (
          <span className="grid h-11 w-10 shrink-0 place-items-center rounded-md border border-brand-line bg-brand-tint font-mono text-[10px] font-semibold text-brand">
            IMG
          </span>
        )}
        <div className="document-row-metadata">
          <p className="truncate text-[13px] font-medium text-ink">{document2.file.name}</p>
          <div className="document-row-details">
            <span>{formatFileSize(document2.file.size)}</span>
            {documentType && <span className="document-type-chip">{documentType}</span>}
          </div>
        </div>
      </div>
      <div className="document-row-actions">
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => onView(document2)}>
          View
        </button>
        <button
          type="button"
          className="btn btn-ghost btn-sm text-signal-strong hover:bg-signal-tint"
          onClick={() => onRemove(document2.id)}
        >
          Remove
        </button>
      </div>
    </li>
  );
}
export function DocumentUpload({ documents, documentType, errors, onAdd, onRemove, onView }) {
  const inputRef = useRef(null);
  const [dragging, setDragging] = useState(false);
  return (
    <div>
      <p className="text-[12.5px] font-semibold tracking-[0.005em] text-ink-soft">
        Upload ID proof documents
      </p>
      <div
        onDragEnter={(event) => {
          event.preventDefault();
          setDragging(true);
        }}
        onDragOver={(event) => {
          event.preventDefault();
          setDragging(true);
        }}
        onDragLeave={(event) => {
          if (!event.currentTarget.contains(event.relatedTarget)) {
            setDragging(false);
          }
        }}
        onDrop={(event) => {
          event.preventDefault();
          setDragging(false);
          onAdd(Array.from(event.dataTransfer.files));
        }}
        className={`document-upload-zone mt-1.5 ${dragging ? 'is-dragging' : ''}`}
      >
        <span className="document-upload-icon" aria-hidden="true">
          <UploadCloud size={18} />
        </span>
        <div className="document-upload-copy">
          <p className="document-upload-prompt">Drop documents here, or</p>
          <p className="document-upload-hint">
            PDF, JPEG or PNG · up to 5 MB each · maximum {MAX_DOCUMENT_COUNT} files
          </p>
        </div>
        <button
          type="button"
          onClick={() => inputRef.current?.click()}
          className="document-upload-browse"
        >
          <FolderOpen size={15} aria-hidden="true" />
          Browse files
        </button>
        <span className="document-upload-count">
          {documents.length} / {MAX_DOCUMENT_COUNT}
        </span>
        <input
          ref={inputRef}
          type="file"
          multiple
          accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
          aria-label="Upload ID proof documents"
          className="sr-only"
          onChange={(event) => {
            const files = Array.from(event.target.files ?? []);
            if (files.length > 0) onAdd(files);
            event.target.value = '';
          }}
        />
      </div>

      <div className="document-upload-feedback" aria-live="polite">
        {errors.length > 0 && (
          <ul role="alert" className="document-upload-errors">
            {errors.map((error) => (
              <li key={error}>
                <AlertCircle size={13} aria-hidden="true" />
                <span>{error}</span>
              </li>
            ))}
          </ul>
        )}
      </div>

      {documents.length > 0 && (
        <ul className="mt-3 grid gap-2">
          {documents.map((document2) => (
            <DocumentRow
              key={document2.id}
              document={document2}
              documentType={documentType}
              onView={onView}
              onRemove={onRemove}
            />
          ))}
        </ul>
      )}
    </div>
  );
}
export function DocumentPreviewDialog({ file, onClose }) {
  const dialogRef = useRef(null);
  const closeButtonRef = useRef(null);
  const restoreFocusRef = useRef(null);
  useEffect(() => {
    if (!file) return undefined;
    restoreFocusRef.current = document.activeElement;
    closeButtonRef.current?.focus();
    const handleKey = (event) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        onClose();
        return;
      }
      if (event.key !== 'Tab') return;
      const focusable = dialogRef.current?.querySelectorAll(
        'button:not(:disabled), a[href], [tabindex]:not([tabindex="-1"])'
      );
      if (!focusable?.length) return;
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    };
    document.addEventListener('keydown', handleKey);
    return () => {
      document.removeEventListener('keydown', handleKey);
      restoreFocusRef.current?.focus?.();
    };
  }, [file, onClose]);
  if (!file) return null;
  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center bg-[#0f1f1a]/50 p-8"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-label={`Preview ${file.file.name}`}
        className="animate-fade flex max-h-[88vh] w-full max-w-[880px] flex-col overflow-hidden rounded-2xl border border-line bg-surface shadow-[0_24px_70px_-24px_rgba(15,31,26,0.55)]"
      >
        <header className="flex items-center justify-between gap-4 border-b border-line-soft px-5 py-3.5">
          <div className="min-w-0">
            <p className="truncate text-[13.5px] font-semibold text-ink">{file.file.name}</p>
            <p className="mt-0.5 text-[12px] text-ink-faint">{formatFileSize(file.file.size)}</p>
          </div>
          <button
            ref={closeButtonRef}
            type="button"
            aria-label="Close preview"
            onClick={onClose}
            className="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg border border-line text-ink-soft transition-colors hover:bg-mist hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand"
          >
            <X size={17} aria-hidden="true" />
          </button>
        </header>
        {!file.previewUrl ? (
          <p className="px-6 py-16 text-center text-[13px] text-ink-soft">
            A local preview is unavailable in this browser.
          </p>
        ) : file.file.type === 'application/pdf' ? (
          <div className="relative h-[68vh] w-full bg-mist">
            <iframe
              title={`Preview of ${file.file.name}`}
              src={file.previewUrl}
              className="absolute inset-0 h-full w-full border-0"
            />
          </div>
        ) : (
          <img
            src={file.previewUrl}
            alt={`Preview of ${file.file.name}`}
            className="max-h-[68vh] max-w-full self-center bg-mist object-contain"
          />
        )}
        <footer className="flex items-center justify-between gap-4 border-t border-line-soft bg-mist px-5 py-3">
          <p className="text-[12px] text-ink-faint">
            Preview is generated from the attached file on this device.
          </p>
          {file.previewUrl && (
            <a
              href={file.previewUrl}
              target="_blank"
              rel="noreferrer"
              className="inline-flex shrink-0 items-center gap-1.5 rounded text-[12.5px] font-semibold text-brand transition-colors hover:text-brand-strong focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand"
            >
              <ExternalLink size={13} aria-hidden="true" />
              Open in new tab
            </a>
          )}
        </footer>
      </section>
    </div>
  );
}
