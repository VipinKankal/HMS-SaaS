'use client'

import './doctor-portal.css'

import { useLocation, useNavigate } from 'react-router-dom'
import { useMemo, useState, useEffect, useCallback } from 'react'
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
  Activity,
  FileText,
  HeartPulse,
  ShieldCheck,
  Stethoscope,
  CalendarDays,
  ChevronRight,
  FlaskConical,
  ArrowUpRight,
  ClipboardList,
  MoreHorizontal,
  LayoutDashboard,
} from 'lucide-react'

import PatientProfile from './patient-profile'
import ConsultationWorkspace from './consultation-workspace'
import { getSessionManager } from '../../../services/sessionManager'
import {
  fetchDoctorAppointments,
  startDoctorConsultation,
} from '../services/doctorAppointmentApi'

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
]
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
]
const initialReports = [
  {
    date: '26 Apr 2025',
    name: 'Complete Blood Count (CBC)',
    department: 'Pathology',
    result: 'WBC 7,800 /µL',
    status: 'Completed',
  },
  {
    date: '22 Apr 2025',
    name: 'Chest X-Ray',
    department: 'Radiology',
    result: 'No acute findings',
    status: 'Completed',
  },
  {
    date: '18 Apr 2025',
    name: 'Lipid Profile',
    department: 'Pathology',
    result: 'Cholesterol 168 mg/dL',
    status: 'Completed',
  },
  {
    date: '12 Apr 2025',
    name: 'Thyroid Profile',
    department: 'Pathology',
    result: 'Awaiting validation',
    status: 'Pending',
  },
  {
    date: '08 Apr 2025',
    name: 'MRI Brain',
    department: 'Radiology',
    result: 'Normal',
    status: 'Completed',
  },
]
const initialTemplates = [
  {
    id: 'TPL-01',
    name: 'Fever & URI',
    category: 'General Medicine',
    description: 'Supportive care, hydration and review in 3 days.',
    favorite: true,
    version: 'v1.2',
  },
  {
    id: 'TPL-02',
    name: 'Diabetes follow-up',
    category: 'Chronic Care',
    description: 'Review glucose log and continue current plan.',
    favorite: true,
    version: 'v1.0',
  },
  {
    id: 'TPL-03',
    name: 'Routine examination',
    category: 'General OPD',
    description: 'Stable examination with preventive advice.',
    favorite: false,
    version: 'v1.1',
  },
]
const navigation = [
  { name: 'Dashboard', icon: LayoutDashboard },
  { name: 'Appointments', icon: CalendarDays },
  { name: 'My Patients', icon: Users },
  { name: 'Consultations', icon: Stethoscope },
  { name: 'Patient History', icon: ClipboardList },
  { name: 'Lab & Radiology', icon: FlaskConical },
  { name: 'My Templates', icon: FileText },
]
const doctorSectionPaths = {
  Dashboard: 'dashboard',
  Appointments: 'appointments',
  'My Patients': 'patients',
  Consultations: 'consultations',
  'Patient History': 'patient-history',
  'Lab & Radiology': 'lab-radiology',
  'My Templates': 'templates',
}
function sectionFromPath(pathname) {
  const sectionPath = pathname.split('/').filter(Boolean)[1]
  return Object.entries(doctorSectionPaths).find(([, path]) => path === sectionPath)?.[0] || 'Dashboard'
}
function Status({ children }) {
  return (
    <span className={`portal-status ${children.toLowerCase().replaceAll(/[^a-z]+/g, '-')}`}>
      {children}
    </span>
  )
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
  )
}
function PageHeading({ title, subtitle, action }) {
  return (
    <div className="portal-page-heading">
      <div>
        <p className="portal-kicker">CITY CARE HOSPITAL · MAIN BRANCH</p>
        <h1>{title}</h1>
        <p>{subtitle}</p>
      </div>
      {action}
    </div>
  )
}
function isTodayInHospitalTimezone(value) {
  if (!value) return false
  const options = { timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit' }
  return new Date(value).toLocaleDateString('en-CA', options)
    === new Date().toLocaleDateString('en-CA', options)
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
  )
}
export default function DoctorPortal() {
  const location = useLocation()
  const routerNavigate = useNavigate()
  const section = sectionFromPath(location.pathname)
  const appointmentIdFromUrl = new URLSearchParams(location.search).get('appointmentId')
  const [patients, setPatients] = useState(() =>
    getSessionManager('DOCTOR').getAuth()?.accessToken ? [] : initialPatients,
  )
  const [appointments, setAppointments] = useState(() =>
    getSessionManager('DOCTOR').getAuth()?.accessToken ? [] : initialAppointments,
  )
  const [appointmentsLoading, setAppointmentsLoading] = useState(false)
  const [appointmentsError, setAppointmentsError] = useState('')
  const [reports, setReports] = useState(initialReports)
  const [templates, setTemplates] = useState(initialTemplates)
  const [search, setSearch] = useState('')
  const [filter, setFilter] = useState('All')
  const [selectedPatient, setSelectedPatient] = useState(null)
  const [consultationPatient, setConsultationPatient] = useState(null)
  const [consultationType, setConsultationType] = useState()
  const [consultationAppointment, setConsultationAppointment] = useState(null)
  const [startingAppointmentId, setStartingAppointmentId] = useState('')
  const [report, setReport] = useState(null)
  const [toast, setToast] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)
  const [orderOpen, setOrderOpen] = useState(false)
  const [templateOpen, setTemplateOpen] = useState(false)
  useEffect(() => {
    if (!getSessionManager('DOCTOR').getAuth()?.accessToken) return undefined
    let active = true
    setAppointmentsLoading(true)
    setAppointmentsError('')
    fetchDoctorAppointments()
      .then((rows) => {
        if (!active) return
        setAppointments(rows)
        const byPatient = new Map()
        rows.forEach((item) => {
          if (!byPatient.has(item.patientId)) {
            byPatient.set(item.patientId, {
              id: item.patientMrn || item.patientId,
              name: item.patientName || 'Assigned patient',
              age: item.patientAge ?? '—',
              gender: item.patientGender || '—',
              department: item.department || '—',
              phone: '',
              lastVisit: 'Assigned appointment',
              status: 'Active',
            })
          }
        })
        setPatients([...byPatient.values()])
      })
      .catch((failure) => {
        if (!active) return
        setAppointments([])
        setPatients([])
        setAppointmentsError(failure.message || 'Doctor appointments could not be loaded.')
      })
      .finally(() => {
        if (active) setAppointmentsLoading(false)
      })
    return () => {
      active = false
    }
  }, [])
  const patientById = useCallback(
    (id) => {
      const localPatient = patients.find((item) => item.id === id)
      if (localPatient) return localPatient
      const appointment = appointments.find((item) => item.patientId === id)
      if (!appointment) return patients[0]
      return {
        id: appointment.patientMrn || appointment.patientId,
        name: appointment.patientName || 'Assigned patient',
        age: appointment.patientAge ?? '—',
        gender: appointment.patientGender || '—',
        department: appointment.department || '—',
        phone: '',
      }
    },
    [appointments, patients],
  )
  useEffect(() => {
    if (section !== 'Consultations' || !appointmentIdFromUrl) return
    const appointment = appointments.find((item) => item.appointmentId === appointmentIdFromUrl)
    if (appointment) {
      setConsultationPatient(patientById(appointment.patientId))
      setConsultationType(appointment.type)
      setConsultationAppointment(appointment)
      return
    }
    setConsultationPatient(null)
    setConsultationAppointment({ id: appointmentIdFromUrl })
  }, [appointmentIdFromUrl, appointments, patientById, section])
  const notify = (message) => {
    setToast(message)
    window.setTimeout(() => setToast(''), 2400)
  }
  const filteredPatients = useMemo(
    () =>
      patients.filter((item) =>
        `${item.name} ${item.phone} ${item.id} ${item.department}`
          .toLowerCase()
          .includes(search.toLowerCase()),
      ),
    [patients, search],
  )
  const filteredAppointments = useMemo(
    () =>
      appointments.filter(
        (item) =>
          (filter === 'All' ||
            item.status === filter ||
            (filter === 'Follow-up' && item.type === 'Follow-up') ||
            (filter === 'Consultation' && item.type.includes('Consultation'))) &&
          `${patientById(item.patientId).name} ${item.reason}`
            .toLowerCase()
            .includes(search.toLowerCase()),
      ),
    [appointments, filter, patientById, search],
  )
  const filteredReports = reports.filter(
    (item) =>
      (filter === 'All' || item.department === filter) &&
      `${item.name} ${item.result}`.toLowerCase().includes(search.toLowerCase()),
  )
  const filteredTemplates = templates.filter((item) =>
    `${item.name} ${item.category}`.toLowerCase().includes(search.toLowerCase()),
  )
  const navigate = (next, appointmentId = null) => {
    const params = new URLSearchParams()
    if (next === 'Consultations' && appointmentId) params.set('appointmentId', appointmentId)
    routerNavigate({
      pathname: `/doctor/${doctorSectionPaths[next] || doctorSectionPaths.Dashboard}`,
      search: params.toString() ? `?${params.toString()}` : '',
    })
    setSearch('')
    setFilter('All')
    setMenuOpen(false)
    setConsultationPatient(null)
    setConsultationAppointment(null)
  }
  const startConsultation = async (patient, type, appointment) => {
    if (!appointment?.appointmentId) {
      notify('Choose an assigned appointment to start a consultation.')
      return
    }
    if (!getSessionManager('DOCTOR').getAuth()?.accessToken) {
      notify('Sign in to start this assigned consultation.')
      return
    }
    setStartingAppointmentId(appointment.appointmentId)
    try {
      const workspace = await startDoctorConsultation(appointment.appointmentId)
      setAppointments((current) => current.map((item) =>
        item.id === appointment.id ? { ...item, status: 'In Consultation' } : item
      ))
      navigate('Consultations', appointment.appointmentId)
      setConsultationPatient(patient)
      setConsultationType(type)
      setConsultationAppointment(workspace.appointment)
    } catch (error) {
      notify(error.message || 'The consultation could not be started.')
    } finally {
      setStartingAppointmentId('')
    }
  }
  const pageIcon = navigation.find((item) => item.name === section)?.icon ?? LayoutDashboard
  const PageIcon = pageIcon
  if (section === 'Consultations')
    return (
      <div className="doctor-portal">
        <aside className={`portal-sidebar ${menuOpen ? 'open' : ''}`}>
          <button className="portal-brand" onClick={() => navigate('Dashboard')}>
            <span className="portal-brand-mark"><HeartPulse size={20} /></span>
            <span>careflow<small>CLINICAL SUITE</small></span>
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
                {name === 'Appointments' && <span className="portal-nav-count">{appointments.length}</span>}
              </button>
            ))}
          </nav>
          <p className="portal-nav-label">ACCOUNT</p>
          <div className="portal-sidebar-bottom">
            <div className="portal-user">
              <span className="portal-avatar">RM</span>
              <span><b>Dr. Rajesh Mehta</b><small>General Medicine</small></span>
              <MoreHorizontal size={18} />
            </div>
          </div>
        </aside>
        {menuOpen && (
          <button className="portal-scrim" aria-label="Close navigation" onClick={() => setMenuOpen(false)} />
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
            <div className="portal-breadcrumb">Workspace <span>/</span> <b>Consultations</b></div>
            <div className="portal-topbar-tools">
              <span className="portal-open-status"><i /> Clinic open</span>
              <button className="portal-icon-button" aria-label="Notifications"><Bell size={18} /></button>
              <span className="portal-top-date">Tue, 20 Oct 2026</span>
            </div>
          </header>
          <ConsultationWorkspace
            embedded
            patient={consultationPatient}
            visitType={consultationType}
            appointmentId={consultationAppointment?.id}
            appointment={consultationAppointment}
            onCompleted={(workspace) => {
              setConsultationAppointment(workspace.appointment)
              setAppointments((current) => current.map((item) =>
                item.id === workspace.appointment.id ? { ...item, status: 'Completed' } : item
              ))
            }}
            onNavigate={(page) => navigate(page)}
          />
        </main>
      </div>
    )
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
              {name === 'Appointments' && <span className="portal-nav-count">{appointments.length}</span>}
            </button>
          ))}
        </nav>
        <p className="portal-nav-label">ACCOUNT</p>
        <div className="portal-sidebar-bottom">
          <div className="portal-user">
            <span className="portal-avatar">RM</span>
            <span>
              <b>Dr. Rajesh Mehta</b>
              <small>General Medicine</small>
            </span>
            <MoreHorizontal size={18} />
          </div>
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
            <span className="portal-top-date">Tue, 20 Oct 2026</span>
          </div>
        </header>
        <div className="portal-content">
          {section === 'Dashboard' && (
            <>
              <PageHeading/>
              <div className="portal-stat-grid">
                {[
                  {
                    label: 'Assigned patients',
                    value: patients.length,
                    icon: Users,
                    note: 'From your assigned appointments',
                  },
                  {
                    label: 'Appointments',
                    value: appointments.length,
                    icon: CalendarDays,
                    note: 'Across 4 departments',
                  },
                  {
                    label: 'Pending consults',
                    value: appointments.filter((item) =>
                      ['Waiting', 'In Consultation'].includes(item.status),
                    ).length,
                    icon: ClipboardList,
                    note: 'Ready for review',
                  },
                  {
                    label: 'Completed today',
                    value: appointments.filter((item) =>
                      item.status === 'Completed' && isTodayInHospitalTimezone(item.scheduledStartAt),
                    ).length,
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
              <div className="portal-dashboard-grid">
                <div className="portal-main-column">
                  <Panel
                    kicker="YOUR SCHEDULE"
                    title="Today’s appointments"
                    action={
                      <button
                        className="portal-text-button"
                        onClick={() => navigate('Appointments')}
                      >
                        View all <ArrowUpRight size={14} />
                      </button>
                    }
                  >
                    <AppointmentTable
                      appointments={appointments.slice(0, 5)}
                      patientById={patientById}
                      onSelect={setSelectedPatient}
                      onStartConsultation={startConsultation}
                      startingAppointmentId={startingAppointmentId}
                      compact
                    />
                  </Panel>
                </div>
                <div className="portal-side-column">
                  <Panel kicker="LIVE UPDATES" title="Patient queue">
                    <div className="portal-queue">
                      {appointments
                        .filter((item) =>
                          ['Waiting', 'In Consultation', 'Upcoming'].includes(item.status),
                        )
                        .slice(0, 4)
                        .map((item, index) => (
                          <button
                            className="portal-queue-row"
                            key={item.id}
                            onClick={() => setSelectedPatient(patientById(item.patientId))}
                          >
                            <b>OPD-{String(index + 12).padStart(3, '0')}</b>
                            <span>
                              <strong>{patientById(item.patientId).name}</strong>
                              <small>{patientById(item.patientId).department}</small>
                            </span>
                            <Status>
                              {item.status === 'In Consultation' ? 'In room' : item.status}
                            </Status>
                          </button>
                        ))}
                    </div>
                  </Panel>
                  <Panel kicker="COMING UP" title="Next follow-ups">
                    <div className="portal-followups">
                      {patients.slice(0, 4).map((item, index) => (
                        <button key={item.id} onClick={() => setSelectedPatient(item)}>
                          <span>
                            <b>{item.name}</b>
                            <small>
                              {index + 27} Apr 2025 · {item.department}
                            </small>
                          </span>
                          <ChevronRight size={16} />
                        </button>
                      ))}
                    </div>
                  </Panel>
               
                </div>
              </div>
            </>
          )}
          {section === 'Appointments' && (
            <>
              <PageHeading
                title="Appointments"
                subtitle="View and manage your assigned patient appointments."
              />
              {appointmentsLoading && <p role="status">Loading assigned appointments…</p>}
              {appointmentsError && <p className="portal-error" role="alert">{appointmentsError}</p>}
              
              <Panel kicker="TODAY · 27 SEP" title="Appointment list">
                <div className="portal-toolbar">
                  <div className="portal-filter-pills">
                    {['All', 'Consultation', 'Follow-up', 'Waiting', 'Completed'].map((item) => (
                      <button
                        key={item}
                        className={filter === item ? 'selected' : ''}
                        onClick={() => setFilter(item)}
                      >
                        {item}
                      </button>
                    ))}
                  </div>
                  <SearchBox
                    value={search}
                    onChange={setSearch}
                    placeholder="Search patient or reason"
                  />
                </div>
                <AppointmentTable
                  appointments={filteredAppointments}
                  patientById={patientById}
                  onSelect={setSelectedPatient}
                  onStartConsultation={startConsultation}
                  startingAppointmentId={startingAppointmentId}
                />
              </Panel>
            </>
          )}
          {section === 'My Patients' && (
            <>
              <PageHeading
                title="My Patients"
                subtitle="Your assigned patient directory and follow-up status."
              />
              <div className="portal-inline-stats">
                <span>
                  <b>{patients.length}</b> Assigned patients
                </span>
                <span>
                  <b>{patients.filter((item) => item.status === 'Review due').length}</b> Follow-up
                  due
                </span>
                <span>
                  <b>{patients.filter((item) => item.lastVisit.includes('Apr')).length}</b> New this
                  month
                </span>
              </div>
              <Panel kicker="ASSIGNED PANEL" title="Patient directory">
                <div className="portal-toolbar">
                  <div className="portal-filter-pills">
                    {['All Patients', 'Follow-up Due', 'New Patients'].map((item) => (
                      <button
                        key={item}
                        className={filter === item ? 'selected' : ''}
                        onClick={() => setFilter(item)}
                      >
                        {item}
                      </button>
                    ))}
                  </div>
                  <SearchBox
                    value={search}
                    onChange={setSearch}
                    placeholder="Name, mobile, ID or UHID"
                  />
                </div>
                <PatientTable
                  patients={filteredPatients.filter(
                    (item) =>
                      filter === 'All' ||
                      filter === 'All Patients' ||
                      (filter === 'Follow-up Due' && item.status === 'Review due') ||
                      (filter === 'New Patients' && item.lastVisit.includes('Apr')),
                  )}
                  onSelect={setSelectedPatient}
                />
              </Panel>
            </>
          )}
          {section === 'Patient History' && (
            <PatientProfile
              patient={patients[0]}
              onStartConsultation={() => navigate('Consultations')}
            />
          )}
          {section === 'Lab & Radiology' && (
            <>
              <PageHeading
                title="Lab & Radiology"
                subtitle="Review released diagnostic reports and imaging."
                action={
                  <button className="portal-primary-button" onClick={() => setOrderOpen(true)}>
                    <Plus size={16} /> Order new test
                  </button>
                }
              />
              <div className="portal-selected-patient">
                <span className="portal-patient-avatar">PS</span>
                <span>
                  <b>Priya Sharma</b>
                  <small>UID-2025-0012 · 28 years · Female</small>
                </span>
                <button
                  className="portal-secondary-button"
                  onClick={() => navigate('Patient History')}
                >
                  View patient history
                </button>
              </div>
              <Panel kicker="PATIENT RECORDS" title="Recent reports">
                <div className="portal-toolbar">
                  <div className="portal-filter-pills">
                    {['All', 'Pathology', 'Radiology'].map((item) => (
                      <button
                        key={item}
                        className={filter === item ? 'selected' : ''}
                        onClick={() => setFilter(item)}
                      >
                        {item}
                      </button>
                    ))}
                  </div>
                  <SearchBox
                    value={search}
                    onChange={setSearch}
                    placeholder="Search tests or results"
                  />
                </div>
                <div className="portal-table-wrap">
                  <table className="portal-table">
                    <thead>
                      <tr>
                        <th>Date</th>
                        <th>Test</th>
                        <th>Department</th>
                        <th>Result</th>
                        <th>Status</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredReports.map((item) => (
                        <tr key={item.name}>
                          <td>{item.date}</td>
                          <td>
                            <b>{item.name}</b>
                          </td>
                          <td>{item.department}</td>
                          <td>{item.result}</td>
                          <td>
                            <Status>{item.status}</Status>
                          </td>
                          <td>
                            <button
                              className="portal-row-button"
                              disabled={item.status !== 'Completed'}
                              onClick={() => setReport(item)}
                            >
                              <Eye size={14} /> View report
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </Panel>
            </>
          )}
          {section === 'My Templates' && (
            <>
              <PageHeading
                title="My Templates"
                subtitle="Reusable, doctor-private drafts for common care plans."
                action={
                  <button className="portal-primary-button" onClick={() => setTemplateOpen(true)}>
                    <Plus size={16} /> Create template
                  </button>
                }
              />
              <div className="portal-template-grid">
                {filteredTemplates.map((item) => (
                  <article className="portal-template-card" key={item.id}>
                    <div className="portal-template-meta">
                      <button
                        aria-label={`${item.favorite ? 'Remove' : 'Add'} ${item.name} favorite`}
                        onClick={() =>
                          setTemplates((all) =>
                            all.map((template) =>
                              template.id === item.id
                                ? { ...template, favorite: !template.favorite }
                                : template,
                            ),
                          )
                        }
                      >
                        <Star size={17} fill={item.favorite ? 'currentColor' : 'none'} />
                      </button>
                      <span>
                        {item.category} · {item.version}
                      </span>
                    </div>
                    <h2>{item.name}</h2>
                    <p>{item.description}</p>
                    <small>Reusable draft · no patient identity</small>
                    <div className="portal-template-actions">
                      <button
                        className="portal-primary-button"
                        onClick={() => navigate('Consultations')}
                      >
                        Apply to draft
                      </button>
                      <button
                        className="portal-secondary-button"
                        onClick={() => notify('Template details are ready')}
                      >
                        View details
                      </button>
                    </div>
                  </article>
                ))}
              </div>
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
          <span>Careflow demo workspace · v1.2</span>
        </footer>
      </main>
      {report && (
        <div
          className="portal-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setReport(null)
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
                <p className="portal-kicker">{report.department} REPORT</p>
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
              <section className="portal-document-page-result">
                <h4>Result / Instructions</h4>
                <p>{report.result}</p>
              </section>
              <footer className="portal-document-page-footer">
                <span>{report.status ?? 'Released for clinician review'}</span>
                <span>Generated from the Careflow clinical record</span>
              </footer>
            </article>
            <button
              className="portal-primary-button"
              type="button"
              onClick={() => setReport(null)}
            >
              Done
            </button>
          </section>
        </div>
      )}
      {orderOpen && (
        <OrderDialog
          onClose={() => setOrderOpen(false)}
          onSave={(item) => {
            setReports((all) => [
              { ...item, date: 'Today', result: 'Awaiting processing', status: 'Pending' },
              ...all,
            ])
            setOrderOpen(false)
            notify('Investigation order added to demo records')
          }}
        />
      )}
      {templateOpen && (
        <TemplateDialog
          onClose={() => setTemplateOpen(false)}
          onSave={(item) => {
            setTemplates((all) => [
              ...all,
              { ...item, id: `TPL-${all.length + 1}`, favorite: false, version: 'v1.0' },
            ])
            setTemplateOpen(false)
            notify('Template created')
          }}
        />
      )}
      {toast && (
        <div className="portal-toast" role="status">
          <Check size={16} />
          {toast}
        </div>
      )}
    </div>
  )
}
function AppointmentTable({
  appointments,
  patientById,
  onSelect,
  onStartConsultation,
  startingAppointmentId,
  compact = false,
}) {
  return (
    <div className="portal-table-wrap">
      <table className="portal-table">
        <thead>
          <tr>
            <th>Time</th>
            <th>Patient id</th>
            <th>Patient</th>
            {!compact && <th>Type</th>}
            <th>Consultation fee</th>
            <th>Status</th>
            {onStartConsultation && (
              <th className="portal-appointment-action">Action</th>
            )}
          </tr>
        </thead>
        <tbody>
          {appointments.map((item) => {
            const current = patientById(item.patientId)
            return (
              <tr key={item.id}>
                <td>{item.time}</td>
                <td>{current.id}</td>
                <td>
                  <button className="portal-patient-link" onClick={() => onSelect(current)}>
                    <b>{current.name}</b>
                    <small>{current.age} years · {current.gender}</small>
                  </button>
                </td>
                {!compact && <td>{item.type}</td>}
                <td>{formatConsultationFee(item.consultationFee, item.currency)}</td>
                <td>
                  <Status>{item.status}</Status>
                </td>
                {onStartConsultation && (
                  <td className="portal-appointment-action">
                    {!['Completed', 'Cancelled'].includes(item.status) && (
                      <button
                        className="portal-row-button"
                        onClick={() => onStartConsultation(current, item.type, item)}
                        disabled={startingAppointmentId === item.appointmentId}
                        aria-label={`Start consultation for ${current.name}`}
                      >
                        <Stethoscope size={14} />
                        {startingAppointmentId === item.appointmentId ? 'Starting…' : 'Start consultation'}
                      </button>
                    )}
                  </td>
                )}
              </tr>
            )
          })}
        </tbody>
      </table>
      {appointments.length === 0 && (
        <div className="portal-empty">No appointments match your search.</div>
      )}
    </div>
  )
}
function formatConsultationFee(amount, currencyCode = 'INR') {
  if (amount == null) return '—'
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: currencyCode,
  }).format(Number(amount))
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
                  <small>{item.id}</small>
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
  )
}
function OrderDialog({ onClose, onSave }) {
  const [name, setName] = useState('')
  const [department, setDepartment] = useState('Pathology')
  const [indication, setIndication] = useState('')
  return (
    <div
      className="portal-overlay"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <form
        className="portal-report-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="order-title"
        onSubmit={(event) => {
          event.preventDefault()
          onSave({ name, department })
        }}
      >
        <div className="portal-drawer-head">
          <div>
            <p className="portal-kicker">PATIENT: PRIYA SHARMA</p>
            <h2 id="order-title">Order investigation</h2>
          </div>
          <button
            type="button"
            className="portal-icon-button"
            onClick={onClose}
            aria-label="Close order form"
          >
            <X size={18} />
          </button>
        </div>
        <label>
          Department
          <select value={department} onChange={(event) => setDepartment(event.target.value)}>
            <option>Pathology</option>
            <option>Radiology</option>
          </select>
        </label>
        <label>
          Test / service
          <input
            required
            value={name}
            onChange={(event) => setName(event.target.value)}
            placeholder="e.g. Complete Blood Count"
          />
        </label>
        <label>
          Clinical indication
          <textarea
            required
            value={indication}
            onChange={(event) => setIndication(event.target.value)}
            placeholder="Reason for this investigation"
          />
        </label>
        <button className="portal-primary-button" type="submit">
          Add order
        </button>
      </form>
    </div>
  )
}
function TemplateDialog({ onClose, onSave }) {
  const [name, setName] = useState('')
  const [category, setCategory] = useState('General OPD')
  const [description, setDescription] = useState('')
  return (
    <div
      className="portal-overlay"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <form
        className="portal-report-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="template-title"
        onSubmit={(event) => {
          event.preventDefault()
          onSave({ name, category, description })
        }}
      >
        <div className="portal-drawer-head">
          <div>
            <p className="portal-kicker">DOCTOR-PRIVATE</p>
            <h2 id="template-title">Create care template</h2>
          </div>
          <button
            type="button"
            className="portal-icon-button"
            onClick={onClose}
            aria-label="Close template form"
          >
            <X size={18} />
          </button>
        </div>
        <label>
          Template name
          <input
            required
            value={name}
            onChange={(event) => setName(event.target.value)}
            placeholder="e.g. Seasonal allergy"
          />
        </label>
        <label>
          Category
          <select value={category} onChange={(event) => setCategory(event.target.value)}>
            <option>General OPD</option>
            <option>Follow-up</option>
            <option>Chronic Care</option>
            <option>Orthopedics</option>
          </select>
        </label>
        <label>
          Instructions
          <textarea
            required
            value={description}
            onChange={(event) => setDescription(event.target.value)}
            placeholder="Add reusable advice or clinical notes"
          />
        </label>
        <button className="portal-primary-button" type="submit">
          Save template
        </button>
      </form>
    </div>
  )
}
