export default function FormField({
  id,
  label,
  required = false,
  error,
  hint,
  className = '',
  children,
}) {
  const messageId = error ? `${id}-error` : hint ? `${id}-hint` : undefined

  return (
    <div className={`flex flex-col gap-1.5 ${className}`}>
      <label className="text-sm font-medium text-ink" htmlFor={id}>
        {label}
        {required ? <span className="ml-1 text-danger" aria-hidden="true">*</span> : null}
      </label>
      {children}
      {error ? (
        <p className="text-xs font-medium text-danger" id={messageId} role="alert">
          {error}
        </p>
      ) : hint ? (
        <p className="text-xs leading-5 text-muted" id={messageId}>
          {hint}
        </p>
      ) : null}
    </div>
  )
}

export { FormField }
