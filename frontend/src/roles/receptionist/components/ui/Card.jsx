export function Card({ as: Element = 'section', className = '', children, ...props }) {
  return (
    <Element className={`rounded-2xl border border-border bg-white shadow-sm ${className}`} {...props}>
      {children}
    </Element>
  )
}

export function CardHeader({ className = '', children }) {
  return <div className={`flex flex-col gap-1.5 p-5 sm:p-6 ${className}`}>{children}</div>
}

export function CardTitle({ className = '', children }) {
  return <h2 className={`text-base font-semibold tracking-tight text-ink ${className}`}>{children}</h2>
}

export function CardDescription({ className = '', children }) {
  return <p className={`text-sm leading-5 text-muted ${className}`}>{children}</p>
}

export function CardContent({ className = '', children }) {
  return <div className={`px-5 pb-5 sm:px-6 sm:pb-6 ${className}`}>{children}</div>
}
