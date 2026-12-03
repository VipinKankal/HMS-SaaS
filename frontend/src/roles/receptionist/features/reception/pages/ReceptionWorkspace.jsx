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
import { todayInputValue } from '../../appointments/services/appointmentMappers';
import { fetchAppointmentList } from '../../appointments/services/appointmentApi';
import { HospitalLogoutDialog } from '../../../../../components/HospitalLogoutDialog';
import { AppointmentManagement } from '../../appointments/pages/AppointmentManagement';
import { PatientRegistrationPage } from '../../patients/forms/PatientRegistrationPage';
import { AppointmentBookingPage } from '../../appointments/forms/AppointmentBookingPage';
import { HospitalAdminProfile } from '../../../../hospital-admin/features/profile/ProfilePage';
import {
  getHospitalAdminProfile,
  updateHospitalAdminProfile,
  changeHospitalAdminPassword,
  removeHospitalAdminProfilePhoto,
  uploadHospitalAdminProfilePhoto,
} from '../../../../hospital-admin/features/profile/services/hospitalAdminProfileApi';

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
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    fetchAppointmentList({ date: todayInputValue(), size: 10 })
      .then((page) => {
        if (!active) return;
        const rows = page?.content ?? page ?? [];
        setAppointments(rows);
        setTotal(page?.totalElements ?? rows.length);
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Today’s appointments could not be loaded.');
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
          <p className="welcome-sub">Today’s appointment schedule from the hospital system.</p>
        </div>
        <button className="primary-action" onClick={onBook}><Plus size={17} /> New appointment</button>
      </section>
      <section className="stats-grid" aria-label="Dashboard overview summary">
        <article className="stat-card">
          <div className="stat-top"><span>Today’s appointments</span><CalendarDays size={17} /></div>
          <div className="stat-number">{loading ? '—' : total}</div>
          <div className="stat-foot"><span>Live appointment records</span></div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span>Patient records</span><Users size={17} /></div>
          <div className="stat-number">—</div>
          <div className="stat-foot"><button className="text-action" onClick={() => onNavigate('Patients')}>Open patient directory</button></div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span>Billing &amp; payments</span><CreditCard size={17} /></div>
          <div className="stat-number">—</div>
          <div className="stat-foot"><button className="text-action" onClick={() => onNavigate('Billing & Payments')}>Open billing workspace</button></div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span>Inpatient services</span><BedDouble size={17} /></div>
          <div className="stat-number">—</div>
          <div className="stat-foot"><button className="text-action" onClick={() => onNavigate('IPD Management')}>Open IPD management</button></div>
        </article>
      </section>
      <section className="reception-board" aria-labelledby="reception-board-title">
        <div className="panel-heading">
          <div><div className="heading-title"><h2 id="reception-board-title">Today’s appointments</h2><span className="today-pill">{total} records</span></div><p>Appointment status and details reported by HMS.</p></div>
          <button className="text-action" onClick={() => onNavigate('Appointments')}>View schedule <span>→</span></button>
        </div>
        {error && <div className="ipd-discharge-error" role="alert">{error}<button type="button" onClick={() => setReloadKey((key) => key + 1)}>Retry</button></div>}
        {loading ? <p className="billing-state" role="status">Loading today’s appointments…</p> : (
          <div className="ipd-table-wrap"><table><thead><tr><th>TIME</th><th>APPOINTMENT</th><th>PATIENT</th><th>DOCTOR</th><th>STATUS</th></tr></thead><tbody>
            {appointments.map((appointment) => <tr key={appointment.id}>
              <td>{appointment.scheduledStartAt ? new Date(appointment.scheduledStartAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : '—'}</td>
              <td><strong>{appointment.appointmentNumber || appointment.id}</strong></td>
              <td>{appointment.patientName || appointment.patientMrn || appointment.patientId}</td>
              <td>{appointment.doctorDisplayName || '—'}</td>
              <td>{appointment.status || '—'}</td>
            </tr>)}
            {!error && appointments.length === 0 && <tr><td colSpan="5" className="ipd-empty-state">No appointments returned for today.</td></tr>}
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
  const [receptionistProfile, setReceptionistProfile] = useState(null);
  const [profileLoading, setProfileLoading] = useState(false);
  const [profileError, setProfileError] = useState('');
  const [profileReload, setProfileReload] = useState(0);

  useEffect(() => {
    setActiveNav(initialNav);
  }, [initialNav]);

  useEffect(() => {
    if (activeNav !== 'My Profile') return undefined;
    let active = true;
    setProfileLoading(true);
    setProfileError('');
    getHospitalAdminProfile()
      .then((profile) => {
        if (active) setReceptionistProfile(profile);
      })
      .catch((error) => {
        if (active) {
          setProfileError(error instanceof Error ? error.message : 'Unable to load your profile.');
        }
      })
      .finally(() => {
        if (active) setProfileLoading(false);
      });
    return () => {
      active = false;
    };
  }, [activeNav, profileReload]);

  useEffect(
    () => () => {
      if (receptionistProfile?.photoUrl?.startsWith('blob:')) {
        URL.revokeObjectURL(receptionistProfile.photoUrl);
      }
    },
    [receptionistProfile?.photoUrl]
  );

  const saveReceptionistProfile = async (profile) => {
    const savedProfile = await updateHospitalAdminProfile(profile);
    setReceptionistProfile((current) => ({ ...savedProfile, photoUrl: current?.photoUrl ?? '' }));
    return savedProfile;
  };

  const saveReceptionistPhoto = async (file) => {
    const savedProfile = await uploadHospitalAdminProfilePhoto(file);
    setReceptionistProfile(savedProfile);
    return savedProfile;
  };

  const removeReceptionistPhoto = async () => {
    const savedProfile = await removeHospitalAdminProfilePhoto();
    setReceptionistProfile(savedProfile);
    return savedProfile;
  };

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
            <HospitalAdminProfile
              profile={receptionistProfile}
              onSave={saveReceptionistProfile}
              onPhotoUpload={saveReceptionistPhoto}
              onPhotoRemove={removeReceptionistPhoto}
              onChangePassword={changeHospitalAdminPassword}
              loading={profileLoading}
              loadError={profileError}
              onRetry={() => setProfileReload((current) => current + 1)}
              roleName="Receptionist"
              editableFieldsBySection={{
                personal: ['fullName', 'gender', 'dateOfBirth'],
                contact: ['email', 'mobile', 'alternateMobile', 'alternateEmail', 'residentialAddress', 'emergencyContact'],
                preferences: ['preferredLanguage', 'timeZone', 'dateFormat'],
              }}
              showPhotoActions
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
