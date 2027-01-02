'use client';

import './doctor-portal.css';

import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useRef, useMemo, useState, useEffect, useCallback } from 'react';
import { Select, MenuItem, TextField, IconButton, Pagination, InputAdornment } from '@mui/material';
import {
  X,
  Eye,
  Menu,
  Plus,
  Bell,
  Star,
  Check,
  Users,
  Search,
  Pencil,
  Trash2,
  Activity,
  FileText,
  ChevronUp,
  HeartPulse,
  ShieldCheck,
  Stethoscope,
  ChevronDown,
  CalendarDays,
  FlaskConical,
  ClipboardList,
  MoreHorizontal,
  LayoutDashboard,
} from 'lucide-react';

import PatientProfile from './patient-profile';
import { fFromNow } from '../../../utils/format-time';
import ConsultationWorkspace from './consultation-workspace';
import { getSessionManager } from '../../../services/sessionManager';
import { clearConsultationDraft } from '../services/consultationDraftStore';
import { HospitalLogoutControl } from '../../../components/HospitalLogoutDialog';
import {
  doses,
  durations,
  foodTimings,
  frequencies,
  medicineSuggestions,
} from './medicine-options';
import {
  fetchDoctorAppointments,
  startDoctorConsultation,
  fetchDoctorAppointmentsPage,
} from '../services/doctorAppointmentApi';
import {
  fetchDoctorProfile,
  fetchDoctorPatientsPage,
  fetchDoctorDiagnosticsPage,
  recordDoctorDiagnosticView,
  fetchDoctorDashboardSummary,
} from '../services/doctorPortalApi';
import {
  createDoctorCareTemplate,
  deleteDoctorCareTemplate,
  fetchDoctorCareTemplates,
  updateDoctorCareTemplate,
  updateDoctorCareTemplateFavorite,
} from '../services/doctorCareTemplateApi';

const initialPatients = [
  {
    id: 'UID-2025-0012',
    name: 'Priya Sharma',
    age: 28,
    gender: 'Female',
    phone: '+91 98765 43210',
    department: 'General Medicine',
    lastVisit: '26 Apr 2025',
    status: 'Active',
    allergy: 'No known drug allergies',
    vitals: '120/80 · 78 bpm · 98.4°F',
  },
  {
    id: 'UID-2025-0013',
    name: 'Rohit Verma',
    age: 42,
    gender: 'Male',
    phone: '+91 87654 32109',
    department: 'Cardiology',
    lastVisit: '25 Apr 2025',
    status: 'Active',
    allergy: 'Penicillin',
    vitals: '128/82 · 80 bpm · 98.1°F',
  },
  {
    id: 'UID-2025-0014',
    name: 'Anjali Sharma',
    age: 34,
    gender: 'Female',
    phone: '+91 98765 43210',
    department: 'General Medicine',
    lastVisit: '24 Apr 2025',
    status: 'Follow-up',
    allergy: 'None recorded',
    vitals: '118/76 · 76 bpm · 98.2°F',
  },
  {
    id: 'UID-2025-0015',
    name: 'Suresh Yadav',
    age: 56,
    gender: 'Male',
    phone: '+91 91234 56789',
    department: 'General Medicine',
    lastVisit: '22 Apr 2025',
    status: 'Review due',
    allergy: 'Sulfa drugs',
    vitals: '136/88 · 84 bpm · 98.6°F',
  },
  {
    id: 'UID-2025-0016',
    name: 'Neha Patel',
    age: 31,
    gender: 'Female',
    phone: '+91 98765 54321',
    department: 'Gynecology',
    lastVisit: '21 Apr 2025',
    status: 'Active',
    allergy: 'None recorded',
    vitals: '114/72 · 74 bpm · 98.0°F',
  },
  {
    id: 'UID-2025-0017',
    name: 'Amit Kumar',
    age: 45,
    gender: 'Male',
    phone: '+91 88765 43218',
    department: 'Diabetology',
    lastVisit: '20 Apr 2025',
    status: 'Under review',
    allergy: 'None recorded',
    vitals: '130/84 · 82 bpm · 98.3°F',
  },
  {
    id: 'UID-2025-0018',
    name: 'Pooja Singh',
    age: 29,
    gender: 'Female',
    phone: '+91 90011 22334',
    department: 'Orthopedics',
    lastVisit: '19 Apr 2025',
    status: 'Active',
    allergy: 'Ibuprofen',
    vitals: '116/75 · 72 bpm · 98.2°F',
  },
  {
    id: 'UID-2025-0019',
    name: 'Vikram Mehta',
    age: 40,
    gender: 'Male',
    phone: '+91 93456 77890',
    department: 'General Medicine',
    lastVisit: '18 Apr 2025',
    status: 'Active',
    allergy: 'None recorded',
    vitals: '122/80 · 77 bpm · 98.4°F',
  },
];
const initialAppointments = [
  {
    id: 'APT-1001',
    time: '09:00 AM',
    patientId: 'UID-2025-0012',
    type: 'Follow-up',
    reason: 'Fever & cold',
    room: 'Room 3',
    status: 'Completed',
  },
  {
    id: 'APT-1002',
    time: '09:30 AM',
    patientId: 'UID-2025-0013',
    type: 'New consultation',
    reason: 'General check-up',
    room: 'Room 2',
    status: 'In Consultation',
  },
  {
    id: 'APT-1003',
    time: '10:00 AM',
    patientId: 'UID-2025-0014',
    type: 'Consultation',
    reason: 'Diabetes follow-up',
    room: 'Room 1',
    status: 'Waiting',
  },
  {
    id: 'APT-1004',
    time: '10:45 AM',
    patientId: 'UID-2025-0015',
    type: 'Consultation',
    reason: 'Skin allergy',
    room: 'Room 4',
    status: 'Upcoming',
  },
  {
    id: 'APT-1005',
    time: '01:00 PM',
    patientId: 'UID-2025-0016',
    type: 'Follow-up',
    reason: 'Routine review',
    room: 'Room 2',
    status: 'Upcoming',
  },
  {
    id: 'APT-1006',
    time: '01:30 PM',
    patientId: 'UID-2025-0017',
    type: 'Consultation',
    reason: 'Hypertension',
    room: 'Room 3',
    status: 'Cancelled',
  },
];
const initialTemplates = [
  {
    id: 'TPL-01',
    name: 'Fever & URI',
    category: 'General Medicine',
    categoryCode: 'GENERAL_MEDICINE',
    description: 'Supportive care, hydration and review in 3 days.',
    instructions: 'Supportive care, hydration and review in 3 days.',
    medicines: [],
    favorite: true,
  },
  {
    id: 'TPL-02',
    name: 'Diabetes follow-up',
    category: 'Chronic Care',
    categoryCode: 'CHRONIC_CARE',
    description: 'Review glucose log and continue current plan.',
    instructions: 'Review glucose log and continue current plan.',
    medicines: [],
    favorite: true,
  },
  {
    id: 'TPL-03',
    name: 'Routine examination',
    category: 'General OPD',
    categoryCode: 'GENERAL_OPD',
    description: 'Stable examination with preventive advice.',
    instructions: 'Stable examination with preventive advice.',
    medicines: [],
    favorite: false,
  },
];
const navigation = [
  { name: 'Dashboard', icon: LayoutDashboard },
  { name: 'Appointments', icon: CalendarDays },
  { name: 'My Patients', icon: Users },
  { name: 'Consultations', icon: Stethoscope },
  { name: 'Patient History', icon: ClipboardList },
  { name: 'Lab & Radiology', icon: FlaskConical },
  { name: 'My Templates', icon: FileText },
];
const doctorSectionPaths = {
  Dashboard: 'dashboard',
  Appointments: 'appointments',
  'My Patients': 'my-patients',
  Consultations: 'consultations',
  'Patient History': 'patient-history',
  'Lab & Radiology': 'lab-radiology',
  'My Templates': 'templates',
};
const ACTIVE_CONSULTATION_KEY = 'doctor.active-consultation-appointment-id';

