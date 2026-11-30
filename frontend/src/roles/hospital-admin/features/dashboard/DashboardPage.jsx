import './DashboardPage.css';

import {
  Users,
  MapPin,
  FileText,
  Building2,
  UserRound,
  ArrowRight,
  CalendarDays,
  CheckCircle2,
  FlaskConical,
  UserRoundCog,
  ClipboardList,
  BadgeDollarSign,
} from 'lucide-react';

const quickAccess = [
  {
    title: 'Staff Management',
    description: 'View and manage branch staff',
    icon: UserRoundCog,
    destination: 'staff',
    tone: 'blue',
  },
  {
    title: 'Services',
    description: 'Open configured clinical services',
    icon: FlaskConical,
    destination: 'radiology',
    tone: 'teal',
  },
  {
    title: 'Price Management',
    description: 'View price management access',
    icon: BadgeDollarSign,
    destination: 'price-management',
    tone: 'amber',
  },
  {
    title: 'Departments',
    description: 'Open branch department access',
    icon: ClipboardList,
    destination: 'departments',
    tone: 'violet',
  },
  {
    title: 'Branches',
    description: 'View assigned branch information',
    icon: Building2,
    destination: 'branches',
    tone: 'blue',
  },
  {
    title: 'My Profile',
    description: 'Review your account information',
    icon: UserRound,
    destination: 'profile',
    tone: 'teal',
  },
];

