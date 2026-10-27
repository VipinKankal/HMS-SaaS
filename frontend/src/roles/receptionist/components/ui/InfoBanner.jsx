import { AlertCircle, CheckCircle2, Info, TriangleAlert } from 'lucide-react'

const settings = {
  info: {
    icon: Info,
    classes: 'border-blue-200 bg-blue-50 text-blue-900',
  },
  warning: {
    icon: TriangleAlert,
    classes: 'border-amber-200 bg-amber-50 text-amber-950',
  },
  success: {
    icon: CheckCircle2,
    classes: 'border-green-200 bg-green-50 text-green-900',
  },
  error: {
    icon: AlertCircle,
    classes: 'border-red-200 bg-red-50 text-red-900',
  },
}

export default function InfoBanner({ variant = 'info', title, children, className = '' }) {
  const option = settings[variant] || settings.info
  const Icon = option.icon

  return (
    <div
      className={`flex items-start gap-3 rounded-xl border p-3.5 text-sm leading-5 ${option.classes} ${className}`}
      role={variant === 'error' ? 'alert' : 'status'}
    >
      <Icon aria-hidden="true" className="mt-0.5 shrink-0" size={17} />
      <div>
        {title ? <p className="font-semibold">{title}</p> : null}
        {children ? <div className={title ? 'mt-1 text-current/85' : ''}>{children}</div> : null}
      </div>
    </div>
  )
}

export { InfoBanner }
