import {
  Activity,
  BarChart3,
  BedDouble,
  CalendarDays,
  ClipboardList,
  CreditCard,
  LayoutDashboard,
  LogOut,
  Settings,
  Stethoscope,
  Ticket,
  UserPlus,
  Users,
} from 'lucide-react'
import { NavLink, useLocation, useNavigate } from 'react-router-dom'
import { clearSession } from '../../../../auth/session'

const navigation = [
  { label: 'Overview', to: '/receptionist/dashboard', icon: LayoutDashboard },
  { label: 'Patient Directory', to: '/receptionist/patients', icon: Users, section: 'Patient operations' },
  { label: 'New Registration', to: '/receptionist/patients/new', icon: UserPlus },
  { label: 'Appointments', to: '/receptionist/appointments', icon: CalendarDays, section: 'Front desk' },
  { label: 'Doctor Schedule', to: '/receptionist/doctor-schedule', icon: Stethoscope },
  { label: 'Live Queue', to: '/receptionist/queue', icon: Ticket },
  { label: 'Reports', to: '/receptionist/reports', icon: BarChart3 },
  { label: 'Billing & Payments', to: '/receptionist/billing', icon: CreditCard, section: 'Hospital operations' },
  { label: 'IPD & Admissions', to: '/receptionist/ipd', icon: BedDouble },
  { label: 'Tasks & Handover', to: '/receptionist/tasks', icon: ClipboardList },
  { label: 'Profile & Settings', to: '/receptionist/settings', icon: Settings, section: 'Workspace' },
]

function isNavigationActive(pathname, item) {
  if (item.to === '/receptionist/patients') {
    return pathname === item.to || (pathname.startsWith(`${item.to}/`) && pathname !== '/receptionist/patients/new')
  }
  return pathname === item.to
}

export default function Sidebar({ open = false, onNavigate }) {
  const location = useLocation()
  const navigate = useNavigate()

  return (
    <aside
      aria-label="Receptionist navigation"
      className={`fixed inset-y-0 left-0 z-40 flex w-[264px] flex-col border-r border-border bg-white transition-transform duration-200 lg:translate-x-0 ${open ? 'translate-x-0' : '-translate-x-full'}`}
    >
      <div className="flex h-[72px] shrink-0 items-center gap-3 border-b border-border px-5">
        <span className="inline-flex size-10 items-center justify-center rounded-xl bg-primary text-white">
          <Activity aria-hidden="true" size={21} />
        </span>
        <div className="min-w-0">
          <p className="truncate text-sm font-bold tracking-tight text-ink">HMS SaaS</p>
          <p className="truncate text-[11px] text-muted">Receptionist workspace</p>
        </div>
      </div>

      <nav className="flex-1 overflow-y-auto px-3 py-4" aria-label="Workspace sections">
        <div className="flex flex-col gap-1">
          {navigation.map((item) => {
            const Icon = item.icon
            const active = isNavigationActive(location.pathname, item)
            return (
              <div key={item.to}>
                {item.section ? (
                  <p className="px-3 pb-2 pt-4 text-[10px] font-bold uppercase tracking-[0.13em] text-slate-400">
                    {item.section}
                  </p>
                ) : null}
                <NavLink
                  aria-current={active ? 'page' : undefined}
                  className={`flex min-h-10 items-center gap-3 rounded-lg px-3 text-[13px] font-medium transition ${active ? 'bg-blue-50 text-primary' : 'text-slate-600 hover:bg-slate-50 hover:text-ink'}`}
                  onClick={onNavigate}
                  to={item.to}
                >
                  <Icon aria-hidden="true" className="shrink-0" size={17} />
                  <span>{item.label}</span>
                  {item.to === '/receptionist/queue' ? (
                    <span className="ml-auto inline-flex size-5 items-center justify-center rounded-full bg-amber-100 text-[10px] font-bold text-amber-800">3</span>
                  ) : null}
                </NavLink>
              </div>
            )
          })}
        </div>
      </nav>

      <div className="border-t border-border p-3">
        <div className="rounded-xl bg-slate-50 p-3">
          <p className="text-xs font-semibold text-ink">Reception desk</p>
          <p className="mt-1 text-[11px] text-muted">Branch A · Day shift</p>
        </div>
        <button
          className="mt-2 flex min-h-10 w-full items-center gap-3 rounded-lg px-3 text-left text-xs font-medium text-muted hover:bg-slate-50 hover:text-ink"
          onClick={() => {
            clearSession('logout')
            navigate('/login', { replace: true })
          }}
          type="button"
        >
          <LogOut aria-hidden="true" size={16} />
          Sign out
        </button>
      </div>
    </aside>
  )
}
