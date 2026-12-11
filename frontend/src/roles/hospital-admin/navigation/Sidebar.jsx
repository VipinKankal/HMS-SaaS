import {
  X,
  Bell,
  Package,
  Activity,
  ScanLine,
  BedDouble,
  Building2,
  Settings2,
  UserRound,
  ChevronDown,
  ShieldCheck,
  Stethoscope,
  FlaskConical,
  UserRoundCog,
  LayoutDashboard,
} from 'lucide-react';

export default function HospitalAdminSidebar({
  sidebarOpen,
  setSidebarOpen,
  activeModule,
  selectModule,
  clinicalOpen,
  setClinicalOpen,
  facilitiesOpen,
  setFacilitiesOpen,
  canTransfer,
}) {
  return (
    <aside className={`hms-sidebar ${sidebarOpen ? 'is-open' : ''}`}>
      <div className="brand-lockup">
        <div className="brand-symbol">
          <Activity size={18} strokeWidth={2.4} />
        </div>
        <div>
          <strong>
            care<span>flow</span>
          </strong>
          <small>HOSPITAL ADMIN</small>
        </div>
        <button
          className="sidebar-close icon-button"
          onClick={() => setSidebarOpen(false)}
          aria-label="Close navigation"
        >
          <X size={18} />
        </button>
      </div>
      <div className="sidebar-label">WORKSPACE</div>
      <nav className="side-nav" aria-label="Main navigation">
        <button
          className={`nav-item ${activeModule === 'dashboard' ? 'nav-item-active' : ''}`}
          aria-current={activeModule === 'dashboard' ? 'page' : undefined}
          onClick={() => selectModule('dashboard')}
        >
          <LayoutDashboard size={17} />
          <span>Overview</span>
        </button>
        <button
          className={`nav-item ${activeModule === 'laboratory' || activeModule === 'radiology' ? 'nav-item-active' : ''}`}
          aria-expanded={clinicalOpen}
          onClick={() => setClinicalOpen((open) => !open)}
        >
          <Stethoscope size={17} />
          <span>Clinical operations</span>
          <ChevronDown size={14} className="nav-chevron" />
        </button>
        {clinicalOpen && (
          <div className="nav-group">
            <button
              className={`nav-subitem ${activeModule === 'laboratory' ? 'nav-subitem-active' : ''}`}
              aria-current={activeModule === 'laboratory' ? 'page' : undefined}
              onClick={() => selectModule('laboratory')}
            >
              <FlaskConical size={17} />
              Laboratory Management
            </button>
            <button
              className={`nav-subitem ${activeModule === 'radiology' ? 'nav-subitem-active' : ''}`}
              aria-current={activeModule === 'radiology' ? 'page' : undefined}
              onClick={() => selectModule('radiology')}
            >
              <ScanLine size={17} />
              Radiology Services
            </button>
          </div>
        )}
        <button
          className={`nav-item ${activeModule === 'facilities' || activeModule === 'ipd-packages' || activeModule === 'ipd-management' ? 'nav-item-active' : ''}`}
          aria-expanded={facilitiesOpen}
          onClick={() => setFacilitiesOpen((open) => !open)}
        >
          <Building2 size={17} />
          <span>Facilities</span>
          <ChevronDown size={14} className="nav-chevron" />
        </button>
        {facilitiesOpen && (
          <div className="nav-group">
            <button
              className={`nav-subitem ${activeModule === 'facilities' ? 'nav-subitem-active' : ''}`}
              aria-current={activeModule === 'facilities' ? 'page' : undefined}
              onClick={() => selectModule('facilities')}
            >
              <BedDouble size={17} />
              Ward / Room / Bed
            </button>
            <button
              className={`nav-subitem ${activeModule === 'ipd-packages' ? 'nav-subitem-active' : ''}`}
              aria-current={activeModule === 'ipd-packages' ? 'page' : undefined}
              onClick={() => selectModule('ipd-packages')}
            >
              <Package size={17} />
              IPD Packages
            </button>
            {canTransfer && (
              <button
                className={`nav-subitem ${activeModule === 'ipd-management' ? 'nav-subitem-active' : ''}`}
                aria-current={activeModule === 'ipd-management' ? 'page' : undefined}
                onClick={() => selectModule('ipd-management')}
              >
                <BedDouble size={17} />
                IPD Management
              </button>
            )}
          </div>
        )}
        <button
          className={`nav-item ${activeModule === 'staff' ? 'nav-item-active' : ''}`}
          aria-current={activeModule === 'staff' ? 'page' : undefined}
          onClick={() => selectModule('staff')}
        >
          <UserRoundCog size={17} />
          <span>Staff & teams</span>
        </button>
        <button className="nav-item">
          <ShieldCheck size={17} />
          <span>Access control</span>
        </button>
        <button className="nav-item">
          <Settings2 size={17} />
          <span>Configuration</span>
        </button>
        <div className="sidebar-label sidebar-label-secondary">ACCOUNT</div>
        <button
          className={`nav-item ${activeModule === 'notifications' ? 'nav-item-active' : ''}`}
          aria-current={activeModule === 'notifications' ? 'page' : undefined}
          onClick={() => selectModule('notifications')}
        >
          <Bell size={17} />
          <span>Notifications</span>
        </button>
        <button
          className={`nav-item ${activeModule === 'profile' ? 'nav-item-active' : ''}`}
          aria-current={activeModule === 'profile' ? 'page' : undefined}
          onClick={() => selectModule('profile')}
        >
          <UserRound size={17} />
          <span>My Profile</span>
        </button>
      </nav> 
    </aside>
  );
}
