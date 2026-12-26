import { useState, useEffect } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  X,
  Menu,
  Plus,
  Check,
  Users,
  LogOut,
  Activity,
  ScanLine,
  BedDouble,
  CreditCard,
  ChevronDown,
  FlaskConical,
  CalendarDays,
  LayoutDashboard,
} from 'lucide-react';

import { IPDManagement } from '../../ipd/pages/IPDManagement';
import { fetchAdmissionsPage } from '../../ipd/services/ipdApi';
import { BillingPayments } from '../../billing/pages/BillingPayments';
import { fetchAllPatientBills } from '../../billing/services/billingApi';
import { PatientManagement } from '../../patients/pages/PatientManagement';
import { fetchPatientDirectory } from '../../patients/services/patientApi';
import DepartmentBillingPage from '../../billing/pages/DepartmentBillingPage';
import { hasSessionPermission } from '../../../../../services/sessionManager';
import { fetchAppointmentList } from '../../appointments/services/appointmentApi';
import { HospitalLogoutDialog } from '../../../../../components/HospitalLogoutDialog';
import { AppointmentManagement } from '../../appointments/pages/AppointmentManagement';
import { PatientRegistrationPage } from '../../patients/forms/PatientRegistrationPage';
import { AppointmentBookingPage } from '../../appointments/forms/AppointmentBookingPage';

