'use client'

import '../app/globals.css'

import { useRef, useMemo, useState, useEffect, useCallback } from 'react'
import {
  X,
  Bell,
  Menu,
  Plus,
  Check,
  Users,
  Clock3,
  Search,
  Activity,
  FileText,
  ArrowLeft,
  ArrowRight,
  HeartPulse,
  ShieldCheck,
  Stethoscope,
  CalendarDays,
  FlaskConical,
  ClipboardList,
  MoreHorizontal,
  LayoutDashboard,
} from 'lucide-react'

import MedicineForm from './medicine-form'
import SearchSuggestions from './search-suggestions'
import FollowUpScheduler from './follow-up-scheduler'
import { readConsultationDraft, writeConsultationDraft } from '../services/consultationDraftStore'
import {
  fetchDoctorConsultation,
  completeDoctorConsultation,
  saveDoctorConsultationDraft,
} from '../services/doctorAppointmentApi'

const steps = ['Assessment', 'Medicines', 'Investigations', 'Advice & follow-up', 'Review']
const medicineKey = ({ name, medicineName, dose, frequency }) =>
  [name || medicineName, dose, frequency].map((value) => (value || '').trim().toLowerCase()).join('|')
const mergeInstructions = (current, incoming) => {
  const existing = current.trim()
  const added = incoming.trim()
  if (!added || existing.includes(added)) return existing
  return existing ? `${existing}\n\n${added}` : added
}