function sectionFromPath(pathname) {
  const segments = pathname.split('/').filter(Boolean);
  if (segments.length === 1) return 'Dashboard';
  if (segments.length !== 2) return null;
  const sectionPath = segments[1];
  if (sectionPath === 'patients') return 'My Patients';
  return (
    Object.entries(doctorSectionPaths).find(([, path]) => path === sectionPath)?.[0] || null
  );
}
function recentAppointmentId(appointments) {
  const byRecency = (first, second) => {
    const firstAt = Date.parse(first.scheduledStartAt || '') || 0;
    const secondAt = Date.parse(second.scheduledStartAt || '') || 0;
    return firstAt - secondAt || String(first.id).localeCompare(String(second.id));
  };
  const latest = [...appointments].sort(byRecency).at(-1);
  if (!latest) return null;
  const latestActive = appointments
    .filter((item) => !['CANCELLED', 'NO_SHOW'].includes(item.rawStatus)
      && !['Cancelled'].includes(item.status))
    .sort(byRecency)
    .at(-1);
  return (latestActive || latest).id;
}
function Status({ children }) {
  return (
    <span className={`portal-status ${children.toLowerCase().replaceAll(/[^a-z]+/g, '-')}`}>
      {children}
    </span>
  );
}
function DoctorAccount({ profile, profileError }) {
  const [open, setOpen] = useState(false);
  const authUser = getSessionManager('DOCTOR').getAuth()?.user || {};
  const name =
    profile?.fullName ||
    authUser.fullName ||
    [authUser.firstName, authUser.middleName, authUser.lastName].filter(Boolean).join(' ') ||
    authUser.name ||
    authUser.email ||
    'Doctor';
  const department = profile?.department || authUser.department || profile?.designation || 'Doctor';
  const initials = name
    .replace(/^Dr\.?\s*/i, '')
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0])
    .join('')
    .toUpperCase();

  return (
    <div className="portal-user">
      <span className="portal-avatar">{initials || 'DR'}</span>
      <span>
        <b>{name}</b>
        <small>{department}</small>
        {profileError && (
          <small className="portal-account-error" role="alert">
            Profile unavailable
          </small>
        )}
      </span>
      <button
        type="button"
        className="portal-user-menu-button"
        aria-label="Account options"
        aria-expanded={open}
        onClick={() => setOpen((current) => !current)}
      >
        <MoreHorizontal size={18} />
      </button>
      {open && (
        <div className="portal-user-menu">
          <HospitalLogoutControl role="DOCTOR" />
        </div>
      )}
    </div>
  );
}
function Panel({ title, kicker, action, children, className = '' }) {
  return (
    <section className={`portal-panel ${className}`}>
      <div className="portal-panel-head">
        <div>
          {kicker && <p className="portal-kicker">{kicker}</p>}
          <h2>{title}</h2>
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}
function PageHeading({ title, subtitle, action, branding = 'Doctor Portal' }) {
  return (
    <div className="portal-page-heading">
      <div>
        {branding && <p className="portal-kicker">{branding}</p>}
        <h1>{title}</h1>
        <p>{subtitle}</p>
      </div>
      {action}
    </div>
  );
}
function hospitalTodayLabel(timeZone = 'UTC') {
  return new Intl.DateTimeFormat('en-IN', {
    timeZone,
    weekday: 'short',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(new Date());
}
function SearchBox({ value, onChange, placeholder }) {
  return (
    <label className="portal-search">
      <Search size={16} />
      <input
        value={value}
        onChange={(event) => onChange(event.target.value)}
        placeholder={placeholder}
      />
    </label>
  );
}
export default function DoctorPortal() {
  const location = useLocation();
  const routerNavigate = useNavigate();
  const hasDoctorAuth = Boolean(getSessionManager('DOCTOR').getAuth()?.accessToken);
  const section = sectionFromPath(location.pathname);
  const sectionRef = useRef(section);
  sectionRef.current = section;
  const appointmentIdFromUrl = new URLSearchParams(location.search).get('appointmentId');
  const patientIdFromUrl = new URLSearchParams(location.search).get('patientId');
  const [patients, setPatients] = useState(() =>
    getSessionManager('DOCTOR').getAuth()?.accessToken ? [] : initialPatients
  );
  const [appointments, setAppointments] = useState(() =>
    getSessionManager('DOCTOR').getAuth()?.accessToken ? [] : initialAppointments
  );
  const [appointmentsRevision, setAppointmentsRevision] = useState(0);
  const [appointmentsLoading, setAppointmentsLoading] = useState(false);
  const [appointmentsError, setAppointmentsError] = useState('');
  const [dashboardSummary, setDashboardSummary] = useState(null);
  const [dashboardSummaryLoading, setDashboardSummaryLoading] = useState(false);
  const [dashboardSummaryError, setDashboardSummaryError] = useState('');
  const [doctorProfile, setDoctorProfile] = useState(null);
  const [doctorProfileError, setDoctorProfileError] = useState('');
  const [appointmentPageData, setAppointmentPageData] = useState(null);
  const [appointmentRefresh, setAppointmentRefresh] = useState(0);
  const [patientPageData, setPatientPageData] = useState(null);
  const [diagnosticPageData, setDiagnosticPageData] = useState(null);
  const [portalListLoading, setPortalListLoading] = useState(false);
  const [portalListError, setPortalListError] = useState('');
  const [templates, setTemplates] = useState(() =>
    getSessionManager('DOCTOR').getAuth()?.accessToken ? [] : initialTemplates
  );
  const [search, setSearch] = useState('');
  const [templateSearch, setTemplateSearch] = useState('');
  const [debouncedTemplateSearch, setDebouncedTemplateSearch] = useState('');
  const [favoriteTemplatesOnly, setFavoriteTemplatesOnly] = useState(false);
  const [templatePage, setTemplatePage] = useState(1);
  const [templatePageSize, setTemplatePageSize] = useState(9);
  const [appointmentPage, setAppointmentPage] = useState(0);
  const [patientPage, setPatientPage] = useState(1);
  const [reportPage, setReportPage] = useState(1);
  const [filter, setFilter] = useState('All');
  const [diagnosticFilter, setDiagnosticFilter] = useState('All');
  const [diagnosticScope, setDiagnosticScope] = useState('MY_PATIENTS');
  const [diagnosticRetry, setDiagnosticRetry] = useState(0);
  const [selectedPatient, setSelectedPatient] = useState(null);
  const [consultationPatient, setConsultationPatient] = useState(null);
  const [consultationType, setConsultationType] = useState();
  const [consultationAppointment, setConsultationAppointment] = useState(null);
  const [templateDetails, setTemplateDetails] = useState(null);
  const [templateToDelete, setTemplateToDelete] = useState(null);
  const [templateDeleteError, setTemplateDeleteError] = useState('');
  const [templateDeleting, setTemplateDeleting] = useState(false);
  const [templateEditing, setTemplateEditing] = useState(null);
  const [favoriteUpdatingIds, setFavoriteUpdatingIds] = useState(() => new Set());
  const [startingAppointmentId, setStartingAppointmentId] = useState('');
  const [report, setReport] = useState(null);
  const [toast, setToast] = useState('');
  const toastTimer = useRef(null);
  const templateActionController = useRef(null);
  const auditedDiagnosticViews = useRef(new Set());
  const pendingDiagnosticViews = useRef(new Set());
  const [menuOpen, setMenuOpen] = useState(false);
  const [templateOpen, setTemplateOpen] = useState(false);
  const notify = useCallback((message) => {
    setToast(message);
    if (toastTimer.current) window.clearTimeout(toastTimer.current);
    toastTimer.current = window.setTimeout(() => setToast(''), 2400);
  }, []);
  const portalBranding = [
    doctorProfile?.hospitalName,
    doctorProfile?.branchName,
  ].filter((value, index, values) => value && values.indexOf(value) === index)
    .join(' · ') || 'Doctor Portal';
  const branchTimeZone = dashboardSummary?.timeZone || doctorProfile?.timeZone || 'UTC';
  const openDiagnosticReport = async (item) => {
    if (!item.crossDoctor) {
      setReport(item);
      return;
    }
    const targetId = item.reportId || item.orderId;
    if (!item.orderId || !targetId) {
      notify('This report cannot be opened because its audit reference is unavailable.');
      return;
    }
    const key = `${item.department}:${targetId}`;
    if (auditedDiagnosticViews.current.has(key)) {
      setReport(item);
      return;
    }
    if (pendingDiagnosticViews.current.has(key)) return;
    pendingDiagnosticViews.current.add(key);
    try {
      await recordDoctorDiagnosticView(item);
      auditedDiagnosticViews.current.add(key);
      setReport(item);
    } catch (failure) {
      notify(failure.message || 'Cross-doctor report access could not be audited.');
    } finally {
      pendingDiagnosticViews.current.delete(key);
    }
  };
  useEffect(() => {
    if (!hasDoctorAuth) return undefined;
    let active = true;
    const controller = new AbortController();
    setDoctorProfileError('');
    fetchDoctorProfile({ signal: controller.signal })
      .then((profile) => {
        if (active) setDoctorProfile(profile);
      })
      .catch((failure) => {
        if (active && !controller.signal.aborted) {
          setDoctorProfileError(failure.message || 'Doctor profile could not be loaded.');
        }
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [hasDoctorAuth]);
  useEffect(() => {
    if (!hasDoctorAuth) return undefined;
    let active = true;
    const controller = new AbortController();
    setDashboardSummaryLoading(true);
    setDashboardSummaryError('');
    fetchDoctorDashboardSummary({ signal: controller.signal })
      .then((summary) => {
        if (active) setDashboardSummary(summary);
      })
      .catch((failure) => {
        if (active && !controller.signal.aborted) {
          setDashboardSummary(null);
          setDashboardSummaryError(failure.message || 'Doctor dashboard could not be loaded.');
        }
      })
      .finally(() => {
        if (active) setDashboardSummaryLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [appointmentsRevision, hasDoctorAuth]);
  useEffect(() => {
    if (!getSessionManager('DOCTOR').getAuth()?.accessToken) return undefined;
    let active = true;
    const controller = new AbortController();
    setAppointmentsLoading(true);
    setAppointmentsError('');
    fetchDoctorAppointments({ signal: controller.signal })
      .then((rows) => {
        if (!active) return;
        setAppointments(rows);
        const byPatient = new Map();
        rows.forEach((item) => {
          if (!byPatient.has(item.patientId)) {
            byPatient.set(item.patientId, {
              id: item.patientMrn || item.patientId,
              patientId: item.patientId,
              name: item.patientName || 'Assigned patient',
              age: item.patientAge ?? '—',
              gender: item.patientGender || 'Not recorded',
              department: item.department || '—',
              phone: item.patientPhone || '',
              lastVisit: 'Assigned appointment',
              status: 'Active',
            });
          }
        });
        setPatients([...byPatient.values()]);
      })
      .catch((failure) => {
        if (!active || controller.signal.aborted) return;
        setAppointments([]);
        setPatients([]);
        setAppointmentsError(failure.message || 'Doctor appointments could not be loaded.');
      })
      .finally(() => {
        if (active) setAppointmentsLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [appointmentsRevision]);
  useEffect(() => {
    if (!hasDoctorAuth || section !== 'Appointments') return undefined;
    let active = true;
    const controller = new AbortController();
    setAppointmentPageData(null);
    setPortalListLoading(true);
    setPortalListError('');
    fetchDoctorAppointmentsPage({
      page: appointmentPage,
      size: 7,
      status: filter === 'Waiting' ? 'WAITING' : filter === 'Completed' ? 'COMPLETED' : undefined,
      type:
        filter === 'Follow-up'
          ? 'FOLLOW_UP'
          : filter === 'Consultation'
            ? 'CONSULTATION'
            : undefined,
      query: search,
      signal: controller.signal,
    })
      .then((data) => {
        if (active) setAppointmentPageData(data);
      })
      .catch((failure) => {
        if (!active || controller.signal.aborted) return;
        setAppointmentPageData(null);
        setPortalListError(failure.message || 'Appointments could not be loaded.');
      })
      .finally(() => {
        if (active) setPortalListLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [appointmentPage, appointmentRefresh, filter, hasDoctorAuth, search, section]);
  useEffect(() => {
    if (!hasDoctorAuth || section !== 'My Patients') return undefined;
    let active = true;
    const controller = new AbortController();
    setPatientPageData(null);
    setPortalListLoading(true);
    setPortalListError('');
    fetchDoctorPatientsPage({
      page: patientPage,
      size: 7,
      query: search,
      status: filter === 'Follow-up Due'
        ? 'FOLLOW_UP_DUE'
        : filter === 'Visited this month'
          ? 'VISITED_THIS_MONTH'
          : 'ALL',
      signal: controller.signal,
    })
      .then((data) => {
        if (active) {
          setPatientPageData({
            ...data,
            content: data.content.map((item) => ({
              ...item,
              id: item.patientId || item.id,
              displayId: item.id,
              age: item.age ?? '—',
              gender: item.gender || '—',
              phone: item.phone || '—',
              department: item.department || '—',
              status: item.status === 'ACTIVE' ? 'Active' : item.status,
              lastVisit: item.lastVisit
                ? new Date(item.lastVisit).toLocaleDateString('en-IN', {
                    timeZone: 'Asia/Kolkata',
                    day: '2-digit',
                    month: 'short',
                    year: 'numeric',
                  })
                : '—',
            })),
          });
        }
      })
      .catch((failure) => {
        if (!active || controller.signal.aborted) return;
        setPatientPageData(null);
        setPortalListError(failure.message || 'Assigned patients could not be loaded.');
      })
      .finally(() => {
        if (active) setPortalListLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [filter, hasDoctorAuth, patientPage, search, section]);
  useEffect(() => {
    if (!hasDoctorAuth || section !== 'Lab & Radiology') return undefined;
    let active = true;
    const controller = new AbortController();
    setDiagnosticPageData(null);
    setPortalListLoading(true);
    setPortalListError('');
    fetchDoctorDiagnosticsPage({
      page: reportPage,
      size: 7,
      query: search,
      department: diagnosticFilter,
      scope: diagnosticScope,
      signal: controller.signal,
    })
      .then((data) => {
        if (active) setDiagnosticPageData(data);
      })
      .catch((failure) => {
        if (!active || controller.signal.aborted) return;
        setDiagnosticPageData(null);
        setPortalListError(failure.message || 'Diagnostic records could not be loaded.');
      })
      .finally(() => {
        if (active) setPortalListLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [
    diagnosticFilter,
    diagnosticRetry,
    diagnosticScope,
    hasDoctorAuth,
    reportPage,
    search,
    section,
  ]);
  useEffect(() => {
    if (
      !getSessionManager('DOCTOR').getAuth()?.accessToken ||
      !['Consultations', 'My Templates'].includes(section)
    )
      return undefined;
    let active = true;
    const controller = new AbortController();
    fetchDoctorCareTemplates({ signal: controller.signal })
      .then((rows) => {
        if (active) setTemplates(rows);
      })
      .catch((failure) => {
        if (!active || controller.signal.aborted || sectionRef.current !== section) return;
        notify(failure.message || 'Care templates could not be loaded.');
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [notify, section]);
  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedTemplateSearch(templateSearch.trim()), 275);
    return () => window.clearTimeout(timer);
  }, [templateSearch]);
  useEffect(() => {
    if (!getSessionManager('DOCTOR').getAuth()?.accessToken) return undefined;
    const storedId = sessionStorage.getItem(ACTIVE_CONSULTATION_KEY);
    if (!storedId) return undefined;
    const appointment = appointments.find((item) => item.appointmentId === storedId);
    if (appointment && ['Completed', 'Cancelled'].includes(appointment.status)) {
      sessionStorage.removeItem(ACTIVE_CONSULTATION_KEY);
      if (appointment.status === 'Completed') clearConsultationDraft(storedId);
    }
    return undefined;
  }, [appointments]);
  useEffect(
    () => () => {
      templateActionController.current?.abort();
      if (toastTimer.current) window.clearTimeout(toastTimer.current);
    },
    []
  );
  useEffect(() => {
    templateActionController.current?.abort();
  }, [section]);
  const patientById = useCallback(
    (id, appointmentData) => {
      const localPatient = patients.find((item) => item.id === id || item.patientId === id);
      if (localPatient) return localPatient;
      const appointment = appointments.find((item) => item.patientId === id) || appointmentData;
      if (!appointment) return null;
      return {
        id: appointment.patientMrn || appointment.patientId,
        patientId: appointment.patientId,
        name: appointment.patientName || 'Assigned patient',
        age: appointment.patientAge ?? '—',
        gender: appointment.patientGender || '—',
        department: appointment.department || '—',
        phone: appointment.patientPhone || '',
      };
    },
    [appointments, patients]
  );
  useEffect(() => {
    if (section !== 'Consultations' || !appointmentIdFromUrl) return;
    sessionStorage.setItem(ACTIVE_CONSULTATION_KEY, appointmentIdFromUrl);
    const appointment = appointments.find((item) => item.appointmentId === appointmentIdFromUrl);
    if (appointment) {
      if (consultationAppointment?.id === appointmentIdFromUrl && consultationPatient) return;
      if (['Completed', 'Cancelled'].includes(appointment.status)) {
        sessionStorage.removeItem(ACTIVE_CONSULTATION_KEY);
      }
      setConsultationPatient(patientById(appointment.patientId, appointment));
      setConsultationType(appointment.type);
      setConsultationAppointment(appointment);
      return;
    }
    if (consultationAppointment?.id === appointmentIdFromUrl) return;
    setConsultationPatient(null);
    setConsultationAppointment({ id: appointmentIdFromUrl });
  }, [
    appointmentIdFromUrl,
    appointments,
    consultationAppointment,
    consultationPatient,
    patientById,
    section,
  ]);
  const filteredPatients = useMemo(
    () =>
      patients.filter((item) =>
        `${item.name} ${item.phone} ${item.id} ${item.department}`
          .toLowerCase()
          .includes(search.toLowerCase())
      ),
    [patients, search]
  );
  const filteredAppointments = useMemo(
    () =>
      appointments.filter(
        (item) =>
          (filter === 'All' ||
            item.status === filter ||
            (filter === 'Follow-up' && item.type === 'Follow-up') ||
            (filter === 'Consultation' && item.type.includes('Consultation'))) &&
          `${patientById(item.patientId, item)?.name || item.patientName || ''} ${item.reason}`
            .toLowerCase()
            .includes(search.toLowerCase())
      ),
    [appointments, filter, patientById, search]
  );
  const filteredDirectoryPatients = filteredPatients.filter(
    (item) =>
      filter === 'All' ||
      filter === 'All Patients' ||
      (filter === 'Follow-up Due' && item.status === 'Review due') ||
      (filter === 'New Patients' && item.lastVisit.includes('Apr'))
  );
  const appointmentPagination = hasDoctorAuth
    ? serverPagination(appointmentPageData, appointmentPage + 1)
    : paginateItems(filteredAppointments, appointmentPage + 1);
  const patientPagination = hasDoctorAuth
    ? serverPagination(patientPageData, patientPage)
    : paginateItems(filteredDirectoryPatients, patientPage);
  const reportPagination = hasDoctorAuth
    ? serverPagination(diagnosticPageData, reportPage)
    : paginateItems([], reportPage);
  const historyPatient = patientIdFromUrl
    ? [selectedPatient, ...patients].find((item) =>
        item && String(item.patientId || item.id) === patientIdFromUrl) || null
    : selectedPatient || patients[0] || null;
  const filteredTemplates = useMemo(() => {
    const query = debouncedTemplateSearch.toLowerCase();
    return templates
      .filter((item) => {
        if (favoriteTemplatesOnly && !item.favorite) return false;
        const searchableText = [
          item.templateName,
          item.name,
          item.category,
          item.customCategoryLabel,
          item.customCategoryName,
          item.instructions,
          item.description,
          ...(item.medicines || []).map((medicine) => medicine.medicineName),
        ]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        return searchableText.includes(query);
      })
      .sort((first, second) => Number(Boolean(second.favorite)) - Number(Boolean(first.favorite)));
  }, [debouncedTemplateSearch, favoriteTemplatesOnly, templates]);
  const templateTotalPages = Math.max(1, Math.ceil(filteredTemplates.length / templatePageSize));
  const currentTemplatePage = Math.min(templatePage, templateTotalPages);
  const paginatedTemplates = filteredTemplates.slice(
    (currentTemplatePage - 1) * templatePageSize,
    currentTemplatePage * templatePageSize
  );
  const templateRangeStart = filteredTemplates.length
    ? (currentTemplatePage - 1) * templatePageSize + 1
    : 0;
  const templateRangeEnd = Math.min(
    currentTemplatePage * templatePageSize,
    filteredTemplates.length
  );
  const resetListPages = () => {
    setAppointmentPage(0);
    setPatientPage(1);
    setReportPage(1);
  };
  const handleListSearchChange = (value) => {
    setSearch(value);
    resetListPages();
  };
  const handleListFilterChange = (value) => {
    setFilter(value);
    resetListPages();
  };
  const navigate = (next, appointmentId = null, patientId = null) => {
    const activeId = consultationAppointment?.id || appointmentIdFromUrl;
    if (section === 'Consultations' && next !== 'Consultations' && activeId) {
      sessionStorage.setItem(ACTIVE_CONSULTATION_KEY, activeId);
    }
    if (next === 'Consultations' && appointmentId) {
      sessionStorage.setItem(ACTIVE_CONSULTATION_KEY, appointmentId);
    }
    const params = new URLSearchParams();
    if (next === 'Consultations' && appointmentId) params.set('appointmentId', appointmentId);
    if (next === 'Patient History' && patientId) params.set('patientId', patientId);
    routerNavigate({
      pathname: `/doctor/${doctorSectionPaths[next] || doctorSectionPaths.Dashboard}`,
      search: params.toString() ? `?${params.toString()}` : '',
    });
    setSearch('');
    setFilter('All');
    resetListPages();
    setMenuOpen(false);
    setConsultationPatient(null);
    setConsultationAppointment(null);
  };
  const openPatientHistory = (patient) => {
    setSelectedPatient(patient);
    navigate('Patient History', null, patient.patientId || patient.id);
  };
  const startConsultation = async (patient, type, appointment) => {
    if (!appointment?.appointmentId) {
      notify('Choose an assigned appointment to start a consultation.');
      return;
    }
    if (!getSessionManager('DOCTOR').getAuth()?.accessToken) {
      notify('Sign in to start this assigned consultation.');
      return;
    }
    setStartingAppointmentId(appointment.appointmentId);
    const controller = new AbortController();
    templateActionController.current?.abort();
    templateActionController.current = controller;
    try {
      const workspace = await startDoctorConsultation(appointment.appointmentId, {
        signal: controller.signal,
      });
      if (
        workspace?.appointment?.id !== appointment.appointmentId ||
        !workspace.consultation?.id ||
        !['DRAFT', 'IN_PROGRESS'].includes(workspace.consultation.status)
      ) {
        throw new Error('The selected appointment did not return an editable consultation.');
      }
      sessionStorage.setItem(ACTIVE_CONSULTATION_KEY, appointment.appointmentId);
      setAppointments((current) =>
        current.map((item) =>
          item.appointmentId === appointment.appointmentId
            ? { ...item, status: 'In Consultation' }
            : item
        )
      );
      setAppointmentPageData(null);
      setAppointmentRefresh((value) => value + 1);
      setAppointmentsRevision((value) => value + 1);
      navigate('Consultations', appointment.appointmentId);
      setConsultationPatient(patient);
      setConsultationType(type);
      setConsultationAppointment(workspace.appointment);
    } catch (error) {
      if (!controller.signal.aborted && sectionRef.current === section) {
        notify(error.message || 'Start consultation failed. Refresh appointments and try again.');
      }
    } finally {
      if (templateActionController.current === controller) templateActionController.current = null;
      setStartingAppointmentId('');
    }
  };
  const openTemplateEditor = (template) => {
    setTemplateEditing(template);
    setTemplateDetails(null);
    setTemplateOpen(true);
  };
  const requestTemplateDelete = (template) => {
    setTemplateDeleteError('');
    setTemplateToDelete(template);
  };
  const toggleTemplateFavorite = async (template) => {
    const isFavorite = !template.favorite;
    setTemplates((current) =>
      current.map((item) => (item.id === template.id ? { ...item, favorite: isFavorite } : item))
    );
    setFavoriteUpdatingIds((current) => new Set(current).add(template.id));
    try {
      await updateDoctorCareTemplateFavorite(template.id, isFavorite);
    } catch (error) {
      setTemplates((current) =>
        current.map((item) =>
          item.id === template.id ? { ...item, favorite: template.favorite } : item
        )
      );
      notify(error.message || 'Favorite status could not be updated.');
    } finally {
      setFavoriteUpdatingIds((current) => {
        const next = new Set(current);
        next.delete(template.id);
        return next;
      });
    }
  };
  const confirmDeleteTemplate = async () => {
    if (!templateToDelete || templateDeleting) return;
    const templateId = templateToDelete.id;
    setTemplateDeleting(true);
    setTemplateDeleteError('');
    try {
      await deleteDoctorCareTemplate(templateId);
      setTemplates((current) => current.filter((template) => template.id !== templateId));
      setTemplateDetails(null);
      setTemplateToDelete(null);
      notify('Care template deleted');
    } catch (error) {
      setTemplateDeleteError(error.message || 'Care template could not be deleted.');
    } finally {
      setTemplateDeleting(false);
    }
  };
  const pageIcon = navigation.find((item) => item.name === section)?.icon ?? LayoutDashboard;
  const PageIcon = pageIcon;
  if (!section) return <Navigate to="/404" replace />;
  if (section === 'Consultations')
    return (
      <div className="doctor-portal">
        <aside className={`portal-sidebar ${menuOpen ? 'open' : ''}`}>
          <button className="portal-brand" onClick={() => navigate('Dashboard')}>
            <span className="portal-brand-mark">
              <HeartPulse size={20} />
            </span>
            <span>
              careflow<small>CLINICAL SUITE</small>
            </span>
          </button>
          <p className="portal-nav-label">WORKSPACE</p>
          <nav aria-label="Doctor portal navigation">
            {navigation.map(({ name, icon: Icon }) => (
              <button
                key={name}
                className={`portal-nav-item ${section === name ? 'active' : ''}`}
                onClick={() => navigate(name)}
                aria-current={section === name ? 'page' : undefined}
              >
                <Icon size={18} />
                <span>{name}</span>
                {name === 'Appointments' && (
                  <span className="portal-nav-count">
                    {dashboardSummary?.appointments ?? (hasDoctorAuth ? '—' : appointments.length)}
                  </span>
                )}
              </button>
            ))}
          </nav>
          <p className="portal-nav-label">ACCOUNT</p>
          <div className="portal-sidebar-bottom">
            <DoctorAccount profile={doctorProfile} profileError={doctorProfileError} />
          </div>
        </aside>
        {menuOpen && (
          <button
            className="portal-scrim"
            aria-label="Close navigation"
            onClick={() => setMenuOpen(false)}
          />
        )}
        <main className="portal-main">
          <header className="portal-topbar">
            <button
              className="portal-icon-button portal-menu-button"
              aria-label="Open navigation"
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen(!menuOpen)}
            >
              <Menu size={19} />
            </button>
            <div className="portal-breadcrumb">
              Workspace <span>/</span> <b>Consultations</b>
            </div>
            <div className="portal-topbar-tools">
              <span className="portal-open-status">
                <i /> Clinic open
              </span>
              <button className="portal-icon-button" aria-label="Notifications">
                <Bell size={18} />
              </button>
              <span className="portal-top-date">{hospitalTodayLabel(branchTimeZone)}</span>
            </div>
          </header>
          <ConsultationWorkspace
            key={consultationAppointment?.id}
            embedded
            patient={consultationPatient}
            doctorProfile={doctorProfile}
            hospital={doctorProfile?.hospital || consultationAppointment?.hospital}
            visitType={consultationType}
            appointmentId={consultationAppointment?.id}
            appointment={consultationAppointment}
            careTemplates={templates}
            onCompleted={(workspace) => {
              sessionStorage.removeItem(ACTIVE_CONSULTATION_KEY);
              clearConsultationDraft(workspace.appointment.id);
              setConsultationAppointment(workspace.appointment);
              setAppointments((current) =>
                current.map((item) =>
                  item.id === workspace.appointment.id ? { ...item, status: 'Completed' } : item
                )
              );
              setAppointmentPageData(null);
              setAppointmentRefresh((value) => value + 1);
              setAppointmentsRevision((value) => value + 1);
              notify('Consultation completed and saved.');
            }}
            onNavigate={(page) => navigate(page)}
          />
        </main>
      </div>
    );
  return (
    <div
      className={`doctor-portal ${section === 'Dashboard' ? 'portal-dashboard-view' : ''} ${section === 'Patient History' ? 'portal-history-view' : ''}`}
    >
      <aside className={`portal-sidebar ${menuOpen ? 'open' : ''}`}>
        <button className="portal-brand" onClick={() => navigate('Dashboard')}>
          <span className="portal-brand-mark">
            <HeartPulse size={20} />
          </span>
          <span>
            careflow<small>CLINICAL SUITE</small>
          </span>
        </button>
        <p className="portal-nav-label">WORKSPACE</p>
        <nav aria-label="Doctor portal navigation">
          {navigation.map(({ name, icon: Icon }) => (
            <button
              key={name}
              className={`portal-nav-item ${section === name ? 'active' : ''}`}
              onClick={() => navigate(name)}
              aria-current={section === name ? 'page' : undefined}
            >
              <Icon size={18} />
              <span>{name}</span>
              {name === 'Appointments' && (
                <span className="portal-nav-count">
                  {dashboardSummary?.appointments ?? (hasDoctorAuth ? '—' : appointments.length)}
                </span>
              )}
            </button>
          ))}
        </nav>
        <p className="portal-nav-label">ACCOUNT</p>
        <div className="portal-sidebar-bottom">
          <DoctorAccount profile={doctorProfile} profileError={doctorProfileError} />
        </div>
      </aside>
      {menuOpen && (
        <button
          className="portal-scrim"
          aria-label="Close navigation"
          onClick={() => setMenuOpen(false)}
        />
      )}
      <main className="portal-main">
        <header className="portal-topbar">
          <button
            className="portal-icon-button portal-menu-button"
            aria-label="Open navigation"
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen(!menuOpen)}
          >
            <Menu size={19} />
          </button>
          <div className="portal-breadcrumb">
            Workspace <span>/</span> <b>{section}</b>
          </div>
          <div className="portal-topbar-tools">
            <span className="portal-open-status">
              <i /> Clinic open
            </span>
            <button
              className="portal-icon-button"
              aria-label="Notifications"
              onClick={() => notify('You’re all caught up')}
            >
              <Bell size={18} />
            </button>
            <span className="portal-top-date">{hospitalTodayLabel(branchTimeZone)}</span>
          </div>
        </header>
        <div className="portal-content">
          {section === 'Dashboard' && (
            <>
              <PageHeading
                title="Doctor Dashboard"
                subtitle="A snapshot of your assigned care and today's work."
                branding={portalBranding}
              />
              {dashboardSummaryLoading && <p role="status">Loading dashboard summary…</p>}
              {dashboardSummaryError && (
                <p className="portal-error" role="alert">{dashboardSummaryError}</p>
              )}
              {appointmentsLoading && <p role="status">Loading appointment details…</p>}
              {appointmentsError && (
                <p className="portal-error" role="alert">{appointmentsError}</p>
              )}
              <div className="portal-stat-grid">
                {[
                  {
                    label: 'Assigned patients',
                    value: dashboardSummary?.assignedPatients ?? '—',
                    icon: Users,
                    note: 'Patients with assigned appointments',
                  },
                  {
                    label: 'Appointments',
                    value: dashboardSummary?.appointments ?? '—',
                    icon: CalendarDays,
                    note: 'All assigned appointments',
                  },
                  {
                    label: 'Pending consults',
                    value: dashboardSummary?.pendingConsults ?? '—',
                    icon: ClipboardList,
                    note: 'Ready for review',
                  },
                  {
                    label: 'Completed today',
                    value: dashboardSummary?.completedToday ?? '—',
                    icon: Activity,
                    note: 'On track for today',
                  },
                ].map(({ label, value, icon: Icon, note }) => (
                  <article className="portal-stat-card" key={label}>
                    <div className="portal-stat-header">
                      <span className="portal-stat-icon">
                        <Icon size={19} />
                      </span>
                      <span className="portal-stat-label">{label}</span>
                    </div>
                    <strong>{value}</strong>
                    <small>{note}</small>
                  </article>
                ))}
              </div>
            </>
          )}
          {section === 'Appointments' && (
            <>
              <PageHeading
                title="Appointments"
                subtitle="View and manage your assigned patient appointments."
                branding={null}
              />
              {appointmentsLoading && <p role="status">Loading assigned appointments…</p>}
              {appointmentsError && (
                <p className="portal-error" role="alert">
                  {appointmentsError}
                </p>
              )}
              {portalListLoading && <p role="status">Loading appointment page…</p>}
              {portalListError && (
                <p className="portal-error" role="alert">
                  {portalListError}
                </p>
              )}

              <Panel kicker="ASSIGNED APPOINTMENTS" title="Appointment list">
                <div className="portal-toolbar">
                  <div className="portal-filter-pills">
                    {['All', 'Consultation', 'Follow-up', 'Waiting', 'Completed'].map((item) => (
                      <button
                        key={item}
                        className={filter === item ? 'selected' : ''}
                        onClick={() => handleListFilterChange(item)}
                      >
                        {item}
                      </button>
                    ))}
                  </div>
                  <SearchBox
                    value={search}
                    onChange={handleListSearchChange}
                    placeholder="Search patient or reason"
                  />
                </div>
                <AppointmentTable
                  appointments={appointmentPagination.items}
                  patientById={patientById}
                  onSelect={setSelectedPatient}
                  onStartConsultation={startConsultation}
                  startingAppointmentId={startingAppointmentId}
                  recentAppointmentId={appointmentPage === 0
                    ? recentAppointmentId(appointmentPagination.items)
                    : null}
                  onResetFilters={() => {
                    setFilter('All');
                    setSearch('');
                    setAppointmentPage(0);
                  }}
                />
                <ListPagination
                  pagination={appointmentPagination}
                  itemLabel="appointments"
                  ariaLabel="Appointment pages"
                  onChange={(page) => setAppointmentPage(page - 1)}
                />
              </Panel>
            </>
          )}
          {section === 'My Patients' && (
            <>
              <PageHeading
                title="My Patients"
                subtitle="Your assigned patient directory and follow-up status."
                branding={portalBranding}
              />
              <Panel kicker="ASSIGNED PANEL" title="Patient directory">
                {portalListLoading && <p role="status">Loading patient page…</p>}
                {portalListError && (
                  <p className="portal-error" role="alert">
                    {portalListError}
                  </p>
                )}
                <div className="portal-toolbar">
                  <div className="portal-filter-pills">
                    {['All Patients', 'Follow-up Due', 'Visited this month'].map((item) => (
                      <button
                        key={item}
                        className={filter === item ? 'selected' : ''}
                        onClick={() => handleListFilterChange(item)}
                      >
                        {item}
                      </button>
                    ))}
                  </div>
                  <SearchBox
                    value={search}
                    onChange={handleListSearchChange}
                    placeholder="Name, mobile, ID or UHID"
                  />
                </div>
                <PatientTable patients={patientPagination.items} onSelect={openPatientHistory} />
                <ListPagination
                  pagination={patientPagination}
                  itemLabel="patients"
                  ariaLabel="Patient pages"
                  onChange={setPatientPage}
                />
              </Panel>
            </>
          )}
          {section === 'Patient History' &&
            (historyPatient ? (
              <PatientProfile
                patient={historyPatient}
                doctorProfile={doctorProfile}
                onStartConsultation={(appointmentId) => {
                  if (appointmentId) navigate('Consultations', appointmentId);
                }}
              />
            ) : (
              <Panel kicker="PATIENT RECORDS" title="Patient history">
                {appointmentsLoading && patientIdFromUrl ? (
                  <p role="status">Loading selected patient…</p>
                ) : patientIdFromUrl ? (
                  <p className="portal-empty">The selected patient is not available in this doctor workspace.</p>
                ) : appointmentsLoading || portalListLoading ? (
                  <p role="status">Loading patient history…</p>
                ) : (
                  <p className="portal-empty">No patient history is available yet.</p>
                )}
              </Panel>
            ))}
          {section === 'Lab & Radiology' && (
            <>
              <PageHeading
                title="Lab & Radiology"
                subtitle="Review diagnostic reports and imaging for this branch."
                branding={portalBranding}
              />
              <Panel kicker="PATIENT RECORDS" title="Recent reports">
                {diagnosticPageData?.resultPermissionGranted === false && (
                  <p className="portal-error" role="alert">
                    Result details are hidden. Your account is missing the LAB_RESULT_VIEW permission.
                  </p>
                )}
                {portalListError && (
                  <div className="portal-diagnostic-error" role="alert">
                    <span>{portalListError}</span>
                    <button
                      className="portal-row-button"
                      type="button"
                      onClick={() => setDiagnosticRetry((current) => current + 1)}
                    >
                      Retry
                    </button>
                  </div>
                )}
                <div className="portal-toolbar">
                  <div className="portal-filter-pills">
                    {['All', 'Pathology', 'Radiology'].map((item) => (
                      <button
                        key={item}
                        type="button"
                        className={diagnosticFilter === item ? 'selected' : ''}
                        aria-pressed={diagnosticFilter === item}
                        onClick={() => {
                          setDiagnosticFilter(item);
                          setReportPage(1);
                        }}
                      >
                        {item}
                      </button>
                    ))}
                  </div>
                  <div
                    className="portal-filter-pills"
                    role="group"
                    aria-label="Diagnostic report scope"
                  >
                    {[
                      ['MY_PATIENTS', 'My Patients'],
                      ['ALL_BRANCH', 'All Branch'],
                    ].map(([value, label]) => (
                      <button
                        key={value}
                        type="button"
                        className={diagnosticScope === value ? 'selected' : ''}
                        aria-pressed={diagnosticScope === value}
                        onClick={() => {
                          setDiagnosticScope(value);
                          setReportPage(1);
                        }}
                      >
                        {label}
                      </button>
                    ))}
                  </div>
                  <SearchBox
                    value={search}
                    onChange={handleListSearchChange}
                    placeholder="Search patient, test, or result..."
                  />
                </div>
                {portalListLoading && (
                  <p className="portal-visually-hidden" role="status">
                    Loading diagnostic reports…
                  </p>
                )}
                <div className="portal-table-wrap">
                  <table className="portal-table">
                    <thead>
                      <tr>
                        <th>Patient</th>
                        <th>Latest Report Date</th>
                        <th>Tests</th>
                        <th>Department</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody aria-busy={portalListLoading}>
                      {portalListLoading &&
                        Array.from({ length: 5 }, (_, index) => (
                          <tr
                            className="portal-diagnostic-skeleton"
                            key={`skeleton-${index}`}
                            aria-hidden="true"
                          >
                            {Array.from({ length: 6 }, (_, cell) => (
                              <td key={`skeleton-${index}-${cell}`}>
                                <span />
                              </td>
                            ))}
                          </tr>
                        ))}
                      {!portalListLoading &&
                        !portalListError &&
                        diagnosticPageData &&
                        reportPagination.items.map((item) => (
                          <tr key={item.patientId || item.id}>
                            <td>
                              <div className="portal-diagnostic-patient">
                                <b>{item.patient.name}</b>
                                <small>
                                  {item.patient.id} · {item.patient.age} / {item.patient.gender}
                                </small>
                              </div>
                            </td>
                            <td>{item.date}</td>
                            <td>
                              <div className="portal-diagnostic-test">
                                <b>{item.latestTest}</b>
                                <small>
                                  {item.recordCount} {item.recordCount === 1 ? 'record' : 'records'}
                                  {' · '}
                                  {item.reportCount} finalized{' '}
                                  {item.reportCount === 1 ? 'report' : 'reports'}
                                </small>
                                {item.crossDoctor && (
                                  <small className="portal-ordered-by">
                                    Ordered by{' '}
                                    {item.orderingDoctorName || 'Unknown/external referral'}
                                  </small>
                                )}
                              </div>
                            </td>
                            <td>
                              <span className="portal-department-pill">{item.department}</span>
                            </td>
                            <td>
                              <Status>{item.status}</Status>
                            </td>
                            <td>
                              <button
                                className="portal-row-button"
                                type="button"
                                onClick={() => openDiagnosticReport(item)}
                              >
                                <Eye size={14} /> View Reports
                              </button>
                            </td>
                          </tr>
                        ))}
                      {!portalListLoading &&
                        !portalListError &&
                        diagnosticPageData &&
                        reportPagination.items.length === 0 && (
                          <tr>
                            <td colSpan={6}>
                              <div className="portal-empty">
                                No in-house Lab &amp; Radiology reports match your search.
                              </div>
                            </td>
                          </tr>
                        )}
                    </tbody>
                  </table>
                </div>
                <ListPagination
                  pagination={reportPagination}
                  itemLabel="patients"
                  ariaLabel="Lab and radiology pages"
                  onChange={setReportPage}
                />
              </Panel>
            </>
          )}
          {section === 'My Templates' && (
            <>
              <PageHeading
                title="My Templates"
                subtitle="Reusable, doctor-private drafts for common care plans."
                branding={portalBranding}
                action={
                  <button
                    className="portal-primary-button"
                    onClick={() => {
                      setTemplateEditing(null);
                      setTemplateOpen(true);
                    }}
                  >
                    <Plus size={16} /> Create template
                  </button>
                }
              />
              <div className="portal-template-toolbar">
                <TextField
                  aria-label="Search templates"
                  className="portal-template-search"
                  size="small"
                  inputProps={{ 'aria-label': 'Search templates' }}
                  placeholder="Search name, category, instructions, or medicine"
                  value={templateSearch}
                  onChange={(event) => {
                    setTemplateSearch(event.target.value);
                    setTemplatePage(1);
                  }}
                  InputProps={{
                    startAdornment: (
                      <InputAdornment position="start">
                        <Search size={17} aria-hidden="true" />
                      </InputAdornment>
                    ),
                    endAdornment: templateSearch ? (
                      <InputAdornment position="end">
                        <IconButton
                          aria-label="Clear template search"
                          size="small"
                          onClick={() => {
                            setTemplateSearch('');
                            setTemplatePage(1);
                          }}
                        >
                          <X size={16} aria-hidden="true" />
                        </IconButton>
                      </InputAdornment>
                    ) : null,
                  }}
                />
                <button
                  className="portal-secondary-button portal-template-favorites-filter"
                  aria-pressed={favoriteTemplatesOnly}
                  onClick={() => {
                    setFavoriteTemplatesOnly((current) => !current);
                    setTemplatePage(1);
                  }}
                >
                  <Star size={15} fill={favoriteTemplatesOnly ? 'currentColor' : 'none'} />
                  Favorites
                </button>
              </div>
              <div className="portal-template-grid">
                {paginatedTemplates.map((item) => (
                  <article className="portal-template-card" key={item.id}>
                    <div className="portal-template-meta">
                      <button
                        aria-label={`${item.favorite ? 'Remove' : 'Add'} ${item.name} favorite`}
                        aria-pressed={Boolean(item.favorite)}
                        disabled={favoriteUpdatingIds.has(item.id)}
                        onClick={() => toggleTemplateFavorite(item)}
                      >
                        <Star size={17} fill={item.favorite ? 'currentColor' : 'none'} />
                      </button>
                      <span>{item.category}</span>
                    </div>
                    <h2>{item.name}</h2>
                    <p>{item.description}</p>
                    <small title="Reusable draft · no patient identity">
                      {item.medicines?.length || 0} medicines
                      {(item.updatedAt || item.createdAt) &&
                        ` · Updated ${fFromNow(item.updatedAt || item.createdAt)}`}
                    </small>
                    <div className="portal-template-actions">
                      <div className="portal-template-action-group">
                        <button
                          className="portal-primary-button portal-template-card-action"
                          onClick={() => setTemplateDetails(item)}
                        >
                          <Eye size={14} aria-hidden="true" /> View details
                        </button>
                        <button
                          className="portal-secondary-button portal-template-card-action"
                          aria-label={`Edit ${item.name}`}
                          onClick={() => openTemplateEditor(item)}
                        >
                          <Pencil size={14} /> Edit
                        </button>
                      </div>
                      <button
                        className="portal-secondary-button portal-template-card-action portal-template-delete-button"
                        aria-label={`Delete ${item.name}`}
                        onClick={() => requestTemplateDelete(item)}
                      >
                        <Trash2 size={14} /> Delete
                      </button>
                    </div>
                  </article>
                ))}
              </div>
              {filteredTemplates.length > 0 && (
                <div className="portal-template-footer">
                  <span className="portal-template-count" aria-live="polite">
                    Showing {templateRangeStart}–{templateRangeEnd} of {filteredTemplates.length}{' '}
                    templates · Page {currentTemplatePage} of {templateTotalPages}
                  </span>
                  <label className="portal-template-page-size">
                    <span>Per page</span>
                    <Select
                      aria-label="Templates per page"
                      inputProps={{ 'aria-label': 'Templates per page' }}
                      size="small"
                      value={templatePageSize}
                      onChange={(event) => {
                        setTemplatePageSize(Number(event.target.value));
                        setTemplatePage(1);
                      }}
                    >
                      {[9, 12, 18, 24].map((size) => (
                        <MenuItem key={size} value={size}>
                          {size}
                        </MenuItem>
                      ))}
                    </Select>
                  </label>
                  <Pagination
                    aria-label="Template pages"
                    count={templateTotalPages}
                    page={currentTemplatePage}
                    onChange={(event, page) => setTemplatePage(page)}
                    size="small"
                  />
                </div>
              )}
              {templates.length > 0 && filteredTemplates.length === 0 && (
                <div className="portal-template-empty">
                  <p>No templates match your search or filters.</p>
                  {debouncedTemplateSearch ? (
                    <button
                      className="portal-secondary-button"
                      onClick={() => {
                        setTemplateSearch('');
                        setTemplatePage(1);
                      }}
                    >
                      Clear search
                    </button>
                  ) : (
                    <button
                      className="portal-secondary-button"
                      onClick={() => {
                        setFavoriteTemplatesOnly(false);
                        setTemplatePage(1);
                      }}
                    >
                      Show all templates
                    </button>
                  )}
                </div>
              )}
              {templates.length === 0 && (
                <div className="portal-template-empty">
                  <p>No templates yet. Create a template to reuse a care plan.</p>
                </div>
              )}
              <p className="portal-info-banner">
                <ShieldCheck size={16} /> Templates never include patient identity or report
                results. Review every field before saving a consultation.
              </p>
            </>
          )}
        </div>
        <footer className="portal-footer">
          <span>
            <ShieldCheck size={14} /> Patient information is protected
          </span>
          <span>{portalBranding}</span>
        </footer>
      </main>
      {report && (
        <div
          className="portal-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setReport(null);
          }}
        >
          <section
            className="portal-report-modal portal-document-viewer"
            role="dialog"
            aria-modal="true"
            aria-labelledby="report-title"
          >
            <div className="portal-drawer-head">
              <div>
                <p className="portal-kicker">
                  {report.department} · {report.recordCount ?? 0} RECORDS
                  {' · '}
                  {report.reportCount ?? 0} FINALIZED REPORTS
                </p>
                <h2 id="report-title">{report.name}</h2>
              </div>
              <button
                className="portal-icon-button"
                type="button"
                onClick={() => setReport(null)}
                aria-label="Close report"
              >
                <X size={18} />
              </button>
            </div>
            <article className="portal-document-page" aria-label={`${report.name} A4 preview`}>
              <header className="portal-document-page-brand">
                <strong>CAREFLOW</strong>
                <span>{report.department}</span>
              </header>
              <div className="portal-document-page-heading">
                <p className="portal-kicker">CLINICAL DOCUMENT</p>
                <h3>{report.name}</h3>
                <p>{report.date}</p>
              </div>
              <div className="portal-document-patient">
                <div>
                  <small>PATIENT</small>
                  <strong>{report.patient?.name ?? 'Priya Sharma'}</strong>
                </div>
                <div>
                  <small>PATIENT ID</small>
                  <strong>{report.patient?.id ?? 'UID-2025-0012'}</strong>
                </div>
                <div>
                  <small>AGE / GENDER</small>
                  <strong>
                    {report.patient
                      ? `${report.patient.age} years · ${report.patient.gender}`
                      : '—'}
                  </strong>
                </div>
                {report.size && (
                  <div>
                    <small>FILE SIZE</small>
                    <strong>{report.size}</strong>
                  </div>
                )}
              </div>
              {report.crossDoctor && (
                <p className="portal-document-ordered-by">
                  Ordered by {report.orderingDoctorName || 'Unknown/external referral'} · read-only
                </p>
              )}
              <section className="portal-document-page-result">
                <h4>Result / Instructions</h4>
                <p>{report.resultPermissionGranted
                  ? report.result || 'No result details available.'
                  : 'Result details are unavailable because your account is missing the LAB_RESULT_VIEW permission.'}</p>
              </section>
              <footer className="portal-document-page-footer">
                <span>{report.status ?? 'Released for clinician review'}</span>
                <span>Generated from the Careflow clinical record</span>
              </footer>
            </article>
            <button className="portal-primary-button" type="button" onClick={() => setReport(null)}>
              Done
            </button>
          </section>
        </div>
      )}
      {templateOpen && (
        <TemplateDialog
          initialTemplate={templateEditing}
          onClose={() => {
            setTemplateOpen(false);
            setTemplateEditing(null);
          }}
          onSave={async (item) => {
            const isAuthenticated = Boolean(getSessionManager('DOCTOR').getAuth()?.accessToken);
            const saved = isAuthenticated
              ? templateEditing
                ? await updateDoctorCareTemplate(templateEditing.id, item)
                : await createDoctorCareTemplate(item)
              : {
                  ...templateEditing,
                  ...item,
                  id: templateEditing?.id || `TPL-${templates.length + 1}`,
                  name: item.templateName,
                  categoryCode: item.category,
                  category:
                    item.category === 'OTHER'
                      ? item.customCategoryName
                      : {
                          GENERAL_OPD: 'General OPD',
                          GENERAL_MEDICINE: 'General Medicine',
                          CHRONIC_CARE: 'Chronic Care',
                          PEDIATRICS: 'Pediatrics',
                          ENT: 'ENT',
                          DERMATOLOGY: 'Dermatology',
                          OPHTHALMOLOGY: 'Ophthalmology',
                          ORTHOPEDICS: 'Orthopedics',
                          OBSTETRICS_GYNECOLOGY: 'Obstetrics & Gynecology',
                          CARDIOLOGY: 'Cardiology',
                          PULMONOLOGY: 'Pulmonology',
                          POST_OP_DISCHARGE: 'Post-Op / Discharge',
                          PREVENTIVE_HEALTH: 'Preventive Health',
                        }[item.category],
                  description: item.instructions,
                  favorite: templateEditing?.favorite ?? false,
                  version: templateEditing?.version || 'v1.0',
                };
            setTemplates((all) =>
              templateEditing
                ? all.map((template) => (template.id === templateEditing.id ? saved : template))
                : [...all, saved]
            );
            notify(templateEditing ? 'Template updated' : 'Template created');
          }}
        />
      )}
      {templateDetails && !templateToDelete && (
        <TemplateDetailsDialog
          template={templateDetails}
          onClose={() => setTemplateDetails(null)}
          onDelete={() => requestTemplateDelete(templateDetails)}
          onEdit={() => openTemplateEditor(templateDetails)}
        />
      )}
      {templateToDelete && (
        <TemplateDeleteDialog
          template={templateToDelete}
          error={templateDeleteError}
          deleting={templateDeleting}
          onCancel={() => {
            if (templateDeleting) return;
            setTemplateToDelete(null);
            setTemplateDeleteError('');
          }}
          onConfirm={confirmDeleteTemplate}
        />
      )}
      {toast && (
        <div className="portal-toast" role="status">
          <Check size={16} />
          {toast}
        </div>
      )}
    </div>
  );
}
function AppointmentTable({
  appointments,
  patientById,
  onSelect,
  onStartConsultation,
  startingAppointmentId,
  recentAppointmentId: recentId,
  onResetFilters,
  compact = false,
}) {
  return (
    <div className="portal-table-wrap">
      <table className="portal-table">
        <thead>
          <tr>
            <th>Time</th>
            <th>Appointment ID</th>
            <th>Patient</th>
            <th>Patient ID</th>
            <th>Mobile</th>
            {!compact && <th>Type</th>}
            <th>Status</th>
            {onStartConsultation && <th className="portal-appointment-action">Action</th>}
          </tr>
        </thead>
        <tbody>
          {appointments.map((item) => {
            const current = patientById(item.patientId, item) || {
              id: item.patientMrn || item.patientId,
              name: item.patientName || 'Assigned patient',
              age: item.patientAge ?? '—',
              gender: item.patientGender || '—',
              department: item.department || '—',
              phone: '',
            };
            return (
              <tr
                key={item.id}
                className={item.id === recentId ? 'portal-recent-appointment' : ''}
              >
                <td>{item.time}</td>
                <td>
                  {item.appointmentNumber || '—'}
                  {item.id === recentId && <span className="portal-recent-badge">Recent</span>}
                </td>
                <td>
                  <button className="portal-patient-link" onClick={() => onSelect(current)}>
                    <b>{current.name}</b>
                    <small>
                      {current.age} years · {current.gender}
                    </small>
                  </button>
                </td>
                <td>
                  {current.displayId || current.id || item.patientMrn || item.patientId || '—'}
                </td>
                <td>{current.phone || item.patientPhone || '—'}</td>
                {!compact && (
                  <td>
                    <span
                      className={`portal-appointment-type ${item.type === 'Follow-up' ? 'follow-up' : 'consultation'}`}
                    >
                      {item.type}
                    </span>
                  </td>
                )}
                <td>
                  <Status>{item.status}</Status>
                </td>
                {onStartConsultation && (
                  <td className="portal-appointment-action">
                    {!['COMPLETED', 'CANCELLED'].includes(item.rawStatus) && (
                        <button
                          className="portal-row-button"
                          onClick={() => onStartConsultation(current, item.type, item)}
                          disabled={startingAppointmentId === item.appointmentId}
                          aria-label={`${item.rawStatus === 'IN_CONSULTATION' ? 'Resume' : 'Start'} consultation for ${current.name}`}
                        >
                          <Stethoscope size={14} />
                          {startingAppointmentId === item.appointmentId
                            ? 'Starting…'
                            : item.rawStatus === 'IN_CONSULTATION'
                              ? 'Resume consultation'
                              : 'Start consultation'}
                        </button>
                      )}
                  </td>
                )}
              </tr>
            );
          })}
        </tbody>
      </table>
      {appointments.length === 0 && (
        <div className="portal-empty">
          <span>No appointments match your filters.</span>
          {onResetFilters && (
            <button type="button" className="portal-reset-filters" onClick={onResetFilters}>
              Reset filters
            </button>
          )}
        </div>
      )}
    </div>
  );
}
function paginateItems(items, requestedPage, pageSize = 7) {
  const pageCount = Math.max(1, Math.ceil(items.length / pageSize));
  const page = Math.min(requestedPage, pageCount);
  const firstItemIndex = (page - 1) * pageSize;
  return {
    items: items.slice(firstItemIndex, firstItemIndex + pageSize),
    page,
    pageCount,
    rangeStart: items.length ? firstItemIndex + 1 : 0,
    rangeEnd: Math.min(firstItemIndex + pageSize, items.length),
    total: items.length,
  };
}
function serverPagination(data, requestedPage) {
  if (!data) {
    return {
      items: [],
      page: requestedPage,
      pageCount: 1,
      rangeStart: 0,
      rangeEnd: 0,
      total: 0,
    };
  }
  const total = data.totalElements ?? data.content.length;
  const pageCount = Math.max(1, data.totalPages ?? 0);
  const page = Math.min(requestedPage, pageCount);
  const firstItemIndex = total ? (data.page ?? page - 1) * data.size : 0;
  return {
    items: data.content,
    page,
    pageCount,
    rangeStart: total ? firstItemIndex + 1 : 0,
    rangeEnd: Math.min(firstItemIndex + data.content.length, total),
    total,
  };
}
function ListPagination({ pagination, itemLabel, ariaLabel, onChange }) {
  if (!pagination.total) return null;
  return (
    <div className="portal-list-pagination">
      <span aria-live="polite">
        Showing {pagination.rangeStart}–{pagination.rangeEnd} of {pagination.total} {itemLabel} ·
        Page {pagination.page} of {pagination.pageCount}
      </span>
      <Pagination
        aria-label={ariaLabel}
        count={pagination.pageCount}
        page={pagination.page}
        onChange={(event, page) => onChange(page)}
        size="small"
      />
    </div>
  );
}
function formatConsultationFee(amount, currencyCode = 'INR') {
  if (amount == null) return '—';
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: currencyCode,
  }).format(Number(amount));
}
function PatientTable({ patients, onSelect }) {
  return (
    <div className="portal-table-wrap">
      <table className="portal-table">
        <thead>
          <tr>
            <th>#</th>
            <th>Patient name</th>
            <th>Age / gender</th>
            <th>Mobile</th>
            <th>Department</th>
            <th>Last visit</th>
            <th>Status</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {patients.map((item, index) => (
            <tr key={item.id}>
              <td>{index + 1}</td>
              <td>
                <button className="portal-patient-link" onClick={() => onSelect(item)}>
                  <b>{item.name}</b>
                  <small>{item.displayId || item.id}</small>
                </button>
              </td>
              <td>
                {item.age} / {item.gender}
              </td>
              <td>{item.phone}</td>
              <td>{item.department}</td>
              <td>{item.lastVisit}</td>
              <td>
                <Status>{item.status}</Status>
              </td>
              <td>
                <button className="portal-row-button" onClick={() => onSelect(item)}>
                  View
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {patients.length === 0 && <div className="portal-empty">No patients match your search.</div>}
    </div>
  );
}
function TemplateDetailsDialog({ template, onClose, onDelete, onEdit }) {
  const durationUnitLabels = { DAYS: 'Days', WEEKS: 'Weeks', MONTHS: 'Months' };
  const medicines = [...(template.medicines || [])].sort(
    (left, right) => (left.sortOrder ?? 0) - (right.sortOrder ?? 0)
  );
  const category =
    template.categoryCode === 'OTHER'
      ? template.customCategoryName || template.category
      : template.category;

  return (
    <div
      className="portal-overlay"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section
        className="portal-report-modal portal-template-details"
        role="dialog"
        aria-modal="true"
        aria-labelledby="template-details-title"
      >
        <div className="portal-drawer-head">
          <div>
            <p className="portal-kicker">DOCTOR-PRIVATE</p>
            <h2 id="template-details-title">{template.name}</h2>
          </div>
          <button
            type="button"
            className="portal-icon-button"
            onClick={onClose}
            aria-label="Close template details"
          >
            <X size={18} />
          </button>
        </div>
        <div className="portal-template-details-meta">
          <span>{category}</span>
          <span>{template.version || 'v1.0'}</span>
        </div>
        <section className="portal-template-details-section">
          <h3>Instructions</h3>
          <p>{template.instructions || template.description || 'No instructions provided.'}</p>
        </section>
        <section className="portal-template-details-section" aria-label="Template medicines">
          <h3>
            Medicines <span>{medicines.length}</span>
          </h3>
          {medicines.length ? (
            <div className="portal-template-details-medicines">
              {medicines.map((medicine, index) => (
                <article
                  className="portal-template-details-medicine"
                  key={medicine.id || `${medicine.medicineName}-${index}`}
                >
                  <strong>{medicine.medicineName}</strong>
                  <dl>
                    <div>
                      <dt>Dose</dt>
                      <dd>{medicine.dose || '—'}</dd>
                    </div>
                    <div>
                      <dt>Frequency</dt>
                      <dd>{medicine.frequency || '—'}</dd>
                    </div>
                    <div>
                      <dt>Duration</dt>
                      <dd>
                        {medicine.durationValue
                          ? `${medicine.durationValue} ${durationUnitLabels[medicine.durationUnit] || medicine.durationUnit}`
                          : '—'}
                      </dd>
                    </div>
                    <div>
                      <dt>Qty</dt>
                      <dd>{medicine.quantity || '—'}</dd>
                    </div>
                    <div>
                      <dt>Food timing</dt>
                      <dd>{medicine.foodTiming || '—'}</dd>
                    </div>
                  </dl>
                </article>
              ))}
            </div>
          ) : (
            <p className="portal-template-details-empty">
              No medicines are attached to this template.
            </p>
          )}
        </section>
        <footer className="portal-template-details-actions">
          <button className="portal-secondary-button" type="button" onClick={onEdit}>
            <Pencil size={14} /> Edit
          </button>
          <button
            className="portal-secondary-button portal-template-delete-button"
            type="button"
            onClick={onDelete}
          >
            <Trash2 size={14} /> Delete template
          </button>
        </footer>
      </section>
    </div>
  );
}

function TemplateDeleteDialog({ template, error, deleting, onCancel, onConfirm }) {
  return (
    <div
      className="portal-overlay"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !deleting) onCancel();
      }}
    >
      <section
        className="portal-report-modal portal-template-delete-confirmation"
        role="alertdialog"
        aria-modal="true"
        aria-labelledby="template-delete-title"
        aria-describedby="template-delete-message"
      >
        <div className="portal-drawer-head">
          <div>
            <p className="portal-kicker">DOCTOR-PRIVATE</p>
            <h2 id="template-delete-title">Delete care template?</h2>
          </div>
        </div>
        <p className="portal-template-delete-message" id="template-delete-message">
          Delete &quot;{template.name}&quot;? This cannot be undone.
        </p>
        {error && (
          <p className="portal-template-error" role="alert">
            {error}
          </p>
        )}
        <footer className="portal-template-delete-actions">
          <button
            className="portal-secondary-button"
            type="button"
            disabled={deleting}
            onClick={onCancel}
          >
            Cancel
          </button>
          <button
            className="portal-template-delete-confirm-button"
            type="button"
            disabled={deleting}
            onClick={onConfirm}
          >
            {deleting ? 'Deleting…' : 'Delete'}
          </button>
        </footer>
      </section>
    </div>
  );
}

function TemplateDialog({ initialTemplate = null, onClose, onSave }) {
  const [templateName, setTemplateName] = useState(initialTemplate?.name || '');
  const [category, setCategory] = useState(initialTemplate?.categoryCode || 'GENERAL_OPD');
  const [customCategoryName, setCustomCategoryName] = useState(
    initialTemplate?.customCategoryName || ''
  );
  const [instructions, setInstructions] = useState(
    initialTemplate?.instructions || initialTemplate?.description || ''
  );
  const [medicines, setMedicines] = useState(() =>
    (initialTemplate?.medicines || []).map((medicine) => ({
      ...medicine,
      durationValue: medicine.durationValue == null ? '' : String(medicine.durationValue),
      quantity: medicine.quantity == null ? '' : String(medicine.quantity),
    }))
  );
  const [medicineDraft, setMedicineDraft] = useState({
    medicineName: '',
    dose: '',
    frequency: '',
    durationValue: '',
    durationUnit: 'DAYS',
    foodTiming: '',
    quantity: '',
  });
  const [editingMedicineId, setEditingMedicineId] = useState(null);
  const [medicineFormError, setMedicineFormError] = useState('');
  const [customCategoryError, setCustomCategoryError] = useState('');
  const [saveError, setSaveError] = useState('');
  const [saving, setSaving] = useState(false);
  const close = () => {
    setTemplateName('');
    setCategory('GENERAL_OPD');
    setCustomCategoryName('');
    setInstructions('');
    setMedicines([]);
    resetMedicineDraft();
    setMedicineFormError('');
    setCustomCategoryError('');
    setSaveError('');
    onClose();
  };
  const resetMedicineDraft = () => {
    setMedicineDraft({
      medicineName: '',
      dose: '',
      frequency: '',
      durationValue: '',
      durationUnit: 'DAYS',
      foodTiming: '',
      quantity: '',
    });
    setEditingMedicineId(null);
  };
  const updateMedicineDraft = (field, value) => {
    setMedicineDraft((current) => ({ ...current, [field]: value }));
    setMedicineFormError('');
  };
  const addMedicine = () => {
    const medicineName = medicineDraft.medicineName.trim();
    const durationValue =
      medicineDraft.durationValue === '' ? null : Number(medicineDraft.durationValue);
    if (!medicineName) {
      setMedicineFormError('Medicine name is required.');
      return;
    }
    if (durationValue !== null && (!Number.isInteger(durationValue) || durationValue < 1)) {
      setMedicineFormError('Duration must be a positive whole number.');
      return;
    }
    const quantity = medicineDraft.quantity === '' ? null : Number(medicineDraft.quantity);
    if (quantity !== null && (!Number.isFinite(quantity) || quantity <= 0)) {
      setMedicineFormError('Quantity must be a positive number.');
      return;
    }
    const nextMedicine = {
      ...medicineDraft,
      id: editingMedicineId || crypto.randomUUID(),
      medicineName,
      dose: medicineDraft.dose.trim(),
      frequency: medicineDraft.frequency.trim(),
      durationValue: durationValue ?? '',
      durationUnit: durationValue === null ? '' : medicineDraft.durationUnit,
      quantity: quantity === null ? '' : String(quantity),
    };
    const updated = editingMedicineId
      ? medicines.map((medicine) => (medicine.id === editingMedicineId ? nextMedicine : medicine))
      : [...medicines, nextMedicine];
    setMedicines(updated.map((medicine, sortOrder) => ({ ...medicine, sortOrder })));
    resetMedicineDraft();
    setMedicineFormError('');
  };
  const moveMedicine = (medicineId, offset) => {
    setMedicines((current) => {
      const index = current.findIndex((medicine) => medicine.id === medicineId);
      const target = index + offset;
      if (index < 0 || target < 0 || target >= current.length) return current;
      const reordered = [...current];
      [reordered[index], reordered[target]] = [reordered[target], reordered[index]];
      return reordered.map((medicine, sortOrder) => ({ ...medicine, sortOrder }));
    });
  };
  const editMedicine = (medicine) => {
    setMedicineDraft({
      medicineName: medicine.medicineName,
      dose: medicine.dose,
      frequency: medicine.frequency,
      durationValue: medicine.durationValue === '' ? '' : String(medicine.durationValue),
      durationUnit: medicine.durationUnit || 'DAYS',
      foodTiming: medicine.foodTiming,
      quantity: medicine.quantity == null ? '' : String(medicine.quantity),
    });
    setEditingMedicineId(medicine.id);
    setMedicineFormError('');
  };
  const removeMedicine = (medicineId) => {
    setMedicines((current) =>
      current
        .filter((medicine) => medicine.id !== medicineId)
        .map((medicine, sortOrder) => ({ ...medicine, sortOrder }))
    );
    if (editingMedicineId === medicineId) resetMedicineDraft();
  };
  return (
    <div
      className="portal-overlay"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) close();
      }}
    >
      <form
        className="portal-report-modal portal-template-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="template-title"
        onSubmit={async (event) => {
          event.preventDefault();
          const trimmedCategoryName = customCategoryName.trim();
          if (category === 'OTHER' && !trimmedCategoryName) {
            setCustomCategoryError('Custom category name is required');
            return;
          }
          setCustomCategoryError('');
          setSaveError('');
          setSaving(true);
          try {
            await onSave({
              templateName: templateName.trim(),
              category,
              customCategoryName: category === 'OTHER' ? trimmedCategoryName : null,
              instructions: instructions.trim(),
              medicines: medicines.map((medicine, sortOrder) => ({
                ...medicine,
                medicineName: medicine.medicineName.trim(),
                dose: medicine.dose.trim(),
                frequency: medicine.frequency.trim(),
                sortOrder,
              })),
            });
            close();
          } catch (failure) {
            setCustomCategoryError(failure.fieldErrors?.customCategoryName || '');
            if (!failure.fieldErrors?.customCategoryName) {
              setSaveError(failure.message || 'Care template could not be saved.');
            }
          } finally {
            setSaving(false);
          }
        }}
      >
        <div className="portal-drawer-head">
          <div>
            <p className="portal-kicker">DOCTOR-PRIVATE</p>
            <h2 id="template-title">
              {initialTemplate ? 'Edit care template' : 'Create care template'}
            </h2>
          </div>
          <button
            type="button"
            className="portal-icon-button"
            onClick={close}
            aria-label="Close template form"
          >
            <X size={18} />
          </button>
        </div>
        <div className="portal-template-modal-body">
          <section className="portal-template-fields" aria-label="Template details">
            <label>
              Template name
              <input
                required
                value={templateName}
                onChange={(event) => setTemplateName(event.target.value)}
                placeholder="e.g. Seasonal allergy"
              />
            </label>
            <label>
              Category
              <select
                value={category}
                onChange={(event) => {
                  const nextCategory = event.target.value;
                  setCategory(nextCategory);
                  if (nextCategory !== 'OTHER') {
                    setCustomCategoryName('');
                    setCustomCategoryError('');
                  }
                }}
              >
                <option value="GENERAL_OPD">General OPD</option>
                <option value="GENERAL_MEDICINE">General Medicine</option>
                <option value="CHRONIC_CARE">Chronic Care</option>
                <option value="PEDIATRICS">Pediatrics</option>
                <option value="ENT">ENT</option>
                <option value="DERMATOLOGY">Dermatology</option>
                <option value="OPHTHALMOLOGY">Ophthalmology</option>
                <option value="ORTHOPEDICS">Orthopedics</option>
                <option value="OBSTETRICS_GYNECOLOGY">Obstetrics &amp; Gynecology</option>
                <option value="CARDIOLOGY">Cardiology</option>
                <option value="PULMONOLOGY">Pulmonology</option>
                <option value="POST_OP_DISCHARGE">Post-Op / Discharge</option>
                <option value="PREVENTIVE_HEALTH">Preventive Health</option>
                <option value="OTHER">Other / Custom</option>
              </select>
            </label>
            {category === 'OTHER' && (
              <label className="portal-template-custom-category">
                Custom category
                <input
                  aria-label="Custom category"
                  aria-describedby="custom-category-hint"
                  aria-invalid={Boolean(customCategoryError)}
                  aria-required="true"
                  maxLength={60}
                  value={customCategoryName}
                  onChange={(event) => {
                    setCustomCategoryName(event.target.value);
                    if (event.target.value.trim()) setCustomCategoryError('');
                  }}
                />
                <span
                  id="custom-category-hint"
                  className={
                    customCategoryError
                      ? 'portal-template-field-error'
                      : 'portal-template-field-hint'
                  }
                  role={customCategoryError ? 'alert' : undefined}
                >
                  {customCategoryError || 'Maximum 60 characters'}
                </span>
              </label>
            )}
            <label className="portal-template-instructions">
              Instructions
              <textarea
                required
                value={instructions}
                onChange={(event) => setInstructions(event.target.value)}
                placeholder="Add reusable advice or clinical notes"
              />
            </label>
          </section>
          <section className="portal-template-medicines" aria-labelledby="template-medicines-title">
            <div className="portal-template-medicine-editor">
              <div className="portal-template-med-top-grid">
                {/* Row 1: Full-width Medicine name */}
                <label className="portal-template-medicine-name portal-template-span-full">
                  Medicine name
                  <input
                    list="template-medicine-suggestions"
                    value={medicineDraft.medicineName}
                    onChange={(event) => updateMedicineDraft('medicineName', event.target.value)}
                    maxLength={160}
                    placeholder="Type medicine name"
                  />
                  <datalist id="template-medicine-suggestions">
                    {medicineSuggestions.map((name) => (
                      <option key={name} value={name} />
                    ))}
                  </datalist>
                </label>

                {/* Row 2, Col 1: Dose + presets */}
                <div className="portal-template-dose-freq-col">
                  <div className="portal-template-medicine-duration portal-template-duration-inputs">
                    <label className="portal-template-medicine-dose">
                      Dose
                      <input
                        value={medicineDraft.dose}
                        onChange={(event) => updateMedicineDraft('dose', event.target.value)}
                        maxLength={64}
                        placeholder="e.g. 1 tablet"
                      />
                    </label>
                  </div>
                  <div
                    className="portal-template-medicine-presets portal-template-dose-presets"
                    aria-label="Dose suggestions"
                  >
                    {doses.map((dose) => (
                      <button
                        type="button"
                        key={dose}
                        className={medicineDraft.dose === dose ? 'is-selected' : ''}
                        aria-pressed={medicineDraft.dose === dose}
                        onClick={() => updateMedicineDraft('dose', dose)}
                      >
                        {dose}
                      </button>
                    ))}
                  </div>
                </div>

                {/* Row 2, Col 2: Frequency + presets */}
                <div className="portal-template-dose-freq-col">
                  <div className="portal-template-medicine-duration portal-template-duration-inputs">
                    <label>
                      Frequency
                      <input
                        value={medicineDraft.frequency}
                        onChange={(event) => updateMedicineDraft('frequency', event.target.value)}
                        maxLength={64}
                        placeholder="e.g. 1-0-0"
                      />
                    </label>
                  </div>
                  <div
                    className="portal-template-medicine-presets portal-template-frequency-presets"
                    aria-label="Frequency suggestions"
                  >
                    {frequencies.map((frequency) => (
                      <button
                        type="button"
                        key={frequency}
                        className={medicineDraft.frequency === frequency ? 'is-selected' : ''}
                        aria-pressed={medicineDraft.frequency === frequency}
                        onClick={() => updateMedicineDraft('frequency', frequency)}
                      >
                        {frequency}
                      </button>
                    ))}
                  </div>
                </div>
              </div>

              <div className="portal-template-medicine-duration portal-template-duration-inputs">
                <div className="portal-template-duration-row">
                  <label className="portal-template-medicine-quantity">
                    Duration
                    <input
                      type="number"
                      min="1"
                      max="999"
                      step="1"
                      value={medicineDraft.durationValue}
                      onChange={(event) => updateMedicineDraft('durationValue', event.target.value)}
                      placeholder="Optional"
                    />
                  </label>

                  <label>
                    Unit
                    <select
                      value={medicineDraft.durationUnit}
                      onChange={(event) => updateMedicineDraft('durationUnit', event.target.value)}
                    >
                      <option value="DAYS">Days</option>
                      <option value="WEEKS">Weeks</option>
                      <option value="MONTHS">Months</option>
                    </select>
                  </label>
                  <label>
                    Qty
                    <input
                      type="number"
                      min="0.001"
                      max="999999999.999"
                      step="0.001"
                      value={medicineDraft.quantity}
                      onChange={(event) => updateMedicineDraft('quantity', event.target.value)}
                      placeholder="Optional"
                    />
                  </label>
                </div>

                <div
                  className="portal-template-medicine-presets portal-template-duration-presets"
                  aria-label="Duration suggestions"
                >
                  {durations.map((duration) => (
                    <button
                      type="button"
                      key={duration.label}
                      className={
                        medicineDraft.durationValue === duration.duration &&
                        medicineDraft.durationUnit === duration.unit.toUpperCase()
                          ? 'is-selected'
                          : ''
                      }
                      aria-pressed={
                        medicineDraft.durationValue === duration.duration &&
                        medicineDraft.durationUnit === duration.unit.toUpperCase()
                      }
                      onClick={() => {
                        updateMedicineDraft('durationValue', duration.duration);
                        updateMedicineDraft('durationUnit', duration.unit.toUpperCase());
                      }}
                    >
                      {duration.label}
                    </button>
                  ))}
                </div>
              </div>

              <label className="portal-template-medicine-food">
                Food timing
                <select
                  value={medicineDraft.foodTiming}
                  onChange={(event) => updateMedicineDraft('foodTiming', event.target.value)}
                >
                  <option value="">Optional</option>
                  {foodTimings.map((timing) => (
                    <option key={timing}>{timing}</option>
                  ))}
                </select>
              </label>
            </div>
            {medicineFormError && (
              <p className="portal-template-field-error" role="alert">
                {medicineFormError}
              </p>
            )}
            <button
              className="portal-secondary-button portal-template-add-medicine"
              type="button"
              onClick={addMedicine}
            >
              <Plus size={14} />{' '}
              {editingMedicineId ? 'Update template medicine' : 'Add medicine to template'}
            </button>
            <div className="portal-template-medicine-list" aria-live="polite">
              {medicines.map((medicine, index) => (
                <article className="portal-template-medicine-row" key={medicine.id}>
                  <div>
                    <strong>{medicine.medicineName}</strong>
                    <div className="portal-template-medicine-chips">
                      {[
                        medicine.dose,
                        medicine.frequency,
                        medicine.durationValue &&
                          `${medicine.durationValue} ${medicine.durationUnit.toLowerCase()}`,
                        medicine.quantity && `Qty ${medicine.quantity}`,
                        medicine.foodTiming,
                      ]
                        .filter(Boolean)
                        .map((summary) => (
                          <span key={summary}>{summary}</span>
                        ))}
                    </div>
                  </div>
                  <div className="portal-template-medicine-controls">
                    <button
                      type="button"
                      aria-label={`Move ${medicine.medicineName} up`}
                      disabled={index === 0}
                      onClick={() => moveMedicine(medicine.id, -1)}
                    >
                      <ChevronUp size={15} />
                    </button>
                    <button
                      type="button"
                      aria-label={`Move ${medicine.medicineName} down`}
                      disabled={index === medicines.length - 1}
                      onClick={() => moveMedicine(medicine.id, 1)}
                    >
                      <ChevronDown size={15} />
                    </button>
                    <button
                      type="button"
                      aria-label={`Edit ${medicine.medicineName}`}
                      onClick={() => editMedicine(medicine)}
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      aria-label={`Remove ${medicine.medicineName}`}
                      onClick={() => removeMedicine(medicine.id)}
                    >
                      Remove
                    </button>
                  </div>
                </article>
              ))}
              {!medicines.length && (
                <p className="portal-template-medicine-empty">
                  No medicines added. You can save this as an advice-only template.
                </p>
              )}
            </div>
          </section>
        </div>
        <footer className="portal-template-modal-footer">
          {saveError && (
            <p className="portal-template-error" role="alert">
              {saveError}
            </p>
          )}
          <div className="portal-template-modal-actions">
            <span className="portal-template-medicine-count">Medicines ({medicines.length})</span>
            <button className="portal-secondary-button" type="button" onClick={close}>
              Cancel
            </button>
            <button className="portal-primary-button" type="submit" disabled={saving}>
              {saving ? 'Saving…' : 'Save template'}
            </button>
          </div>
        </footer>
      </form>
    </div>
  );
}
