import { Bell, Menu, Search, UserRound } from 'lucide-react'
import toast from 'react-hot-toast'
import { useLocation, useNavigate } from 'react-router-dom'
import Badge from '../ui/Badge.jsx'

function getPageLabel(pathname) {
  if (pathname.endsWith('/patients/new')) return 'New registration'
  if (pathname.includes('/patients/')) return 'Patient profile'
  if (pathname.endsWith('/patients')) return 'Patient directory'
  if (pathname.endsWith('/appointments')) return 'Appointments'
  if (pathname.endsWith('/doctor-schedule')) return 'Doctor schedule'
  if (pathname.endsWith('/queue')) return 'Live queue'
  if (pathname.endsWith('/billing')) return 'Billing & payments'
  if (pathname.endsWith('/ipd')) return 'IPD & admissions'
  if (pathname.endsWith('/tasks')) return 'Tasks & handover'
  if (pathname.endsWith('/settings')) return 'Profile & settings'
  return 'Overview'
}

export default function Header({ onMenuClick }) {
  const location = useLocation()
  const navigate = useNavigate()
  const today = new Intl.DateTimeFormat('en-IN', { weekday: 'short', day: '2-digit', month: 'short' }).format(new Date())

  return (
    <header className="sticky top-0 z-30 flex min-h-[72px] items-center justify-between gap-3 border-b border-border bg-white/95 px-4 backdrop-blur sm:px-6 lg:px-8">
      <div className="flex min-w-0 items-center gap-3">
        <button
          aria-label="Open navigation"
          className="inline-flex size-9 shrink-0 items-center justify-center rounded-lg text-muted hover:bg-slate-100 lg:hidden"
          onClick={onMenuClick}
          type="button"
        >
          <Menu aria-hidden="true" size={20} />
        </button>
        <div className="min-w-0">
          <p className="truncate text-sm font-semibold text-ink">{getPageLabel(location.pathname)}</p>
          <p className="hidden text-[11px] text-muted sm:block">Reception desk · {today}</p>
        </div>
      </div>

      <div className="flex shrink-0 items-center gap-2 sm:gap-3">
        <Badge className="hidden sm:inline-flex" variant="primary">API mode</Badge>
        <div className="hidden items-center gap-2 rounded-lg border border-border bg-white px-3 py-2 xl:flex">
          <Search aria-hidden="true" className="text-muted" size={15} />
          <span className="text-xs text-muted">Use page filters to find records</span>
        </div>
        <button
          aria-label="Notifications"
          className="relative inline-flex size-9 items-center justify-center rounded-lg text-muted hover:bg-slate-100 hover:text-ink"
          onClick={() => toast('No new workspace notifications.')}
          type="button"
        >
          <Bell aria-hidden="true" size={18} />
          <span className="absolute right-2 top-2 size-1.5 rounded-full bg-amber-500" aria-hidden="true" />
        </button>
        <button
          aria-label="Open profile and settings"
          className="inline-flex items-center gap-2 rounded-lg p-1.5 pr-2 text-left hover:bg-slate-50"
          onClick={() => navigate('/receptionist/settings')}
          type="button"
        >
          <span className="inline-flex size-8 items-center justify-center rounded-full bg-blue-100 text-xs font-bold text-primary">AR</span>
          <span className="hidden sm:block">
            <span className="block text-xs font-semibold text-ink">A. Receptionist</span>
            <span className="block text-[10px] text-muted">Front desk</span>
          </span>
          <UserRound aria-hidden="true" className="sr-only" size={15} />
        </button>
      </div>
    </header>
  )
}
