const variants = {
  primary: 'bg-primary text-white hover:bg-primary-hover focus-visible:ring-primary/30',
  secondary: 'border border-border bg-white text-ink hover:bg-slate-50 focus-visible:ring-primary/20',
  ghost: 'bg-transparent text-muted hover:bg-slate-100 hover:text-ink focus-visible:ring-primary/20',
  danger: 'bg-danger text-white hover:bg-red-800 focus-visible:ring-red-500/25',
  soft: 'bg-blue-50 text-primary hover:bg-blue-100 focus-visible:ring-primary/20',
}

const sizes = {
  sm: 'min-h-8 px-3 text-xs',
  md: 'min-h-10 px-4 text-sm',
  lg: 'min-h-11 px-5 text-sm',
  icon: 'size-10 p-0',
}

export function Button({
  variant = 'primary',
  size = 'md',
  type = 'button',
  className = '',
  children,
  ...props
}) {
  return (
    <button
      className={`inline-flex items-center justify-center gap-2 rounded-lg font-semibold transition focus-visible:outline-none focus-visible:ring-4 disabled:cursor-not-allowed disabled:opacity-50 ${variants[variant] || variants.primary} ${sizes[size] || sizes.md} ${className}`}
      type={type}
      {...props}
    >
      {children}
    </button>
  )
}