const navItems = [
  { label: 'Overview', icon: LayoutDashboard },
  { label: 'Appointments', icon: CalendarDays },
  { label: 'Patients', icon: Users },
  { label: 'Billing & Payments', icon: CreditCard },
  { label: 'Lab services', icon: FlaskConical },
  { label: 'Radiology services', icon: ScanLine },
  { label: 'IPD Management', icon: BedDouble },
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
    const controller = new AbortController();
    setLoading(true);
    setError('');
    setIpdTotal(null);
    Promise.allSettled([
      fetchAppointmentList({ size: 10, signal: controller.signal }),
      fetchPatientDirectory({ page: 0, size: 1, signal: controller.signal }),
      fetchAllPatientBills({ signal: controller.signal }),
      fetchAdmissionsPage(
        { status: 'ADMITTED', page: 0, size: 1 },
        undefined,
        { signal: controller.signal }
      ),
    ])
      .then(([appointmentsResult, patientsResult, billsResult, admissionsResult]) => {
        if (!active) return;
        const page = appointmentsResult.status === 'fulfilled' ? appointmentsResult.value : null;
        const rows = page?.content ?? page ?? [];
        setAppointments(rows);
        setTotal(page?.totalElements ?? rows.length);
        if (patientsResult.status === 'fulfilled') {
          setPatientTotal(
            patientsResult.value?.totalElements ?? patientsResult.value?.content?.length ?? 0
          );
        }
        if (billsResult.status === 'fulfilled') {
          setBillTotal(billsResult.value?.totalElements ?? billsResult.value?.content?.length ?? 0);
        }
        if (admissionsResult.status === 'fulfilled') {
          setIpdTotal(admissionsResult.value.totalElements);
        }
        const failures = [appointmentsResult, patientsResult, billsResult, admissionsResult].filter(
          (result) => result.status === 'rejected'
        );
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
      controller.abort();
    };
  }, [reloadKey]);

  return (
    <>
      <section className="welcome-row">
        <div>
          <div className="eyebrow">
            RECEPTION WORKSPACE <span className="live-dot" /> LIVE OVERVIEW
          </div>
          <h1>Reception dashboard</h1>
          <p className="welcome-sub">Hospital appointment schedule and live status.</p>
        </div>
        <button className="primary-action" onClick={onBook}>
          <Plus size={17} /> New appointment
        </button>
      </section>
      <section className="stats-grid" aria-label="Dashboard overview summary">
        <article className="stat-card">
          <div className="stat-top">
            <span>Appointments</span>
            <CalendarDays size={17} />
          </div>
          <div className="stat-number">{loading ? '—' : total}</div>
          <div className="stat-foot">
            <span>Live appointment records</span>
          </div>
        </article>
        <article className="stat-card">
          <div className="stat-top">
            <span>Patient records</span>
            <Users size={17} />
          </div>
          <div className="stat-number">{loading ? '—' : (patientTotal ?? '—')}</div>
          <div className="stat-foot">
            <button className="text-action" onClick={() => onNavigate('Patients')}>
              Open patient directory
            </button>
          </div>
        </article>
        <article className="stat-card">
          <div className="stat-top">
            <span>Billing &amp; payments</span>
            <CreditCard size={17} />
          </div>
          <div className="stat-number">{loading ? '—' : (billTotal ?? '—')}</div>
          <div className="stat-foot">
            <button className="text-action" onClick={() => onNavigate('Billing & Payments')}>
              Open billing workspace
            </button>
          </div>
        </article>
        <article className="stat-card">
          <div className="stat-top">
            <span>Inpatient services</span>
            <BedDouble size={17} />
          </div>
          <div className="stat-number">{loading ? '—' : (ipdTotal ?? '—')}</div>
          <div className="stat-foot">
            <button className="text-action" onClick={() => onNavigate('IPD Management')}>
              Open IPD management
            </button>
          </div>
        </article>
      </section>
      <section className="reception-board" aria-labelledby="reception-board-title">
        <div className="panel-heading">
          <div>
            <div className="heading-title">
              <h2 id="reception-board-title">Recent appointments</h2>
              <span className="today-pill">{total} records</span>
            </div>
            <p>Appointment status and details reported by HMS.</p>
          </div>
          <button className="text-action" onClick={() => onNavigate('Appointments')}>
            View schedule <span>→</span>
          </button>
        </div>
        {error && (
          <div className="ipd-discharge-error" role="alert">
            {error}
            <button type="button" onClick={() => setReloadKey((key) => key + 1)}>
              Retry
            </button>
          </div>
        )}
        {loading ? (
          <p className="billing-state" role="status">
            Loading appointments…
          </p>
        ) : (
          <div className="ipd-table-wrap">
            <table>
              <thead>
                <tr>
                  <th>TIME</th>
                  <th>APPOINTMENT</th>
                  <th>PATIENT</th>
                  <th>DOCTOR</th>
                  <th>STATUS</th>
                </tr>
              </thead>
              <tbody>
                {appointments.map((appointment) => (
                  <tr key={appointment.id}>
                    <td>
                      {appointment.scheduledStartAt
                        ? new Date(appointment.scheduledStartAt).toLocaleTimeString('en-IN', {
                            hour: '2-digit',
                            minute: '2-digit',
                            hour12: true,
                          })
                        : '—'}
                    </td>
                    <td>
                      <strong>{appointment.appointmentNumber || appointment.id}</strong>
                    </td>
                    <td>
                      {appointment.patientName || appointment.patientMrn || appointment.patientId}
                    </td>
                    <td>{appointment.doctorDisplayName || '—'}</td>
                    <td>{appointment.status || '—'}</td>
                  </tr>
                ))}
                {!error && appointments.length === 0 && (
                  <tr>
                    <td colSpan="5" className="ipd-empty-state">
                      No appointments returned.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  );
}

export function ReceptionWorkspace({ initialNav = 'Overview' }) {
  const location = useLocation();
  const routerNavigate = useNavigate();
  const searchParams = new URLSearchParams(location.search);
  const activeNav =
    {
      dashboard: 'Overview',
      appointments: 'Appointments',
      patients: 'Patients',
      billing: 'Billing & Payments',
      'lab-services': 'Lab services',
      'radiology-services': 'Radiology services',
      ipd: 'IPD Management',
    }[location.pathname.split('/')[2]] || initialNav;
  const canTransfer = hasSessionPermission('RECEPTIONIST', 'IPD_BED_TRANSFER');
  const canAdmit = hasSessionPermission('RECEPTIONIST', 'IPD_ADMISSION_CREATE');
  const canAssignBed = hasSessionPermission('RECEPTIONIST', 'IPD_BED_ASSIGN');
  const canDischarge = hasSessionPermission('RECEPTIONIST', 'IPD_DISCHARGE');
  const canViewDischarges = canDischarge;
  const canViewPatientIdentifiers =
    hasSessionPermission('RECEPTIONIST', 'PATIENT_IDENTIFIER_VIEW') ||
    hasSessionPermission('RECEPTIONIST', 'RECEP_ADMISSION_VIEW');
  const isBookingAppointmentPage =
    location.pathname === '/receptionist/appointments' && searchParams.get('booking') === 'new';
  const patientProfileId =
    location.pathname === '/receptionist/patients' ? searchParams.get('patientId') : null;
  const registrationMode = searchParams.get('registration');
  const patientRegistrationType = ['normal', 'emergency'].includes(registrationMode)
    ? registrationMode
    : null;
  const [logoutOpen, setLogoutOpen] = useState(false);
  const [toast, setToast] = useState('');
  const [patientDirectoryRefreshKey, setPatientDirectoryRefreshKey] = useState(0);

  function navigate(label) {
    const route =
      {
        Overview: 'dashboard',
        Appointments: 'appointments',
        Patients: 'patients',
        'Billing & Payments': 'billing',
        'Lab services': 'lab-services',
        'Radiology services': 'radiology-services',
        'IPD Management': 'ipd',
      }[label] || 'dashboard';
    routerNavigate(`/receptionist/${route}`);
  }

  function updateSearchParameter(key, value, replace = false) {
    const params = new URLSearchParams(location.search);
    if (value) params.set(key, value);
    else params.delete(key);
    routerNavigate(
      {
        pathname: location.pathname,
        search: params.toString() ? `?${params.toString()}` : '',
        hash: location.hash,
      },
      { replace }
    );
  }

  function openPatientRegistration(mode) {
    const params = new URLSearchParams(location.search);
    params.delete('patientId');
    params.set('registration', mode);
    routerNavigate({
      pathname: location.pathname,
      search: `?${params.toString()}`,
      hash: location.hash,
    });
  }

  function closePatientRegistration(patientId = null) {
    const params = new URLSearchParams(location.search);
    params.delete('registration');
    if (patientId) params.set('patientId', patientId);
    else params.delete('patientId');
    routerNavigate({
      pathname: location.pathname,
      search: params.toString() ? `?${params.toString()}` : '',
      hash: location.hash,
    }, { replace: true });
  }

  function showToast(message) {
    setToast(message);
    window.setTimeout(() => setToast(''), 3500);
  }

  function bookAppointment() {
    routerNavigate({ pathname: '/receptionist/appointments', search: '?booking=new' });
  }

  return (
    <div className="workspace-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">
            <Activity size={19} strokeWidth={2.4} />
          </div>
          <div>
            <strong>HMS</strong>
            <span>RECEPTION</span>
          </div>
        </div>
        <div className="location-switch">
          <div className="location-icon">
            <Activity size={16} />
          </div>
          <div className="location-copy">
            <strong>Reception desk</strong>
            <span>Hospital workspace</span>
          </div>
          <ChevronDown size={15} />
        </div>
        <div className="side-label">WORKSPACE</div>
        <nav aria-label="Main navigation" className="nav-list">
          {navItems.map(({ label, icon: Icon }) => (
            <div key={label} className="nav-entry">
              <button
                onClick={() => navigate(label)}
                className={`nav-item ${activeNav === label ? 'active' : ''}`}
              >
                <Icon size={17} />
                <span>{label}</span>
              </button>
            </div>
          ))}
        </nav>
        <div className="side-label tools-label">TOOLS</div>
        <nav aria-label="Tools" className="nav-list">
          <button className="nav-item" onClick={() => setLogoutOpen(true)}>
            <LogOut size={17} />
            <span>Log out</span>
          </button>
        </nav>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div className="breadcrumb">
            <button className="mobile-menu" aria-label="Open menu">
              <Menu size={20} />
            </button>
            <span>Workspace</span>
            <span className="crumb-slash">/</span>
            <strong>{activeNav}</strong>
          </div>
          <div className="top-actions">
            <div className="top-date">
              <CalendarDays size={15} />
              <span>
                {new Date().toLocaleDateString(undefined, {
                  weekday: 'long',
                  month: 'long',
                  day: 'numeric',
                  year: 'numeric',
                })}
              </span>
            </div>
            <div className="top-avatar" aria-label="Receptionist account">
              R
            </div>
          </div>
        </header>
        <div className="content-area">
          {isBookingAppointmentPage ? (
            <AppointmentBookingPage
              onBack={() => updateSearchParameter('booking', null, true)}
              onToast={showToast}
            />
          ) : activeNav === 'Appointments' ? (
            <AppointmentManagement onBook={bookAppointment} onToast={showToast} />
          ) : activeNav === 'Patients' ? (
            patientRegistrationType ? (
              <PatientRegistrationPage
                mode={patientRegistrationType}
                onCancel={() => closePatientRegistration()}
                onToast={showToast}
                onRegister={(patient) => {
                  setPatientDirectoryRefreshKey((key) => key + 1);
                  closePatientRegistration(patient.backendId);
                }}
              />
            ) : (
              <PatientManagement
                refreshKey={patientDirectoryRefreshKey}
                onNewPatient={() => openPatientRegistration('normal')}
                onEmergencyRegistration={() => openPatientRegistration('emergency')}
                onToast={showToast}
                initialProfilePatientId={patientProfileId}
                onProfileOpened={(patientId) => updateSearchParameter('patientId', patientId)}
                onProfileClosed={() => updateSearchParameter('patientId', null, true)}
              />
            )
          ) : activeNav === 'Billing & Payments' ? (
            <BillingPayments onToast={showToast} />
          ) : activeNav === 'Lab services' ? (
            <DepartmentBillingPage type="LABORATORY" onToast={showToast} />
          ) : activeNav === 'Radiology services' ? (
            <DepartmentBillingPage type="RADIOLOGY" onToast={showToast} />
          ) : activeNav === 'IPD Management' ? (
            <IPDManagement
              onToast={showToast}
              sessionRole="RECEPTIONIST"
              canTransfer={canTransfer}
              canAdmit={canAdmit}
              canAssignBed={canAssignBed}
              canDischarge={canDischarge}
              canViewDischarges={canViewDischarges}
              canViewPatientIdentifiers={canViewPatientIdentifiers}
              onOpenBilling={() => navigate('Billing & Payments')}
            />
          ) : (
            <ReceptionOverview onNavigate={navigate} onBook={bookAppointment} />
          )}
        </div>
      </main>
      {toast && (
        <div role="status" className="toast">
          <Check size={16} />
          {toast}
          <button aria-label="Dismiss" onClick={() => setToast('')}>
            <X size={15} />
          </button>
        </div>
      )}
      {logoutOpen && (
        <HospitalLogoutDialog role="RECEPTIONIST" onCancel={() => setLogoutOpen(false)} />
      )}
    </div>
  );
}
