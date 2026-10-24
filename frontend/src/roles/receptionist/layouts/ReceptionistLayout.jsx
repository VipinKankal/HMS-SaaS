import { useMemo, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { Activity, BedDouble, CalendarDays, ChartNoAxesCombined, ChevronLeft, ClipboardList, CreditCard, LayoutDashboard, LogOut, Menu, Search, Stethoscope, UserRoundPlus, Users, X } from 'lucide-react';
import { clearSession } from '../../../auth/session';
import { useSession } from '../../../shared/hooks/useSession';
import NotificationBell from '../../../shared/notifications/NotificationBell';
import { groups, screens } from '../screens';

const icons = { dashboard: LayoutDashboard, patients: Users, registration: UserRoundPlus, appointments: CalendarDays, queue: Activity, ipd: BedDouble, billing: CreditCard, tasks: ClipboardList, reports: ChartNoAxesCombined, profile: Stethoscope };
const firstScreen = { dashboard: 'overview', patients: 'directory', registration: 'new-patient', appointments: 'appointment-list', queue: 'live-queue', ipd: 'ipd-overview', billing: 'billing-overview', tasks: 'task-board', reports: 'daily-reports', profile: 'my-profile' };
const aliasSlug = { '/receptionist/dashboard': 'overview', '/receptionist/patients': 'directory', '/receptionist/registration': 'new-patient', '/receptionist/appointments': 'appointment-list', '/receptionist/queue': 'live-queue', '/receptionist/ipd': 'ipd-overview', '/receptionist/billing': 'billing-overview', '/receptionist/tasks': 'task-board', '/receptionist/worklist': 'daily-worklist', '/receptionist/profile': 'my-profile' };

export default function ReceptionistLayout() {
  const location = useLocation();
  const navigate = useNavigate();
  const { organization, selectedBranch, branches, user } = useSession();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [searchText, setSearchText] = useState('');
  const [mobileSearchOpen, setMobileSearchOpen] = useState(false);
  const branchName = branches.find((branch) => branch.id === selectedBranch)?.name || 'Assigned branch';
  const current = useMemo(() => screens.find((screen) => screen.path === location.pathname)
    || screens.find((screen) => screen.slug === aliasSlug[location.pathname])
    || screens.find((screen) => screen.slug === location.pathname.split('/').at(-1)), [location.pathname]);
  const activeGroup = groups.find((group) => group.base === current?.base) || groups.find((group) => group.base === 'dashboard');
  const isPatientDirectory = current?.base === 'patients' && current?.slug === 'directory';
  const goToSearch = (event) => {
    event.preventDefault();
    const value = searchText.trim();
    if (!value) return;
    navigate('/receptionist/patients', { state: { search: value } });
    setSearchText('');
    setMobileOpen(false);
  };
  const sidebar = <aside className={`rp-sidebar ${collapsed ? 'rp-sidebar-collapsed' : ''}`}>
    <div className="rp-brand"><span className="rp-brand-mark"><Stethoscope size={20}/></span>{!collapsed && <div><strong>{organization?.name || 'HMS SaaS'}</strong><small>Receptionist Portal</small></div>}<button type="button" className="rp-collapse" aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'} onClick={() => setCollapsed((value) => !value)}><ChevronLeft size={16}/></button></div>
    <div className="rp-sidebar-caption">{collapsed ? '' : 'Workspace'}</div>
    <nav className="rp-nav" aria-label="Receptionist workflows">
      {groups.filter((group) => group.base !== 'auth').map((group) => {
        const Icon = icons[group.base] || Activity;
        return <NavLink key={group.base} to={`/receptionist/${group.base}/${firstScreen[group.base]}`} onClick={() => setMobileOpen(false)} title={group.title} className={`rp-nav-link ${activeGroup.base === group.base ? 'rp-nav-active' : ''}`}><Icon size={18}/>{!collapsed && <span>{group.base === 'ipd' ? 'IPD Admissions & Discharges' : group.base === 'profile' ? 'Profile & Settings' : group.title}</span>}</NavLink>;
      })}
    </nav>
    <div className="rp-sidebar-bottom"><div className="rp-hospital-label">HMS Healthcare</div><button type="button" onClick={() => { clearSession('logout'); navigate('/login', { replace: true }); }} className="rp-logout"><LogOut size={17}/>{!collapsed && 'Secure logout'}</button></div>
  </aside>;

  return <div className="rp-shell">
    <div className="rp-desktop-sidebar">{sidebar}</div>
    {mobileOpen && <div className="rp-mobile-overlay"><button type="button" aria-label="Close navigation" className="rp-overlay-close" onClick={() => setMobileOpen(false)}/><div className="rp-mobile-sidebar">{sidebar}<button type="button" aria-label="Close navigation" className="rp-mobile-x" onClick={() => setMobileOpen(false)}><X size={20}/></button></div></div>}
    <div className="rp-main">
      <header className="rp-header">
        <button type="button" aria-label="Open navigation" className="rp-menu-button" onClick={() => setMobileOpen(true)}><Menu size={20}/></button>
        <div className="rp-header-context"><p>{organization?.name || 'HMS SaaS'}</p><small>{branchName}</small></div>
        <button type="button" className="rp-mobile-search-toggle" aria-label={mobileSearchOpen ? 'Close patient search' : 'Open patient search'} onClick={() => setMobileSearchOpen((open) => !open)}>{mobileSearchOpen ? <X size={18}/> : <Search size={18}/>}</button>
        <form className={`rp-search ${mobileSearchOpen ? 'rp-search-open' : ''}`} onSubmit={goToSearch}><Search size={17}/><input aria-label="Search patients" value={searchText} onChange={(event) => setSearchText(event.target.value)} placeholder="Search patient, UHID, mobile..."/><button type="submit">Search</button></form>
        <div className="rp-branch-chip"><span/>{branchName}</div>
        <NotificationBell inboxPath="/receptionist/notifications" className="rp-notifications"/>
        <div className="rp-user"><span className="rp-avatar">{(user?.firstName || user?.email || 'R').slice(0, 1).toUpperCase()}</span><div><strong>{[user?.firstName, user?.lastName].filter(Boolean).join(' ') || user?.email || 'Receptionist'}</strong><small>Receptionist · {branchName}</small></div></div>
      </header>
      <main className="rp-content">
        {current && !isPatientDirectory && <div className="rp-page-heading"><div><div className="rp-breadcrumb">Receptionist Portal <span>›</span> {current.group}</div><h1>{current.title}</h1><p>{current.description}</p></div><span className="rp-date">{new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date())} · {branchName}</span></div>}
        {activeGroup && activeGroup.base !== 'queue' && !isPatientDirectory && <nav className="rp-screen-tabs" aria-label={`${activeGroup.title} screens`}>{activeGroup.items.map((screen) => <Link key={screen.slug} to={screen.path} className={`rp-screen-tab ${current?.slug === screen.slug ? 'rp-screen-tab-active' : ''}`}>{screen.title}</Link>)}</nav>}
        <Outlet/>
        <footer className="rp-footer">HMS SaaS · Receptionist Portal · Connected to HMS SaaS API</footer>
      </main>
    </div>
  </div>;
}