export function HospitalAdminDashboard({
  onNavigate,
  profile,
  overview,
  loading,
  error,
  onRetry,
}) {
  const dashboard = overview?.dashboard;
  const branches = overview?.branches ?? [];
  const totalStaff = dashboard?.totalStaff ?? 0;
  const activeStaff = dashboard?.activeStaff ?? 0;
  const inactiveStaff = dashboard?.inactiveStaff ?? 0;
  const activeServices = overview?.activeServices ?? 0;
  const currentBranch = profile?.branchName
    ? profile
    : branches[0]
      ? { branchName: branches[0].name, branchCode: branches[0].code }
      : {};
  const today = new Intl.DateTimeFormat('en-US', {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
    year: 'numeric',
  }).format(new Date());
  const metricValue = (value) => (loading ? '—' : value);

  return (
    <main className="page-content admin-page">
      <div className="breadcrumbs">
        <span>Hospital Admin</span>
        <ArrowRight size={13} aria-hidden="true" />
        <strong>Overview</strong>
      </div>

      <section className="admin-welcome" aria-labelledby="dashboard-title">
        <div>
          <span className="eyebrow">BRANCH WORKSPACE</span>
          <h1 id="dashboard-title">
            Welcome, {profile?.fullName?.split(' ')[0] || 'Hospital Admin'}
          </h1>
          <p>
            Operational overview for <strong>{currentBranch.branchName || 'your branch'}</strong>.
          </p>
        </div>
        <div className="admin-date">
          <span>
            <CalendarDays size={14} aria-hidden="true" /> {today}
          </span>
          <span className="admin-role">
            <CheckCircle2 size={13} aria-hidden="true" /> {profile?.role || 'Hospital Admin'}
          </span>
        </div>
      </section>

      {error && (
        <div className="admin-prototype-note" role="alert">
          <FileText size={14} aria-hidden="true" />
          <span>
            <strong>Dashboard could not be loaded</strong>
            <span className="note-divider">·</span>
            {error}
          </span>
          <button type="button" className="filter-reset" onClick={onRetry}>
            Retry
          </button>
        </div>
      )}

      <section className="admin-metrics-grid" aria-label="Branch overview">
        <Metric
          icon={<Users size={17} aria-hidden="true" />}
          label="Total Staff"
          value={metricValue(totalStaff)}
          detail="Assigned to your branch scope"
          tone="blue"
        />
        <Metric
          icon={<CheckCircle2 size={17} aria-hidden="true" />}
          label="Active Staff"
          value={metricValue(activeStaff)}
          detail={`${loading ? '—' : inactiveStaff} inactive`}
          tone="green"
        />
        <Metric
          icon={<FlaskConical size={17} aria-hidden="true" />}
          label="Services"
          value={metricValue(activeServices)}
          detail="Active lab and radiology services"
          tone="teal"
        />
        <Metric
          icon={<Building2 size={17} aria-hidden="true" />}
          label="Branches"
          value={metricValue(branches.length)}
          detail="Available to your account"
          tone="violet"
        />
      </section>

      <div className="admin-overview-grid">
        <section className="admin-panel" aria-labelledby="operations-title">
          <div className="admin-panel-heading">
            <div>
              <span className="eyebrow">AT A GLANCE</span>
              <h2 id="operations-title">Operational overview</h2>
            </div>
            <span className="admin-updated">
              <span className="live-dot" /> {loading ? 'Loading' : 'Live data'}
            </span>
          </div>
          <div className="staff-status-summary">
            <div className="staff-status-heading">
              <span>Staff status</span>
              <strong>{metricValue(totalStaff)} assigned</strong>
            </div>
            <div className="staff-status-track" aria-hidden="true">
              <span
                className="status-active-bar"
                style={{ width: `${totalStaff ? (activeStaff / totalStaff) * 100 : 0}%` }}
              />
              <span
                className="status-inactive-bar"
                style={{ width: `${totalStaff ? (inactiveStaff / totalStaff) * 100 : 0}%` }}
              />
            </div>
            <div className="staff-status-legend">
              <span>
                <i className="legend-active" />
                Active <strong>{metricValue(activeStaff)}</strong>
              </span>
              <span>
                <i className="legend-inactive" />
                Inactive <strong>{metricValue(inactiveStaff)}</strong>
              </span>
            </div>
          </div>
          <div className="service-overview-row">
            <span className="overview-row-icon tone-teal">
              <FlaskConical size={16} aria-hidden="true" />
            </span>
            <span className="overview-row-copy">
              <strong>Branch services</strong>
              <small>Active laboratory and radiology configurations</small>
            </span>
            <strong className="overview-row-count">{metricValue(activeServices)}</strong>
          </div>
          <div className="service-overview-row">
            <span className="overview-row-icon tone-blue">
              <MapPin size={16} aria-hidden="true" />
            </span>
            <span className="overview-row-copy">
              <strong>Branch assignments</strong>
              <small>Explicitly available to this account</small>
            </span>
            <strong className="overview-row-count">{metricValue(branches.length)}</strong>
          </div>
        </section>

        <section className="admin-panel branch-panel" aria-labelledby="branch-title">
          <div className="admin-panel-heading">
            <div>
              <span className="eyebrow">YOUR LOCATION</span>
              <h2 id="branch-title">Branch information</h2>
            </div>
            <Building2 size={17} aria-hidden="true" />
          </div>
          <div className="branch-identity">
            <span className="branch-mark">
              <Building2 size={19} aria-hidden="true" />
            </span>
            <div>
              <strong>{currentBranch.branchName || 'Not provided'}</strong>
              <span>
                {currentBranch.branchCode || '—'} <i>·</i> {profile?.branchStatus || 'Not provided'}
              </span>
            </div>
          </div>
          <div className="branch-detail-row">
            <span>Hospital</span>
            <strong>{profile?.hospitalName || 'Not provided'}</strong>
          </div>
          <div className="branch-detail-row">
            <span>Department</span>
            <strong>{profile?.department || 'Not provided'}</strong>
          </div>
          <div className="branch-detail-row">
            <span>Work unit</span>
            <strong>{profile?.workUnit || 'Not provided'}</strong>
          </div>
          <button type="button" className="text-action" onClick={() => onNavigate('branches')}>
            View authorized branch details <ArrowRight size={13} aria-hidden="true" />
          </button>
        </section>
      </div>

      <section className="admin-quick-access" aria-labelledby="quick-access-title">
        <div className="admin-panel-heading">
          <div>
            <span className="eyebrow">YOUR WORKSPACE</span>
            <h2 id="quick-access-title">Quick Access</h2>
          </div>
          <span className="quick-access-hint">Go directly to a module</span>
        </div>
        <div className="quick-access-grid">
          {quickAccess.map(({ title, description, icon: Icon, destination, tone }) => (
            <button
              type="button"
              className="quick-access-card"
              key={destination}
              onClick={() => onNavigate(destination)}
            >
              <span className={`quick-access-icon tone-${tone}`}>
                <Icon size={17} aria-hidden="true" />
              </span>
              <span className="quick-access-copy">
                <strong>{title}</strong>
                <small>{description}</small>
              </span>
              <ArrowRight className="quick-access-arrow" size={15} aria-hidden="true" />
            </button>
          ))}
        </div>
      </section>
    </main>
  );
}

function Metric({ icon, label, value, detail, tone }) {
  return (
    <article className="admin-metric-card">
      <span className={`admin-metric-icon tone-${tone}`}>{icon}</span>
      <span className="admin-metric-label">{label}</span>
      <strong>{value}</strong>
      <small>{detail}</small>
    </article>
  );
}

