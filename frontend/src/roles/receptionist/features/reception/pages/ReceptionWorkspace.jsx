import { useState, useEffect } from 'react';
import {
  X,
  Menu,
  Plus,
  Check,
  Users,
  LogOut,
  Activity,
  BedDouble,
  CreditCard,
  ChevronDown,
  CalendarDays,
  LayoutDashboard,
  UserRound,
} from 'lucide-react';

import { IPDManagement } from '../../ipd/pages/IPDManagement';
import { BillingPayments } from '../../billing/pages/BillingPayments';
import { PatientManagement } from '../../patients/pages/PatientManagement';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import { fetchAppointmentList } from '../../appointments/services/appointmentApi';
import { HospitalLogoutDialog } from '../../../../../components/HospitalLogoutDialog';
import { AppointmentManagement } from '../../appointments/pages/AppointmentManagement';
import { PatientRegistrationPage } from '../../patients/forms/PatientRegistrationPage';
import { AppointmentBookingPage } from '../../appointments/forms/AppointmentBookingPage';
import { MyProfilePage } from '../../../../../features/account-profile/pages/MyProfilePage';
import { fetchPatientDirectory } from '../../patients/services/patientApi';
import { fetchAllPatientBills } from '../../billing/services/billingApi';
import { fetchAdmissions } from '../../ipd/services/ipdApi';

const navItems = [
  { label: 'Overview', icon: LayoutDashboard },
  { label: 'Appointments', icon: CalendarDays },
  { label: 'Patients', icon: Users },
  { label: 'Billing & Payments', icon: CreditCard },
  { label: 'IPD Management', icon: BedDouble },
  { label: 'My Profile', icon: UserRound },
];

function ReceptionOverview({ onNavigate, onBook }) {
  const [appointments, setAppointments] = useState([]);
  const [total, setTotal] = useState(0);
  const [patientTotal, setPatientTotal] = useState(null);
  const [billTotal, setBillTotal] = useState(null);
  const [ipdTotal, setIpdTotal] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    Promise.allSettled([
      fetchAppointmentList({ size: 10 }),
      fetchPatientDirectory({ page: 0, size: 1 }),
      fetchAllPatientBills(),
      fetchAdmissions({ status: 'ADMITTED', page: 0, size: 100 }),
    ])
      .then(([appointmentsResult, patientsResult, billsResult, admissionsResult]) => {
        if (!active) return;
        const page = appointmentsResult.status === 'fulfilled'
          ? appointmentsResult.value
          : null;
        const rows = page?.content ?? page ?? [];
        setAppointments(rows);
        setTotal(page?.totalElements ?? rows.length);
        if (patientsResult.status === 'fulfilled') {
          setPatientTotal(patientsResult.value?.totalElements ?? patientsResult.value?.content?.length ?? 0);
        }
        if (billsResult.status === 'fulfilled') {
          setBillTotal(billsResult.value?.totalElements ?? billsResult.value?.content?.length ?? 0);
        }
        if (admissionsResult.status === 'fulfilled') {
          setIpdTotal(admissionsResult.value?.totalElements ?? admissionsResult.value?.length ?? 0);
        }
        const failures = [appointmentsResult, patientsResult, billsResult, admissionsResult]
          .filter((result) => result.status === 'rejected');
        if (appointmentsResult.status === 'rejected') {
          setError(appointmentsResult.reason?.message || 'Appointments could not be loaded.');
        } else if (failures.length > 0) {
          setError('');
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [reloadKey]);

  return (
    <>
      <section className="welcome-row">
        <div>
          <div className="eyebrow">RECEPTION WORKSPACE <span className="live-dot" /> LIVE OVERVIEW</div>
          <h1>Reception dashboard</h1>
          <p className="welcome-sub">Hospital appointment schedule and live status.</p>
        </div>
        <button className="primary-action" onClick={onBook}><Plus size={17} /> New appointment</button>
      </section>
      <section className="stats-grid" aria-label="Dashboard overview summary">
        <article className="stat-card">
          <div className="stat-top"><span>Appointments</span><CalendarDays size={17} /></div>
          <div className="stat-number">{loading ? '—' : total}</div>
          <div className="stat-foot"><span>Live appointment records</span></div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span>Patient records</span><Users size={17} /></div>
          <div className="stat-number">{loading ? '—' : patientTotal ?? '—'}</div>
          <div className="stat-foot"><button className="text-action" onClick={() => onNavigate('Patients')}>Open patient directory</button></div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span>Billing &amp; payments</span><CreditCard size={17} /></div>
          <div className="stat-number">{loading ? '—' : billTotal ?? '—'}</div>
          <div className="stat-foot"><button className="text-action" onClick={() => onNavigate('Billing & Payments')}>Open billing workspace</button></div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span>Inpatient services</span><BedDouble size={17} /></div>
          <div className="stat-number">{loading ? '—' : ipdTotal ?? '—'}</div>
          <div className="stat-foot"><button className="text-action" onClick={() => onNavigate('IPD Management')}>Open IPD management</button></div>
        </article>
      </section>
      <section className="reception-board" aria-labelledby="reception-board-title">
        <div className="panel-heading">
          <div><div className="heading-title"><h2 id="reception-board-title">Recent appointments</h2><span className="today-pill">{total} records</span></div><p>Appointment status and details reported by HMS.</p></div>
          <button className="text-action" onClick={() => onNavigate('Appointments')}>View schedule <span>→</span></button>
        </div>
        {error && <div className="ipd-discharge-error" role="alert">{error}<button type="button" onClick={() => setReloadKey((key) => key + 1)}>Retry</button></div>}
        {loading ? <p className="billing-state" role="status">Loading appointments…</p> : (
          <div className="ipd-table-wrap"><table><thead><tr><th>TIME</th><th>APPOINTMENT</th><th>PATIENT</th><th>DOCTOR</th><th>STATUS</th></tr></thead><tbody>
            {appointments.map((appointment) => <tr key={appointment.id}>
              <td>{appointment.scheduledStartAt ? new Date(appointment.scheduledStartAt).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: true }) : '—'}</td>
              <td><strong>{appointment.appointmentNumber || appointment.id}</strong></td>
              <td>{appointment.patientName || appointment.patientMrn || appointment.patientId}</td>
              <td>{appointment.doctorDisplayName || '—'}</td>
              <td>{appointment.status || '—'}</td>
            </tr>)}
            {!error && appointments.length === 0 && <tr><td colSpan="5" className="ipd-empty-state">No appointments returned.</td></tr>}
          </tbody></table></div>
        )}
      </section>
    </>
  );
}