function Field({ label, value, onChange, placeholder, multiline = false, disabled = false }) {
  const id = label.toLowerCase().replaceAll(/[^a-z0-9]+/g, '-')
  return (
    <label className="field" htmlFor={id}>
      <span>{label}</span>
      {multiline ? (
        <textarea
          id={id}
          value={value}
          onChange={(event) => onChange(event.target.value)}
          placeholder={placeholder}
          rows={3}
          disabled={disabled}
        />
      ) : (
        <input
          id={id}
          value={value}
          onChange={(event) => onChange(event.target.value)}
          placeholder={placeholder}
          disabled={disabled}
        />
      )}
    </label>
  )
}
function formatFee(amount, currencyCode = 'INR') {
  if (amount == null) return '—'
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: currencyCode || 'INR',
  }).format(Number(amount))
}
export default function ConsultationWorkspace({
  onNavigate,
  patient,
  visitType,
  appointmentId,
  appointment,
  onCompleted,
  careTemplates = [],
  embedded = false,
}) {
  const [step, setStep] = useState(0)
  const [query, setQuery] = useState('')
  const [medicines, setMedicines] = useState([])
  const [chiefComplaint, setChiefComplaint] = useState(
    patient ? '' : 'Bilateral knee pain for 3 weeks, worse on stairs.',
  )
  const [clinicalExamination, setClinicalExamination] = useState(
    patient ? '' : 'Tenderness around medial joint line. Range of motion mildly restricted.',
  )
  const [diagnosis, setDiagnosis] = useState(
    patient ? '' : 'Likely mechanical knee pain; evaluate for osteoarthritis.',
  )
  const [careAdvice, setCareAdvice] = useState(
    patient ? '' : 'Rest, apply ice and avoid prolonged squatting.',
  )
  const [investigationQuery, setInvestigationQuery] = useState('')
  const [investigations, setInvestigations] = useState([])
  const investigationOptions = [
    ...(!patient
      ? [{ name: 'X-Ray Knee AP & Lateral', detail: 'Radiology · Recommended for this assessment' }]
      : []),
    { name: 'Complete Blood Count (CBC)', detail: 'Laboratory · Common investigation' },
  ]
  const [followUpDate, setFollowUpDate] = useState('2026-11-17')
  const [followUpTime, setFollowUpTime] = useState('9:00 AM')
  const [followUpRequired, setFollowUpRequired] = useState(true)
  const [toast, setToast] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)
  const [browseTemplatesOpen, setBrowseTemplatesOpen] = useState(false)
  const [selectedTemplate, setSelectedTemplate] = useState(null)
  const [selectedMedicineIndices, setSelectedMedicineIndices] = useState([])
  const [workspaceAppointment, setWorkspaceAppointment] = useState(appointment ?? null)
  const [savedConsultation, setSavedConsultation] = useState(null)
  const [consultationLoading, setConsultationLoading] = useState(false)
  const [draftHydratedFor, setDraftHydratedFor] = useState('')
  const draftReadyRef = useRef('')
  const [savingDraft, setSavingDraft] = useState(false)
  const [completingVisit, setCompletingVisit] = useState(false)
  const [workflowError, setWorkflowError] = useState('')
  const [workflowMessage, setWorkflowMessage] = useState('')
  const templates = useMemo(() => [...careTemplates]
    .sort((first, second) =>
      Number(Boolean(second.favorite)) - Number(Boolean(first.favorite)))
    .map((template, index) => {
      const medicinesCount = template.medicines?.length || 0
      const category = template.categoryCode === 'OTHER'
        ? template.customCategoryName || template.category
        : template.category
      return {
        source: template,
        title: template.name || template.templateName,
        tag: category || 'General OPD',
        detail: template.instructions || template.description || (
          medicinesCount ? 'Prescription template' : 'Advice-only template'
        ),
        medicinesCount,
        color: ['teal', 'blue', 'gold'][index % 3],
      }
    }), [careTemplates])
  const filteredTemplates = useMemo(
    () => templates.filter((item) => (
      `${item.title} ${item.tag} ${item.detail}`.toLowerCase().includes(query.trim().toLowerCase())
    )),
    [query, templates],
  )
  const previewMedicines = useMemo(
    () => [...(selectedTemplate?.medicines || [])]
      .sort((left, right) => (left.sortOrder ?? 0) - (right.sortOrder ?? 0)),
    [selectedTemplate],
  )
  const selectedTemplateCategory = selectedTemplate?.categoryCode === 'OTHER'
    ? selectedTemplate.customCategoryName || selectedTemplate.category
    : selectedTemplate?.category
  const notify = useCallback((message) => {
    setToast(message)
    window.setTimeout(() => setToast(''), 2600)
  }, [])
  const openTemplatePreview = useCallback((template) => {
    setSelectedTemplate(template)
    setSelectedMedicineIndices(
      [...(template.medicines || [])]
        .sort((left, right) => (left.sortOrder ?? 0) - (right.sortOrder ?? 0))
        .map((_, index) => index),
    )
  }, [])
  const applyCareTemplate = useCallback((template, selectedMedicines = template.medicines || []) => {
    const durationUnits = { DAYS: 'Days', WEEKS: 'Weeks', MONTHS: 'Months' }
    const foodTimings = {
      BEFORE_FOOD: 'Before food',
      AFTER_FOOD: 'After food',
      WITH_FOOD: 'With food',
      ANY_TIME: 'Any time',
      INDEPENDENT: 'Independent of food',
    }
    const existingMedicines = new Set(medicines.map(medicineKey))
    let skippedDuplicates = 0
    const templateMedicines = [...selectedMedicines]
      .sort((left, right) => (left.sortOrder ?? 0) - (right.sortOrder ?? 0))
    const addedMedicines = templateMedicines.reduce((added, medicine) => {
      const key = medicineKey(medicine)
      if (existingMedicines.has(key)) {
        skippedDuplicates += 1
        return added
      }
      existingMedicines.add(key)
      added.push({
        id: crypto.randomUUID(),
        name: medicine.medicineName,
        dose: medicine.dose || '',
        frequency: medicine.frequency || '',
        duration: medicine.durationValue == null ? '' : String(medicine.durationValue),
        unit: durationUnits[medicine.durationUnit] || medicine.durationUnit || 'Days',
        foodTiming: foodTimings[medicine.foodTiming] || medicine.foodTiming || '',
      })
      return added
    }, [])
    if (addedMedicines.length) setMedicines((current) => [...current, ...addedMedicines])
    const instructions = (template.instructions || template.description || '').trim()
    if (instructions) setCareAdvice((current) => mergeInstructions(current, instructions))
    setStep(addedMedicines.length ? 1 : 3)
    const title = template.name || template.templateName || 'Care template'
    if (!(template.medicines || []).length) {
      notify(instructions
        ? `Instructions applied from ${title}; this template has no medicines.`
        : `${title} has no medicines attached.`)
    } else if (!templateMedicines.length) {
      notify(instructions
        ? `Instructions applied from ${title}; no medicines selected.`
        : `Applied 0 medicines from ${title}; no medicines selected.`)
    } else {
      const summary = `Applied ${addedMedicines.length} ${addedMedicines.length === 1 ? 'medicine' : 'medicines'} from ${title}`
      notify(skippedDuplicates
        ? `${summary}; skipped ${skippedDuplicates} duplicate${skippedDuplicates === 1 ? '' : 's'}.`
        : `${summary}.`)
    }
    setSelectedTemplate(null)
  }, [medicines, notify])
  useEffect(() => {
    setWorkspaceAppointment(appointment ?? null)
  }, [appointment])
  useEffect(() => {
    if (!appointmentId) {
      setSavedConsultation(null)
      setWorkflowError('')
      setConsultationLoading(false)
      draftReadyRef.current = ''
      setDraftHydratedFor('')
      return undefined
    }
    let active = true
    const controller = new AbortController()
    setConsultationLoading(true)
    setSavedConsultation(null)
    setWorkflowError('')
    draftReadyRef.current = ''
    setDraftHydratedFor('')
    fetchDoctorConsultation(appointmentId, { signal: controller.signal })
      .then((workspace) => {
        if (!active) return
        setWorkspaceAppointment(workspace.appointment)
        setSavedConsultation(workspace.consultation)
        const localDraft = readConsultationDraft(appointmentId)
        setMedicines(localDraft?.medicines || [])
        if (workspace.consultation) {
          setChiefComplaint(workspace.consultation.chiefComplaint || '')
          setClinicalExamination(workspace.consultation.examinationNotes || '')
          setDiagnosis(workspace.consultation.assessment || '')
          setCareAdvice(localDraft?.careAdvice ?? workspace.consultation.plan ?? '')
        } else if (localDraft) {
          setCareAdvice(localDraft.careAdvice)
        }
        draftReadyRef.current = appointmentId
        setDraftHydratedFor(appointmentId)
      })
      .catch((error) => {
        if (!active || controller.signal.aborted) return
        const localDraft = readConsultationDraft(appointmentId)
        if (localDraft) {
          setMedicines(localDraft.medicines)
          setCareAdvice(localDraft.careAdvice)
          draftReadyRef.current = appointmentId
          setDraftHydratedFor(appointmentId)
        }
        if (error.status !== 404) {
          setWorkflowError(error.message || 'Consultation details could not be loaded.')
        }
      })
      .finally(() => {
        if (active) setConsultationLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [appointmentId])

  useEffect(() => {
    if (!appointmentId || draftReadyRef.current !== appointmentId || draftHydratedFor !== appointmentId) return
    writeConsultationDraft(appointmentId, { medicines, careAdvice })
  }, [appointmentId, careAdvice, draftHydratedFor, medicines])

  const draftRequest = () => ({
    doctorId: savedConsultation?.doctorId || workspaceAppointment?.doctorId,
    chiefComplaint,
    historyOfPresentIllness: savedConsultation?.historyOfPresentIllness || null,
    examinationNotes: clinicalExamination,
    assessment: diagnosis,
    plan: careAdvice,
    status: 'DRAFT',
  })

  const saveDraft = async () => {
    if (!appointmentId || !savedConsultation?.id) {
      setWorkflowError('Start an assigned appointment before saving clinical details.')
      return
    }
    if (savedConsultation.status === 'COMPLETED') return
    setSavingDraft(true)
    setWorkflowError('')
    setWorkflowMessage('')
    try {
      const workspace = await saveDoctorConsultationDraft(appointmentId, draftRequest())
      setSavedConsultation(workspace.consultation)
      setWorkspaceAppointment(workspace.appointment)
      setWorkflowMessage('Clinical draft saved.')
    } catch (error) {
      setWorkflowError(error.message || 'Clinical draft could not be saved.')
    } finally {
      setSavingDraft(false)
    }
  }

  const completeVisit = async () => {
    if (!appointmentId || !savedConsultation?.id) {
      setWorkflowError('Start an assigned appointment before completing the consultation.')
      return
    }
    if (savedConsultation.status === 'COMPLETED') return
    setCompletingVisit(true)
    setWorkflowError('')
    setWorkflowMessage('')
    try {
      const draft = await saveDoctorConsultationDraft(appointmentId, draftRequest())
      setSavedConsultation(draft.consultation)
      const completed = await completeDoctorConsultation(appointmentId)
      setSavedConsultation(completed.consultation)
      setWorkspaceAppointment(completed.appointment)
      setWorkflowMessage('Consultation completed and saved.')
      onCompleted?.(completed)
    } catch (error) {
      setWorkflowError(error.message || 'Consultation could not be completed.')
    } finally {
      setCompletingVisit(false)
    }
  }
  const clinicalReadOnly = !appointmentId || consultationLoading
    || savedConsultation?.status === 'COMPLETED'
  return (
    <div className={embedded ? 'consultation-embedded' : 'clinic-app'}>
      {!embedded && <aside className="sidebar">
        <a className="brand" href="#workspace" aria-label="Careflow home">
          <span className="brand-mark">
            <HeartPulse size={20} />
          </span>
          <span>
            careflow<small>CLINICAL SUITE</small>
          </span>
        </a>
        <div className="nav-label">WORKSPACE</div>
        <nav className="side-nav" aria-label="Main navigation">
          <a
            href="#dashboard"
            onClick={(event) => {
              event.preventDefault()
              onNavigate?.('Dashboard')
            }}
          >
            <LayoutDashboard />
            <span>Dashboard</span>
          </a>
          <a
            href="#appointments"
            onClick={(event) => {
              event.preventDefault()
              onNavigate?.('Appointments')
            }}
          >
            <CalendarDays />
            <span>Appointments</span>
            <span className="nav-count">6</span>
          </a>
          <a
            href="#patients"
            onClick={(event) => {
              event.preventDefault()
              onNavigate?.('My Patients')
            }}
          >
            <Users />
            <span>My Patients</span>
            <span className="nav-count">12</span>
          </a>
          <a
            className="selected"
            href="#workspace"
            aria-current="page"
            onClick={(event) => {
              event.preventDefault()
              onNavigate?.('Consultations')
            }}
          >
            <Stethoscope />
            <span>Consultations</span>
          </a>
          <a
            href="#history"
            onClick={(event) => {
              event.preventDefault()
              onNavigate?.('Patient History')
            }}
          >
            <ClipboardList />
            <span>Patient History</span>
          </a>
          <a
            href="#labs"
            onClick={(event) => {
              event.preventDefault()
              onNavigate?.('Lab & Radiology')
            }}
          >
            <FlaskConical />
            <span>Lab &amp; Radiology</span>
          </a>
          <a
            href="#templates"
            onClick={(event) => {
              event.preventDefault()
              onNavigate?.('My Templates')
            }}
          >
            <FileText />
            <span>My Templates</span>
          </a>
        </nav>
        <div className="sidebar-bottom">
          <div className="help-card">
            <span className="help-icon">
              <ShieldCheck size={17} />
            </span>
            <strong>Care, with clarity.</strong>
            <p>Your clinical workspace is ready for today.</p>
          </div>
          <button
            className="profile-mini"
            onClick={() =>
              notify(patient ? 'Signed in as Dr. Rajesh Mehta' : 'Signed in as Dr. Meera Kapoor')
            }
          >
            <span className="doctor-avatar">{patient ? 'RM' : 'MK'}</span>
            <span>
              <b>{patient ? 'Dr. Rajesh Mehta' : 'Dr. Meera Kapoor'}</b>
              <small>{patient ? 'General Medicine' : 'Orthopedics'}</small>
            </span>
            <MoreHorizontal size={18} />
          </button>
        </div>
      </aside>}

      <main className={embedded ? 'consultation-main-area' : 'main-area'} id="workspace">
        {!embedded && <header className="topbar">
          <button
            className="mobile-menu icon-button"
            aria-label="Open navigation"
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen(!menuOpen)}
          >
            <Menu size={19} />
          </button>
          <div className="breadcrumbs">
            <span>Workspace</span>
            <span className="crumb-slash">/</span>
            <b>Consultations</b>
          </div>
          <div className="topbar-actions">
            <span className="live-status">
              <i /> Clinic open
            </span>
            <button
              className="icon-button notification-button"
              aria-label="Notifications"
              onClick={() => notify('You’re all caught up')}
            >
              <Bell size={18} />
              <i />
            </button>
            <span className="topbar-divider" />
            <span className="today-date">Tue, 20 Oct 2026</span>
          </div>
        </header>}

        <div className="page-content">
          <div className="page-heading">
            <div>
              <div className="eyebrow">
                <span className="eyebrow-line" /> PATIENT CARE{' '}
                <span className="eyebrow-dot">·</span> OPD
              </div>
              <h1>Consultation workspace</h1>
              <p>Thoughtful care starts with a complete picture.</p>
            </div>
            <button
              className="soft-button"
              disabled={clinicalReadOnly || savingDraft || completingVisit}
              onClick={saveDraft}
            >
              <FileText size={16} /> {savingDraft ? 'Saving…' : 'Save draft'}
            </button>
          </div>
          {consultationLoading && <p role="status">Loading assigned consultation…</p>}
          {workflowError && <p className="workflow-error" role="alert">{workflowError}</p>}
          {workflowMessage && <p role="status">{workflowMessage}</p>}

          <section className="patient-banner" aria-label="Current patient">
            <div className="patient-identity">
              <div className="patient-avatar">
                {patient
                  ? patient.name
                      .split(' ')
                      .map((part) => part[0])
                      .join('')
                  : 'RK'}
                <span className="online-dot" />
              </div>
              <div>
                <div className="patient-name-row">
                  <h2>{patient?.name ?? 'Rajesh Kumar'}</h2>
                  <span className="patient-status">
                    {(savedConsultation?.status || workspaceAppointment?.status || 'NOT STARTED')
                      .replaceAll('_', ' ')}
                  </span>
                </div>
                <p>
                  <span>{patient?.id ?? 'P000123'}</span>
                  <i /> {patient?.age ?? 46} years <i /> {patient?.gender ?? 'Male'} <i />{' '}
                  {patient?.department ?? 'Orthopedics'}
                </p>
              </div>
            </div>
            <div className="patient-meta">
              <span>
                <small>VISIT TYPE</small>
                <b>{workspaceAppointment?.consultationType === 'FOLLOW_UP'
                  ? 'Follow-up'
                  : workspaceAppointment?.consultationType === 'NEW'
                    ? 'New consultation'
                    : patient ? visitType : 'Follow-up'}</b>
              </span>
              <span>
                <small>CONSULTATION FEE</small>
                <b>{formatFee(workspaceAppointment?.consultationFee, workspaceAppointment?.currency)}</b>
              </span>
              <span>
                <small>LAST VISIT</small>
                <b>{patient?.lastVisit ?? '15 Oct 2026'}</b>
              </span>
              <span className="meta-doctor">
                <small>ATTENDING</small>
                <b>
                  <span className="doctor-avatar small">{patient ? 'RM' : 'MK'}</span>{' '}
                  {patient ? 'Dr. Rajesh Mehta' : 'Dr. Meera Kapoor'}
                </b>
              </span>
            </div>
            <button
              className="banner-more icon-button"
              aria-label="More patient actions"
              onClick={() => notify('Patient options')}
            >
              <MoreHorizontal size={19} />
            </button>
          </section>

          <div className="workspace-grid">
            <section className="panel consultation-panel">
              <div className="consult-topline">
                <div>
                  <span className="panel-kicker">
                    {workspaceAppointment?.consultationType === 'FOLLOW_UP'
                      ? 'FOLLOW-UP CONSULTATION'
                      : 'NEW CONSULTATION'}
                  </span>
                  <h3>{steps[step]}</h3>
                  <p>Document this visit in a few simple steps.</p>
                </div>
                <button className="icon-button small-icon" aria-label="Consultation options">
                  <MoreHorizontal size={18} />
                </button>
              </div>
              <div className="stepper" aria-label="Consultation steps">
                {steps.map((name, index) => (
                  <button
                    className={`step ${index === step ? 'active' : ''} ${index < step ? 'done' : ''}`}
                    key={name}
                    aria-current={index === step ? 'step' : undefined}
                    onClick={() => setStep(index)}
                  >
                    <span className="step-circle">
                      {index < step ? <Check size={13} /> : index + 1}
                    </span>
                    <span className="step-name">{name}</span>
                  </button>
                ))}
              </div>
              {step === 0 && (
                <div className="form-section">
                  <Field
                    label="Chief complaint"
                    value={chiefComplaint}
                    onChange={setChiefComplaint}
                    disabled={clinicalReadOnly}
                  />
                  <Field
                    label="Clinical examination"
                    value={clinicalExamination}
                    onChange={setClinicalExamination}
                    multiline
                    disabled={clinicalReadOnly}
                  />
                  <Field
                    label="Diagnosis / clinical impression"
                    value={diagnosis}
                    onChange={setDiagnosis}
                    disabled={clinicalReadOnly}
                  />
                  <button
                    className="notes-toggle"
                    onClick={() => notify('Additional notes field ready')}
                  >
                    <Plus size={14} /> Add clinical note
                  </button>
                </div>
              )}
              <div hidden={step !== 1}>
                <MedicineForm medicines={medicines} onChange={setMedicines} />
              </div>
              {step === 2 && (
                <div className="form-section">
                  <Field
                    label="Search investigations"
                    value={investigationQuery}
                    onChange={setInvestigationQuery}
                    placeholder="Try CBC, X-ray..."
                  />
                  {investigations.length > 0 && (
                    <div>
                      <h4>Selected investigations</h4>
                      {investigations.map((name) => (
                        <div className="recommendation" key={name}>
                          <span className="recommend-icon">
                            <Check size={16} />
                          </span>
                          <span>
                            <b>{name}</b>
                            <small>Selected for this demo visit</small>
                          </span>
                          <button
                            aria-label={`Remove ${name}`}
                            onClick={() =>
                              setInvestigations((current) =>
                                current.filter((item) => item !== name),
                              )
                            }
                          >
                            <X size={15} /> Remove
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                  {investigationOptions
                    .filter(
                      (item) =>
                        !investigations.includes(item.name) &&
                        item.name.toLowerCase().includes(investigationQuery.trim().toLowerCase()),
                    )
                    .map((item) => (
                      <div className="recommendation" key={item.name}>
                        <span className="recommend-icon">
                          <Activity size={16} />
                        </span>
                        <span>
                          <b>{item.name}</b>
                          <small>{item.detail}</small>
                        </span>
                        <button
                          aria-label={`Add ${item.name}`}
                          onClick={() => setInvestigations((current) => [...current, item.name])}
                        >
                          <Plus size={15} /> Add
                        </button>
                      </div>
                    ))}
                  {investigationQuery.trim() &&
                    !investigationOptions.some((item) =>
                      item.name.toLowerCase().includes(investigationQuery.trim().toLowerCase()),
                    ) && <p>No matching investigations available in this demo.</p>}
                </div>
              )}
              {step === 3 && (
                <div className="form-section">
                  <Field
                    label="Care advice"
                    value={careAdvice}
                    onChange={setCareAdvice}
                    multiline
                    disabled={clinicalReadOnly}
                  />
                  <label className="check-row">
                    <input
                      type="checkbox"
                      checked={followUpRequired}
                      onChange={(event) => setFollowUpRequired(event.target.checked)}
                    />
                    <span>
                      <b>Follow-up required</b>
                      <small>Choose a return visit for this patient</small>
                    </span>
                  </label>
                  {followUpRequired && (
                    <FollowUpScheduler
                      date={followUpDate}
                      time={followUpTime}
                      onDateChange={setFollowUpDate}
                      onTimeChange={setFollowUpTime}
                    />
                  )}
                </div>
              )}
              {step === 4 && (
                <div className="review-content">
                  <div className="review-ready">
                    <span>
                      <Check size={18} />
                    </span>
                    <div>
                      <b>Ready for clinical review</b>
                      <small>
                        Take a moment to check the details before completing this visit.
                      </small>
                    </div>
                  </div>
                  {['Assessment', 'Medicines', 'Investigations', 'Advice & follow-up'].map(
                    (title, index) => (
                      <button className="review-row" key={title} onClick={() => setStep(index)}>
                        <span>
                          <b>{title}</b>
                          <small>
                            {index === 0
                              ? [
                                  chiefComplaint && `Complaint: ${chiefComplaint}`,
                                  clinicalExamination && `Examination: ${clinicalExamination}`,
                                  diagnosis && `Impression: ${diagnosis}`,
                                ]
                                  .filter(Boolean)
                                  .join(' · ') || 'No assessment details entered'
                              : index === 1
                                ? medicines.length
                                  ? medicines
                                      .map(
                                        (item) =>
                                          `${item.name} · ${item.dose} · ${item.frequency} · ${item.duration} ${item.unit} · ${item.foodTiming}`,
                                      )
                                      .join('; ')
                                  : 'No medicines added'
                                : index === 2
                                  ? investigations.length
                                    ? investigations.join(' · ')
                                    : 'No investigations selected'
                                  : [
                                      careAdvice && `Advice: ${careAdvice}`,
                                      followUpRequired
                                        ? `Follow-up: ${new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' }).format(new Date(`${followUpDate}T00:00:00Z`))} · ${followUpTime} (demo only)`
                                        : 'No follow-up required',
                                    ]
                                      .filter(Boolean)
                                      .join(' · ')}
                          </small>
                        </span>
                        <span>
                          Edit <ArrowRight size={13} />
                        </span>
                      </button>
                    ),
                  )}
                  <div className="safety-note">
                    <ShieldCheck size={16} />
                    <span>
                      <b>Clinical safety reminder</b>
                      <small>
                        Allergy status is unverified. Confirm with the patient before prescribing.
                      </small>
                    </span>
                  </div>
                </div>
              )}
              <div className="step-footer">
                <span className="autosave">
                  <span />
                  {consultationLoading
                    ? 'Loading assigned consultation…'
                    : savedConsultation?.status
                      ? `Consultation ${savedConsultation.status.toLowerCase()}`
                      : appointmentId ? 'Consultation not loaded' : 'Select an assigned appointment'}
                </span>
                <div className="step-actions">
                  <button
                    className="soft-button back-button"
                    disabled={step === 0}
                    onClick={() => setStep(Math.max(0, step - 1))}
                  >
                    <ArrowLeft size={15} /> Back
                  </button>
                  <button
                    className="primary-button"
                    disabled={consultationLoading || completingVisit
                      || (step === 4 && (!appointmentId || savedConsultation?.status === 'COMPLETED'))}
                    onClick={() => step < 4 ? setStep(step + 1) : completeVisit()}
                  >
                    {completingVisit
                      ? 'Completing…'
                      : savedConsultation?.status === 'COMPLETED'
                        ? 'Visit completed'
                        : step === 4 ? 'Complete visit' : 'Continue'} <ArrowRight size={15} />
                  </button>
                </div>
              </div>
            </section>

            <aside className="templates-panel">
              <div className="panel-heading">
                <div>
                  <span className="panel-kicker">QUICK START</span>
                  <h3>Care templates</h3>
                </div>
                <button className="icon-button small-icon" aria-label="More template options">
                  <MoreHorizontal size={18} />
                </button>
              </div>
              <p className="templates-intro">
                A thoughtful starting point, tailored to your specialty.
              </p>
              <div className="template-search">
                <Search size={15} aria-hidden="true" />
                <SearchSuggestions
                  id="template-search"
                  label="Search care templates"
                  value={query}
                  onChange={setQuery}
                  suggestions={templates.map((item) => `${item.title} · ${item.tag}`)}
                  placeholder="Find a template"
                />
              </div>
              <div className="template-list">
                {filteredTemplates.map((item) => (
                  <button
                    className="template-card"
                    key={item.source.id || item.title}
                    type="button"
                    aria-label={`Preview ${item.title} template`}
                    onClick={() => openTemplatePreview(item.source)}
                  >
                    <span className={`template-icon ${item.color}`}>
                      <FileText size={17} />
                    </span>
                    <div className="template-text">
                      <span className="template-tag">{item.tag}</span>
                      <b>{item.title}</b>
                      <small>{item.detail}</small>
                    </div>
                    <span className="template-count">
                      {item.medicinesCount} {item.medicinesCount === 1 ? 'medicine' : 'medicines'}
                    </span>
                    <ArrowRight className="template-card-arrow" size={15} aria-hidden="true" />
                  </button>
                ))}
                {!filteredTemplates.length && (
                  <div className="no-templates">No templates found. Try another search.</div>
                )}
              </div>
              <button
                className="browse-templates"
                onClick={() => setBrowseTemplatesOpen(true)}
              >
                Browse all templates <ArrowRight size={14} />
              </button>
              <div className="template-tip">
                <span>
                  <Clock3 size={15} />
                </span>
                <p>
                  <b>Save time, stay personal.</b>
                  <br />
                  Templates are a starting point. Review each detail for every patient.
                </p>
              </div>
            </aside>
          </div>
          <footer className="page-footer">
            <span>
              <ShieldCheck size={14} /> Patient information is protected
            </span>
            <span>
              Careflow demo workspace <i /> v1.2
            </span>
          </footer>
        </div>
      </main>
      {browseTemplatesOpen && (
        <div
          className="template-library-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setBrowseTemplatesOpen(false)
          }}
        >
          <section
            className="panel template-library"
            role="dialog"
            aria-modal="true"
            aria-labelledby="template-library-title"
          >
            <div className="panel-heading">
              <div>
                <span className="panel-kicker">DOCTOR-PRIVATE</span>
                <h3 id="template-library-title">Care templates</h3>
              </div>
              <button
                className="icon-button small-icon"
                aria-label="Close care templates"
                onClick={() => setBrowseTemplatesOpen(false)}
              >
                <X size={17} />
              </button>
            </div>
            <div className="template-library-list">
              {templates.map((item) => (
                <button
                  key={item.source.id || item.title}
                  className="template-library-item"
                  type="button"
                  aria-label={`Preview ${item.title} template`}
                  onClick={() => {
                    setBrowseTemplatesOpen(false)
                    openTemplatePreview(item.source)
                  }}
                >
                  <div>
                    <span className="template-tag">{item.tag}</span>
                    <strong>{item.title}</strong>
                    <small>{item.detail}</small>
                  </div>
                  <span className="template-count">
                    {item.medicinesCount} {item.medicinesCount === 1 ? 'medicine' : 'medicines'}
                  </span>
                  <span className="template-library-preview">Preview</span>
                </button>
              ))}
              {!templates.length && <p className="no-templates">No care templates available.</p>}
            </div>
          </section>
        </div>
      )}
      {selectedTemplate && (
        <div
          className="template-library-overlay template-preview-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setSelectedTemplate(null)
          }}
        >
          <section
            className="panel template-preview"
            role="dialog"
            aria-modal="true"
            aria-labelledby="template-preview-title"
          >
            <div className="panel-heading">
              <div>
                <span className="panel-kicker">{selectedTemplateCategory || 'CARE TEMPLATE'}</span>
                <h3 id="template-preview-title">
                  {selectedTemplate.name || selectedTemplate.templateName}
                </h3>
              </div>
              <button
                className="icon-button small-icon"
                aria-label="Close template preview"
                onClick={() => setSelectedTemplate(null)}
              >
                <X size={17} />
              </button>
            </div>
            <div className="template-preview-content">
              <section className="template-preview-instructions" aria-labelledby="template-instructions-title">
                <h4 id="template-instructions-title">Instructions</h4>
                <p>
                  {selectedTemplate.instructions || selectedTemplate.description || 'No instructions provided.'}
                </p>
              </section>
              <section className="template-preview-medicines" aria-labelledby="template-medicines-title">
                <div className="template-preview-list-heading">
                  <h4 id="template-medicines-title">
                    Medicines <span className="template-count">{previewMedicines.length}</span>
                  </h4>
                  {previewMedicines.length > 0 && (
                    <label className="template-select-all">
                      <input
                        type="checkbox"
                        aria-label="Select all medicines"
                        checked={selectedMedicineIndices.length === previewMedicines.length}
                        onChange={(event) => setSelectedMedicineIndices(
                          event.target.checked ? previewMedicines.map((_, index) => index) : [],
                        )}
                      />
                      Select all
                    </label>
                  )}
                </div>
                {previewMedicines.length ? (
                  <ol className="template-preview-medicine-list">
                    {previewMedicines.map((medicine, index) => (
                      <li key={`${medicine.sortOrder ?? index}-${medicine.medicineName}`}>
                        <label className="template-preview-medicine">
                          <input
                            type="checkbox"
                            aria-label={`Include ${medicine.medicineName}`}
                            checked={selectedMedicineIndices.includes(index)}
                            onChange={(event) => setSelectedMedicineIndices((current) => (
                              event.target.checked
                                ? [...current, index]
                                : current.filter((selectedIndex) => selectedIndex !== index)
                            ))}
                          />
                          <span>
                            <strong>{medicine.medicineName}</strong>
                            <small>
                              {[medicine.dose, medicine.frequency,
                                medicine.durationValue != null
                                  ? `${medicine.durationValue} ${medicine.durationUnit || 'days'}`
                                  : null,
                                medicine.foodTiming]
                                .filter(Boolean)
                                .join(' · ') || 'No dose details'}
                            </small>
                          </span>
                        </label>
                      </li>
                    ))}
                  </ol>
                ) : (
                  <p className="template-preview-empty">This advice-only template has no medicines.</p>
                )}
              </section>
            </div>
            <div className="template-preview-footer">
              <button className="soft-button" onClick={() => setSelectedTemplate(null)}>
                Cancel
              </button>
              <button
                className="primary-button"
                onClick={() => applyCareTemplate(
                  selectedTemplate,
                  previewMedicines.filter((_, index) => selectedMedicineIndices.includes(index)),
                )}
              >
                Apply to consultation
              </button>
            </div>
          </section>
        </div>
      )}
      {menuOpen && (
        <button
          className="mobile-scrim"
          aria-label="Close navigation"
          onClick={() => setMenuOpen(false)}
        />
      )}
      {toast && (
        <div className="toast-message" role="status">
          <Check size={16} />
          {toast}
        </div>
      )}
    </div>
  )
}
