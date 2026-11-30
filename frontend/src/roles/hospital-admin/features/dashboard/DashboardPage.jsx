import './DashboardPage.css';

<<<<<<< HEAD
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
=======
import { Users, MapPin, FileText, Building2, UserRound, ArrowRight, CalendarDays, CheckCircle2, FlaskConical, UserRoundCog, ClipboardList, BadgeDollarSign, } from 'lucide-react';

import { initialStaff } from '../../lib/staff-management-data';
import { initialClinicalRecords } from '../../lib/clinical-config-data';
import { hospitalAdminBranch, authorizedBranchPreview, profileCompletionPreview, } from '../../lib/hospital-admin-demo-data';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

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
<<<<<<< HEAD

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
=======
const serviceRecords = [
  ...(initialClinicalRecords['lab-tests'] ?? []),
  ...(initialClinicalRecords['radiology-services'] ?? []),
];
export function HospitalAdminDashboard({ onNavigate, onCompleteProfile, profile, profileCompletion = profileCompletionPreview, }) {
  const staff = initialStaff.filter((member) => member.status !== 'Removed');
  const activeStaff = staff.filter((member) => member.status === 'Active').length;
  const inactiveStaff = staff.filter((member) => member.status === 'Inactive').length;
  const removedStaff = initialStaff.filter((member) => member.status === 'Removed').length;
  const activeServices = serviceRecords.filter((service) => service.status === 'Active').length;
  const authorizedBranches = authorizedBranchPreview;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  const today = new Intl.DateTimeFormat('en-US', {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
    year: 'numeric',
  }).format(new Date());
<<<<<<< HEAD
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

=======
  const missingFields = profileCompletion.missingFields ?? [];
  return (<main className="page-content admin-page">
    <div className="breadcrumbs">
      <span>Hospital Admin</span>
      <ArrowRight size={13} aria-hidden="true" />
      <strong>Overview</strong>
    </div>

    <section className="admin-welcome" aria-labelledby="dashboard-title">
      <div>
        <span className="eyebrow">BRANCH WORKSPACE</span>
        <h1 id="dashboard-title">Good morning, {profile?.fullName?.split(' ')[0] ?? 'Hospital Admin'}</h1>
        <p>
          Here&apos;s your operational overview for <strong>{hospitalAdminBranch.name}</strong>.
        </p>
      </div>
      <div className="admin-date">
        <span><CalendarDays size={14} aria-hidden="true" /> {today}</span>
        <span className="admin-role"><CheckCircle2 size={13} aria-hidden="true" /> Hospital Admin</span>
      </div>
    </section>

    <div className="prototype-note admin-prototype-note">
      <FileText size={14} aria-hidden="true" />
      <span>
        <strong>UI prototype</strong><span className="note-divider">·</span>
        Dashboard values are static preview data and are not connected to an HMS backend.
      </span>
    </div>

    {!profileCompletion.isComplete && (<section className="admin-completion-card" aria-labelledby="profile-completion-title">
      <div className="completion-icon"><UserRound size={19} aria-hidden="true" /></div>
      <div className="completion-main">
        <div className="completion-copy">
          <div>
            <span className="eyebrow">PROFILE SETUP</span>
            <h2 id="profile-completion-title">Complete Your Profile</h2>
            <p>Your profile information is incomplete. Please complete the required details.</p>
          </div>
          <strong className="completion-percent">{profileCompletion.percentage}%</strong>
        </div>
        <div className="completion-track" role="progressbar" aria-label="Profile completion preview" aria-valuemin={0} aria-valuemax={100} aria-valuenow={profileCompletion.percentage}>
          <span style={{ width: `${profileCompletion.percentage}%` }} />
        </div>
        <div className="completion-bottom">
          <span>Missing: {missingFields.length ? missingFields.join(', ') : 'No required fields'}</span>
          <button type="button" className="primary-button" onClick={onCompleteProfile ?? (() => onNavigate('profile'))}>
            Complete My Profile <ArrowRight size={14} aria-hidden="true" />
          </button>
        </div>
      </div>
    </section>)}

    <section className="admin-metrics-grid" aria-label="Branch overview">
      <Metric icon={<Users size={17} aria-hidden="true" />} label="Total Staff" value={staff.length} detail="Assigned to this branch" tone="blue" />
      <Metric icon={<CheckCircle2 size={17} aria-hidden="true" />} label="Active Staff" value={activeStaff} detail={`${inactiveStaff} inactive · ${removedStaff} removed record${removedStaff === 1 ? '' : 's'}`} tone="green" />
      <Metric icon={<FlaskConical size={17} aria-hidden="true" />} label="Services" value={activeServices} detail="Configured for this branch" tone="teal" />
      <Metric icon={<Building2 size={17} aria-hidden="true" />} label="Branches" value={authorizedBranches.length} detail="Available in your workspace" tone="violet" />
    </section>

    <div className="admin-overview-grid">
      <section className="admin-panel" aria-labelledby="operations-title">
        <div className="admin-panel-heading">
          <div>
            <span className="eyebrow">AT A GLANCE</span>
            <h2 id="operations-title">Operational overview</h2>
          </div>
          <span className="admin-updated"><span className="live-dot" /> Preview data</span>
        </div>
        <div className="staff-status-summary">
          <div className="staff-status-heading">
            <span>Staff status</span>
            <strong>{staff.length} assigned</strong>
          </div>
          <div className="staff-status-track" aria-hidden="true">
            <span className="status-active-bar" style={{ width: `${staff.length ? (activeStaff / staff.length) * 100 : 0}%` }} />
            <span className="status-inactive-bar" style={{ width: `${staff.length ? (inactiveStaff / staff.length) * 100 : 0}%` }} />
          </div>
          <div className="staff-status-legend">
            <span><i className="legend-active" />Active <strong>{activeStaff}</strong></span>
            <span><i className="legend-inactive" />Inactive <strong>{inactiveStaff}</strong></span>
            {removedStaff > 0 && <span><i className="legend-removed" />Removed <strong>{removedStaff}</strong></span>}
          </div>
        </div>
        <div className="service-overview-row">
          <span className="overview-row-icon tone-teal"><FlaskConical size={16} aria-hidden="true" /></span>
          <span className="overview-row-copy"><strong>Branch services</strong><small>Active service configurations</small></span>
          <strong className="overview-row-count">{activeServices}</strong>
        </div>
        <div className="service-overview-row">
          <span className="overview-row-icon tone-blue"><MapPin size={16} aria-hidden="true" /></span>
          <span className="overview-row-copy"><strong>Branch assignments</strong><small>Explicitly available to this account</small></span>
          <strong className="overview-row-count">{authorizedBranches.length}</strong>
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
          <span className="branch-mark"><Building2 size={19} aria-hidden="true" /></span>
          <div><strong>{hospitalAdminBranch.name}</strong><span>{hospitalAdminBranch.code} <i>·</i> {hospitalAdminBranch.status}</span></div>
        </div>
        <div className="branch-detail-row"><span>Hospital</span><strong>{hospitalAdminBranch.hospitalName}</strong></div>
        <div className="branch-detail-row"><span>Department</span><strong>{hospitalAdminBranch.department}</strong></div>
        <div className="branch-detail-row"><span>Work unit</span><strong>{hospitalAdminBranch.workUnit}</strong></div>
        <button type="button" className="text-action" onClick={() => onNavigate('branches')}>
          View authorized branch details <ArrowRight size={13} aria-hidden="true" />
        </button>
      </section>
    </div>

    <section className="admin-panel recent-activity-panel" aria-labelledby="recent-activity-title">
      <div className="admin-panel-heading">
        <div>
          <span className="eyebrow">AUDIT FEED</span>
          <h2 id="recent-activity-title">Recent activities</h2>
        </div>
        <span className="activity-scope">This branch</span>
      </div>
      <div className="admin-empty-state">
        <span className="empty-state-icon"><ClipboardList size={18} aria-hidden="true" /></span>
        <div><strong>No recent activities available</strong><span>Activity records are not connected in this UI prototype.</span></div>
      </div>
    </section>

    <section className="admin-quick-access" aria-labelledby="quick-access-title">
      <div className="admin-panel-heading">
        <div>
          <span className="eyebrow">YOUR WORKSPACE</span>
          <h2 id="quick-access-title">Quick Access</h2>
        </div>
        <span className="quick-access-hint">Go directly to a module</span>
      </div>
      <div className="quick-access-grid">
        {quickAccess.map(({ title, description, icon: Icon, destination, tone }) => (<button type="button" className="quick-access-card" key={destination} onClick={() => onNavigate(destination)}>
          <span className={`quick-access-icon tone-${tone}`}><Icon size={17} aria-hidden="true" /></span>
          <span className="quick-access-copy"><strong>{title}</strong><small>{description}</small></span>
          <ArrowRight className="quick-access-arrow" size={15} aria-hidden="true" />
        </button>))}
      </div>
    </section>
  </main>);
}
function Metric({ icon, label, value, detail, tone }) {
  return (<article className="admin-metric-card">
    <span className={`admin-metric-icon tone-${tone}`}>{icon}</span>
    <span className="admin-metric-label">{label}</span>
    <strong>{value}</strong>
    <small>{detail}</small>
  </article>);
}
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