export function ReceptionWorkspace({ initialNav = 'Overview' }) {
  const [activeNav, setActiveNav] = useState(initialNav);
  const canTransfer = hasSessionPermission('RECEPTIONIST', 'IPD_BED_TRANSFER');
  const canAdmit = hasSessionPermission('RECEPTIONIST', 'IPD_ADMISSION_CREATE');
  const canDischarge = hasSessionPermission('RECEPTIONIST', 'IPD_DISCHARGE');
  const canViewDischarges = canDischarge;
  const canViewPatientIdentifiers = hasSessionPermission('RECEPTIONIST', 'PATIENT_IDENTIFIER_VIEW')
    || hasSessionPermission('RECEPTIONIST', 'RECEP_ADMISSION_VIEW');
  const [activeIPDSection, setActiveIPDSection] = useState('availability');
  const [isBookingAppointmentPage, setIsBookingAppointmentPage] = useState(false);
  const [patientRegistrationType, setPatientRegistrationType] = useState(null);
  const [patientProfileId, setPatientProfileId] = useState(null);
  const [logoutOpen, setLogoutOpen] = useState(false);
  const [toast, setToast] = useState('');

  useEffect(() => {
    setActiveNav(initialNav);
  }, [initialNav]);


  function navigate(label) {
    setActiveNav(label);
    setIsBookingAppointmentPage(false);
    setPatientRegistrationType(null);
    setPatientProfileId(null);
  }

  function showToast(message) {
    setToast(message);
    window.setTimeout(() => setToast(''), 3500);
  }

  function bookAppointment() {
    setActiveNav('Appointments');
    setIsBookingAppointmentPage(true);
  }

  return (
    <div className="workspace-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark"><Activity size={19} strokeWidth={2.4} /></div>
          <div><strong>HMS</strong><span>RECEPTION</span></div>
        </div>
        <div className="location-switch">
          <div className="location-icon"><Activity size={16} /></div>
          <div className="location-copy"><strong>Reception desk</strong><span>Hospital workspace</span></div>
          <ChevronDown size={15} />
        </div>
        <div className="side-label">WORKSPACE</div>
        <nav aria-label="Main navigation" className="nav-list">
          {navItems.map(({ label, icon: Icon }) => (
            <div key={label} className="nav-entry">
              <button onClick={() => navigate(label)} aria-expanded={label === 'IPD Management' ? activeNav === label : undefined} className={`nav-item ${activeNav === label ? 'active' : ''}`}>
                <Icon size={17} /><span>{label}</span>
                {label === 'IPD Management' && <ChevronDown className={`nav-chevron ${activeNav === label ? 'expanded' : ''}`} size={14} />}
              </button>
              {label === 'IPD Management' && activeNav === label && (
                <div className="nav-submenu" aria-label="IPD Management submenu">
                  {[
                    ['availability', 'Ward & bed availability'],
                    ['admissions', 'Admissions'],
                    ['discharges', 'Discharges'],
                  ].map(([value, title]) => (
                    <button key={value} className={activeIPDSection === value ? 'active' : ''} aria-current={activeIPDSection === value ? 'page' : undefined} onClick={() => setActiveIPDSection(value)}>{title}</button>
                  ))}
                </div>
              )}
            </div>
          ))}
        </nav>
        <div className="side-label tools-label">TOOLS</div>
        <nav aria-label="Tools" className="nav-list">
          <button className="nav-item" onClick={() => setLogoutOpen(true)}><LogOut size={17} /><span>Log out</span></button>
        </nav>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div className="breadcrumb"><button className="mobile-menu" aria-label="Open menu"><Menu size={20} /></button><span>Workspace</span><span className="crumb-slash">/</span><strong>{activeNav}</strong></div>
          <div className="top-actions"><div className="top-date"><CalendarDays size={15} /><span>{new Date().toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' })}</span></div><div className="top-avatar" aria-label="Receptionist account">R</div></div>
        </header>
        <div className="content-area">
          {isBookingAppointmentPage ? (
            <AppointmentBookingPage onBack={() => setIsBookingAppointmentPage(false)} />
          ) : activeNav === 'Appointments' ? (
            <AppointmentManagement onBook={bookAppointment} onToast={showToast} />
          ) : activeNav === 'Patients' ? (
            patientRegistrationType ? (
              <PatientRegistrationPage
                mode={patientRegistrationType}
                onCancel={() => setPatientRegistrationType(null)}
                onToast={showToast}
                onRegister={(patient) => {
                  setPatientRegistrationType(null);
                  setPatientProfileId(patient.backendId);
                }}
              />
            ) : (
              <PatientManagement
                onNewPatient={() => {
                  setPatientProfileId(null);
                  setPatientRegistrationType('normal');
                }}
                onEmergencyRegistration={() => {
                  setPatientProfileId(null);
                  setPatientRegistrationType('emergency');
                }}
                onToast={showToast}
                initialProfilePatientId={patientProfileId}
                onProfileClosed={() => setPatientProfileId(null)}
              />
            )
          ) : activeNav === 'Billing & Payments' ? (
            <BillingPayments onToast={showToast} />
          ) : activeNav === 'IPD Management' ? (
            <IPDManagement
              onToast={showToast}
              section={activeIPDSection}
              onSectionChange={setActiveIPDSection}
              sessionRole="RECEPTIONIST"
              canTransfer={canTransfer}
              canAdmit={canAdmit}
              canDischarge={canDischarge}
              canViewDischarges={canViewDischarges}
              canViewPatientIdentifiers={canViewPatientIdentifiers}
            />
          ) : activeNav === 'My Profile' ? (
            <MyProfilePage
              role="RECEPTIONIST"
              roleName="Receptionist"
              embedded
            />
          ) : (
            <ReceptionOverview onNavigate={navigate} onBook={bookAppointment} />
          )}
          <footer className="page-footer"><span>Hospital Management System <span className="footer-dot">·</span> Reception Workspace</span></footer>
        </div>
      </main>
      {toast && <div role="status" className="toast"><Check size={16} />{toast}<button aria-label="Dismiss" onClick={() => setToast('')}><X size={15} /></button></div>}
      {logoutOpen && <HospitalLogoutDialog role="RECEPTIONIST" onCancel={() => setLogoutOpen(false)} />}
    </div>
  );
}
