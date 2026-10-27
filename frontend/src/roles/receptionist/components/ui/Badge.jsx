const variants = {
  neutral: 'bg-slate-100 text-slate-700',
  primary: 'bg-blue-50 text-blue-700',
  success: 'bg-green-50 text-green-700',
  warning: 'bg-amber-50 text-amber-800',
  danger: 'bg-red-50 text-red-700',
  outline: 'border border-border bg-white text-muted',
}

export default function Badge({ variant = 'neutral', className = '', children }) {
  return (
    <span
      className={`inline-flex min-h-6 items-center gap-1 rounded-full px-2.5 py-1 text-[11px] font-semibold leading-none ${variants[variant] || variants.neutral} ${className}`}
    >
      {children}
    </span>
  )
}

export { Badge }
