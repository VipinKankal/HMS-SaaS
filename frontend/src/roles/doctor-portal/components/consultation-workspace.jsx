'use client'

import '../app/globals.css'

import { lazy, useRef, useMemo, Suspense, useState, useEffect, useCallback } from 'react'
import {
  X,
  Eye,
  Bell,
  Menu,
  Plus,
  Check,
  Users,
  Clock3,
  Search,
  Printer,
  ScanLine,
  FileText,
  ArrowLeft,
  ArrowRight,
  HeartPulse,
  ShieldCheck,
  Stethoscope,
  ChevronLeft,
  CalendarDays,
  FlaskConical,
  ChevronRight,
  ClipboardList,
  MoreHorizontal,
  LayoutDashboard,
} from 'lucide-react'

import MedicineForm from './medicine-form'
import SearchSuggestions from './search-suggestions'
import FollowUpScheduler from './follow-up-scheduler'
import ClinicalNoteEditor, { sanitizeClinicalNoteHtml } from './clinical-note-editor'
import { normalizePrescriptionLanguage } from '../../../pdftemplate/prescriptionLocalization'
import {
  clearConsultationDraft,
  readConsultationDraft,
  writeConsultationDraft,
} from '../services/consultationDraftStore'
import {
  fetchDoctorConsultation,
  completeDoctorConsultation,
  searchDoctorInvestigations,
  saveDoctorConsultationDraft,
} from '../services/doctorAppointmentApi'

const PrescriptionPdfDocument = lazy(() => import('../../../pdftemplate/PrescriptionPdfDocument'))
const steps = ['Assessment', 'Medicines', 'Investigations', 'Advice & follow-up', 'Review']
const investigationPageSize = 5
const normalizedValue = (value) => String(value ?? '').trim().replaceAll('_', ' ')
  .replaceAll(/\s+/g, ' ').toLowerCase()
const medicineKey = (medicine) => [
  medicine.name || medicine.medicineName,
  medicine.dose,
  medicine.frequency,
  medicine.duration ?? medicine.durationValue,
  medicine.unit ?? medicine.durationUnit,
  medicine.foodTiming,
  medicine.quantity,
].map(normalizedValue).join('|')
const investigationKey = ({ name, modality }) =>
  `${normalizedValue(modality)}|${normalizedValue(name)}`
const adviceClauses = (value) => value
  .split(/\r?\n|;\s*|(?<=[.!?])\s+/)
  .map((clause) => clause.trim())
  .filter(Boolean)
const normalizedAdviceClause = (clause) =>
  clause.replace(/\s+/g, ' ').replace(/[.!?]+$/, '').toLowerCase()
const consultationFingerprint = ({
  chiefComplaint, clinicalExamination, diagnosis, careAdvice, followUp,
  medicines, investigations,
}) => JSON.stringify({
  chiefComplaint,
  clinicalExamination,
  diagnosis,
  careAdvice,
  followUp,
  medicines: medicines.map((medicine) => [
    medicine.name || medicine.medicineName,
    medicine.dose,
    medicine.frequency,
    medicine.duration ?? medicine.durationValue,
    medicine.unit ?? medicine.durationUnit,
    medicine.foodTiming,
    medicine.quantity,
    medicine.notes,
  ]),
  investigations: investigations.map((item) => [
    item.name, item.modality, item.source, item.catalogItemId, item.notes, item.catalogRequested,
  ]),
})
const mergeInstructions = (current, incoming) => {
  const existing = current.trim()
  const added = incoming.trim()
  if (!added) return existing
  const existingClauses = new Set(adviceClauses(existing).map(normalizedAdviceClause))
  const newClauses = adviceClauses(added).filter((clause) => {
    const key = normalizedAdviceClause(clause)
    if (existingClauses.has(key)) return false
    existingClauses.add(key)
    return true
  })
  if (!newClauses.length) return existing
  return existing ? `${existing}\n\n${newClauses.join('\n')}` : newClauses.join('\n')
}
const toWorkspaceInvestigation = (item) => ({
  tempId: item.tempId || item.id || crypto.randomUUID(),
  catalogItemId: item.catalogItemId ?? null,
  name: item.name,
  modality: item.modality,
  source: item.source,
  notes: item.notes || '',
  catalogRequested: Boolean(item.catalogRequested),
  catalogRequestStatus: item.catalogRequestStatus
    || (item.catalogRequested ? 'PENDING' : 'NONE'),
})
const investigationSourceLabel = (source) => ({
  IN_HOUSE: 'In-house',
  EXTERNAL: 'External',
  CUSTOM: 'Custom',
})[source] || source
const appointmentCheckInLabel = (appointment) => {
  if (appointment?.autoCheckedIn) return 'Checked in (auto)'
  if (appointment?.checkedInAt || [
    'CHECKED_IN', 'WAITING', 'IN_CONSULTATION', 'IN_PROGRESS',
  ].includes(appointment?.status)) return 'Checked in'
  return 'Not checked in'
}
function cleanComplaint(value) {
  let complaint = String(value || '').trim()
  const label = /^(?:(?:chief\s+)?complaint|c\/o)\s*[:-]\s*/i
  while (label.test(complaint)) complaint = complaint.replace(label, '').trim()
  return complaint
}

function Field({
  label,
  value,
  onChange,
  onFocus,
  placeholder,
  multiline = false,
  disabled = false,
}) {
  const id = label.toLowerCase().replaceAll(/[^a-z0-9]+/g, '-')
  return (
    <label className="field" htmlFor={id}>
      <span>{label}</span>
      {multiline ? (
        <textarea
          id={id}
          value={value}
          onChange={(event) => onChange(event.target.value)}
          onFocus={onFocus}
          placeholder={placeholder}
          rows={3}
          disabled={disabled}
        />
      ) : (
        <input
          id={id}
          value={value}
          onChange={(event) => onChange(event.target.value)}
          onFocus={onFocus}
          placeholder={placeholder}
          disabled={disabled}
        />
      )}
    </label>
  )
}
function formatVisitDate(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(date)
}
export default function ConsultationWorkspace({
  onNavigate,
  patient,
  doctorProfile,
  hospital,
  visitType,
  appointmentId,
  appointment,
  onCompleted,
  careTemplates = [],
  embedded = false,
}) {
  const hospitalName = doctorProfile?.hospitalName || hospital?.name
  const branchName = doctorProfile?.branchName || hospital?.branchName
  const tenantBranding = [
    hospitalName,
    branchName && branchName !== hospitalName ? branchName : null,
  ].filter(Boolean).join(' · ') || 'Doctor Portal'
  const [step, setStep] = useState(0)
  const [query, setQuery] = useState('')
  const [showAllTemplateMatches, setShowAllTemplateMatches] = useState(false)
  const [templatePage, setTemplatePage] = useState(0)
  const [medicines, setMedicines] = useState([])
  const [chiefComplaint, setChiefComplaint] = useState(
    '',
  )
  const [clinicalExamination, setClinicalExamination] = useState(
    '',
  )
  const [diagnosis, setDiagnosis] = useState('')
  const [careAdvice, setCareAdvice] = useState('')
  const [investigationQuery, setInvestigationQuery] = useState('')
  const [investigationModalityFilter, setInvestigationModalityFilter] = useState('ALL')
  const [investigations, setInvestigations] = useState([])
  const [catalogMatches, setCatalogMatches] = useState([])
  const [catalogTotalCount, setCatalogTotalCount] = useState(null)
  const [catalogPage, setCatalogPage] = useState(1)
  const [catalogSearchRefresh, setCatalogSearchRefresh] = useState(0)
  const catalogSearchRequestId = useRef(0)
  const [catalogSearchLoading, setCatalogSearchLoading] = useState(false)
  const [catalogSearchError, setCatalogSearchError] = useState('')
  const [customInvestigationOpen, setCustomInvestigationOpen] = useState(false)
  const [customInvestigationName, setCustomInvestigationName] = useState('')
  const [customInvestigationModality, setCustomInvestigationModality] = useState('LAB')
  const [customInvestigationSource, setCustomInvestigationSource] = useState('EXTERNAL')
  const [customInvestigationNotes, setCustomInvestigationNotes] = useState('')
  const [customCatalogRequested, setCustomCatalogRequested] = useState(false)
  const [customInvestigationError, setCustomInvestigationError] = useState('')
  const [followUpDate, setFollowUpDate] = useState('')
  const [followUpTime, setFollowUpTime] = useState('')
  const [followUpRequired, setFollowUpRequired] = useState(false)
  const [toast, setToast] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)
  const [browseTemplatesOpen, setBrowseTemplatesOpen] = useState(false)
  const [prescriptionPreviewOpen, setPrescriptionPreviewOpen] = useState(false)
  const [prescriptionPreviewLanguage, setPrescriptionPreviewLanguage] = useState('en')
  const [selectedTemplate, setSelectedTemplate] = useState(null)
  const [selectedMedicineIndices, setSelectedMedicineIndices] = useState([])
  const [workspaceAppointment, setWorkspaceAppointment] = useState(appointment ?? null)
  const [workspaceLoadedFor, setWorkspaceLoadedFor] = useState('')
  const [completedVisitDate, setCompletedVisitDate] = useState('')
  const [savedConsultation, setSavedConsultation] = useState(null)
  const [consultationLoading, setConsultationLoading] = useState(false)
  const [draftHydratedFor, setDraftHydratedFor] = useState('')
  const draftReadyRef = useRef('')
  const [savingDraft, setSavingDraft] = useState(false)
  const [completingVisit, setCompletingVisit] = useState(false)
  const persistedDraftRef = useRef(null)
  const [workflowError, setWorkflowError] = useState('')
  const [workflowMessage, setWorkflowMessage] = useState('')
  useEffect(() => {
    if (!prescriptionPreviewOpen) return undefined
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.body.style.overflow = previousOverflow
    }
  }, [prescriptionPreviewOpen])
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
  const templatePageCount = Math.max(1, Math.ceil(filteredTemplates.length / 5))
  const currentTemplatePage = Math.min(templatePage, templatePageCount - 1)
  const catalogPageCount = Math.max(
    1,
    Math.ceil((catalogTotalCount ?? 0) / investigationPageSize),
  )
  const visibleTemplates = useMemo(
    () => showAllTemplateMatches
      ? filteredTemplates
      : filteredTemplates.slice(currentTemplatePage * 5, currentTemplatePage * 5 + 5),
    [currentTemplatePage, filteredTemplates, showAllTemplateMatches],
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
  const goToStep = (nextStep) => {
    if (nextStep === 2 && step !== 2) {
      setCatalogPage(1)
      setCatalogSearchRefresh((current) => current + 1)
    }
    setStep(nextStep)
  }
  const applyCareTemplate = useCallback((template, selectedMedicines = template.medicines || []) => {
    if (!appointmentId || !savedConsultation?.id
        || !['DRAFT', 'IN_PROGRESS'].includes(savedConsultation.status)) return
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
        quantity: medicine.quantity == null ? '' : String(medicine.quantity),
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
  }, [appointmentId, medicines, notify, savedConsultation])
  useEffect(() => {
    setWorkspaceAppointment(appointment ?? null)
  }, [appointment])
  useEffect(() => {
    if (step !== 2) return undefined
    const query = investigationQuery.trim()
    const controller = new AbortController()
    const requestId = ++catalogSearchRequestId.current
    let active = true
    setCatalogMatches([])
    setCatalogTotalCount(null)
    setCatalogSearchLoading(true)
    setCatalogSearchError('')
    const timeout = window.setTimeout(async () => {
      try {
        const results = await searchDoctorInvestigations(query, {
          signal: controller.signal,
          modality: investigationModalityFilter,
          page: catalogPage,
          size: investigationPageSize,
        })
        if (active && requestId === catalogSearchRequestId.current) {
          setCatalogMatches(results.items.length > investigationPageSize
            ? results.items.slice(
              (catalogPage - 1) * investigationPageSize,
              catalogPage * investigationPageSize,
            )
            : results.items)
          setCatalogTotalCount(results.totalCount)
        }
      } catch (error) {
        if (active && requestId === catalogSearchRequestId.current
            && !controller.signal.aborted) {
          setCatalogSearchError(error.message || 'Investigation catalog search failed.')
        }
      } finally {
        if (active && requestId === catalogSearchRequestId.current) {
          setCatalogSearchLoading(false)
        }
      }
    }, 250)
    return () => {
      active = false
      window.clearTimeout(timeout)
      controller.abort()
    }
  }, [catalogPage, investigationModalityFilter, catalogSearchRefresh, investigationQuery, step])

  const addCatalogInvestigation = (catalogItem) => {
    if (!hasEditableConsultation) return
    setInvestigations((current) => {
      if (current.some((item) => item.catalogItemId === catalogItem.id)) return current
      return [...current, toWorkspaceInvestigation({
        ...catalogItem,
        tempId: crypto.randomUUID(),
        catalogItemId: catalogItem.id,
        notes: '',
        catalogRequested: false,
      })]
    })
  }

  const openCustomInvestigation = () => {
    setCustomInvestigationName(investigationQuery.trim())
    setCustomInvestigationModality('LAB')
    setCustomInvestigationSource('EXTERNAL')
    setCustomInvestigationNotes('')
    setCustomCatalogRequested(false)
    setCustomInvestigationError('')
    setCustomInvestigationOpen(true)
  }

  const addCustomInvestigation = () => {
    if (!hasEditableConsultation) return
    const name = customInvestigationName.trim()
    if (!name) return
    if (investigations.some((item) =>
      investigationKey(item) === investigationKey({ name, modality: customInvestigationModality }))) {
      setCustomInvestigationError('This investigation is already selected.')
      return
    }
    setInvestigations((current) => [...current, {
      tempId: crypto.randomUUID(),
      catalogItemId: null,
      name,
      modality: customInvestigationModality,
      source: customInvestigationSource,
      notes: customInvestigationNotes.trim(),
      catalogRequested: customCatalogRequested,
      catalogRequestStatus: customCatalogRequested ? 'PENDING' : 'NONE',
    }])
    setCustomInvestigationError('')
    setInvestigationQuery('')
    setCustomInvestigationOpen(false)
  }
  useEffect(() => {
    if (!appointmentId) {
      setWorkspaceAppointment(null)
      setWorkspaceLoadedFor('')
      setSavedConsultation(null)
      setCompletedVisitDate('')
      setWorkflowError('')
      setWorkflowMessage('')
      setConsultationLoading(false)
      setStep(0)
      setChiefComplaint('')
      setClinicalExamination('')
      setDiagnosis('')
      setCareAdvice('')
      setMedicines([])
      setInvestigations([])
      setFollowUpDate('')
      setFollowUpTime('')
      setFollowUpRequired(false)
      persistedDraftRef.current = null
      draftReadyRef.current = ''
      setDraftHydratedFor('')
      return undefined
    }
    setWorkspaceAppointment(null)
    setWorkspaceLoadedFor('')
    setChiefComplaint('')
    setClinicalExamination('')
    setDiagnosis('')
    setCareAdvice('')
    setCompletedVisitDate('')
    setMedicines([])
    setInvestigations([])
    setStep(0)
    setFollowUpDate('')
    setFollowUpTime('')
    setFollowUpRequired(false)
    let active = true
    const controller = new AbortController()
    setConsultationLoading(true)
    setSavedConsultation(null)
    setWorkflowError('')
    setWorkflowMessage('')
    persistedDraftRef.current = null
    draftReadyRef.current = ''
    setDraftHydratedFor('')
    fetchDoctorConsultation(appointmentId, { signal: controller.signal })
      .then((workspace) => {
        if (!active) return
        if (workspace?.appointment?.id !== appointmentId) {
          throw new Error('Assigned appointment details could not be loaded.')
        }
        setWorkspaceAppointment(workspace.appointment)
        setWorkspaceLoadedFor(appointmentId)
        const consultation = workspace.consultation?.id ? workspace.consultation : null
        setSavedConsultation(consultation)
        setCompletedVisitDate(workspace.prescriptionSnapshot?.visitDate || consultation?.completedAt || '')
        const serverMedicines = (consultation?.medicines || []).map((medicine) => ({
          ...medicine,
          id: medicine.id || crypto.randomUUID(),
          duration: medicine.duration == null ? '' : String(medicine.duration),
          unit: medicine.durationUnit || 'Days',
          foodTiming: medicine.foodTiming || '',
          quantity: medicine.quantity == null ? '' : String(medicine.quantity),
          notes: medicine.notes || '',
        }))
        const serverInvestigations = (consultation?.investigations || [])
          .map(toWorkspaceInvestigation)
        const serverDraft = {
          chiefComplaint: consultation?.chiefComplaint ?? '',
          clinicalExamination: sanitizeClinicalNoteHtml(consultation?.examinationNotes ?? ''),
          diagnosis: consultation?.assessment ?? '',
          careAdvice: consultation?.advice ?? consultation?.plan ?? '',
          followUp: {
            required: Boolean(consultation?.followUp?.required),
            date: consultation?.followUp?.date || '',
            time: consultation?.followUp?.time || '',
          },
          medicines: serverMedicines,
          investigations: serverInvestigations,
        }
        persistedDraftRef.current = consultation
          ? consultationFingerprint(serverDraft)
          : null
        const localDraft = consultation
            && ['DRAFT', 'IN_PROGRESS'].includes(consultation.status)
          ? readConsultationDraft(appointmentId)
          : null
        const recoveredDraft = localDraft
          ? {
              ...serverDraft,
              ...localDraft,
              clinicalExamination: sanitizeClinicalNoteHtml(
                localDraft.clinicalExamination ?? serverDraft.clinicalExamination,
              ),
              followUp: { ...serverDraft.followUp, ...localDraft.followUp },
              medicines: localDraft.medicines,
              investigations: (localDraft.investigations || serverInvestigations)
                .map(toWorkspaceInvestigation),
            }
          : serverDraft
        setMedicines(recoveredDraft.medicines)
        setInvestigations(recoveredDraft.investigations)
        if (consultation) {
          setChiefComplaint(recoveredDraft.chiefComplaint ?? serverDraft.chiefComplaint)
          setClinicalExamination(recoveredDraft.clinicalExamination)
          setDiagnosis(recoveredDraft.assessment ?? serverDraft.diagnosis)
          setCareAdvice(recoveredDraft.careAdvice)
          setFollowUpRequired(Boolean(recoveredDraft.followUp.required))
          setFollowUpDate(recoveredDraft.followUp.date || '')
          setFollowUpTime(recoveredDraft.followUp.time || '')
        }
        draftReadyRef.current = appointmentId
        setDraftHydratedFor(appointmentId)
      })
      .catch((error) => {
        if (!active || controller.signal.aborted) return
        setWorkflowError(error.message || 'Consultation details could not be loaded.')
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
    if (!appointmentId || draftReadyRef.current !== appointmentId || draftHydratedFor !== appointmentId
        || !['DRAFT', 'IN_PROGRESS'].includes(savedConsultation?.status)) return
    writeConsultationDraft(appointmentId, {
      medicines,
      chiefComplaint,
      assessment: diagnosis,
      careAdvice,
      followUp: {
        required: followUpRequired,
        date: followUpDate,
        time: followUpTime,
      },
      clinicalExamination: sanitizeClinicalNoteHtml(clinicalExamination),
      investigations,
    })
  }, [appointmentId, careAdvice, chiefComplaint, clinicalExamination, diagnosis,
    draftHydratedFor, followUpDate, followUpRequired, followUpTime, investigations, medicines,
    savedConsultation?.status])

  const draftRequest = () => ({
    doctorId: savedConsultation?.doctorId || workspaceAppointment?.doctorId,
    chiefComplaint,
    historyOfPresentIllness: savedConsultation?.historyOfPresentIllness || null,
    examinationNotes: sanitizeClinicalNoteHtml(clinicalExamination),
    assessment: diagnosis,
    plan: careAdvice,
    advice: careAdvice,
    status: 'DRAFT',
    medicines: medicines.map((medicine) => ({
      name: medicine.name,
      dose: medicine.dose,
      frequency: medicine.frequency,
      duration: Number(medicine.duration),
      durationUnit: medicine.unit,
      foodTiming: medicine.foodTiming,
      quantity: medicine.quantity === '' || medicine.quantity == null
        ? null
        : Number(medicine.quantity),
      notes: medicine.notes || '',
    })),
    followUp: {
      required: followUpRequired,
      date: followUpRequired ? followUpDate || null : null,
      time: followUpRequired ? followUpTime?.slice(0, 5) || null : null,
    },
    investigations: investigations.map((item) => ({
      name: item.name,
      modality: item.modality,
      source: item.source,
      catalogItemId: item.catalogItemId,
      notes: item.notes,
      catalogRequested: item.catalogRequested,
    })),
  })

  const saveDraft = async () => {
    if (!appointmentId || !savedConsultation?.id) {
      setWorkflowError('Start an assigned appointment before saving clinical details.')
      return
    }
    if (savedConsultation.status === 'COMPLETED') return
    const request = draftRequest()
    const submittedFingerprint = consultationFingerprint(currentDraft)
    setSavingDraft(true)
    setWorkflowError('')
    setWorkflowMessage('')
    try {
      const workspace = await saveDoctorConsultationDraft(appointmentId, request)
      setSavedConsultation(workspace.consultation)
      setWorkspaceAppointment(workspace.appointment)
      clearConsultationDraft(appointmentId)
      persistedDraftRef.current = submittedFingerprint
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
    const request = draftRequest()
    const submittedFingerprint = consultationFingerprint(currentDraft)
    setCompletingVisit(true)
    setWorkflowError('')
    setWorkflowMessage('')
    try {
      const completed = await completeDoctorConsultation(appointmentId, request)
      const finalConsultation = completed.consultation
      const snapshot = completed.prescriptionSnapshot
      setSavedConsultation(finalConsultation)
      setWorkspaceAppointment(completed.appointment)
      setCompletedVisitDate(snapshot?.visitDate || finalConsultation?.completedAt || '')
      if (finalConsultation) {
        setChiefComplaint(finalConsultation.chiefComplaint || '')
        setClinicalExamination(sanitizeClinicalNoteHtml(finalConsultation.examinationNotes || ''))
        setDiagnosis(finalConsultation.assessment || '')
        setCareAdvice(snapshot?.advice ?? finalConsultation.advice ?? finalConsultation.plan ?? '')
        setFollowUpRequired(Boolean(snapshot?.followUp?.required ?? finalConsultation.followUp?.required))
        setFollowUpDate(snapshot?.followUp?.date || finalConsultation.followUp?.date || '')
        setFollowUpTime(snapshot?.followUp?.time || finalConsultation.followUp?.time || '')
        setInvestigations((snapshot?.investigations || finalConsultation.investigations || [])
          .map(toWorkspaceInvestigation))
      }
      if (snapshot?.medicines) {
        setMedicines(snapshot.medicines.map((medicine) => ({
          ...medicine,
          id: crypto.randomUUID(),
          duration: medicine.duration == null ? '' : String(medicine.duration),
          unit: medicine.durationUnit || 'Days',
          quantity: medicine.qty == null ? '' : String(medicine.qty),
        })))
      }
      clearConsultationDraft(appointmentId)
      persistedDraftRef.current = submittedFingerprint
      setWorkflowMessage('Consultation completed and saved.')
      setPrescriptionPreviewOpen(true)
      onCompleted?.(completed)
    } catch (error) {
      setWorkflowError(error.message || 'Consultation could not be completed.')
    } finally {
      setCompletingVisit(false)
    }
  }
  const cancelConsultation = () => {
    if (isDirty && !window.confirm('Discard unsaved consultation changes?')) return
    if (isDirty) clearConsultationDraft(appointmentId)
    onNavigate?.('Appointments')
  }
  const closePrescriptionPreview = () => {
    setPrescriptionPreviewOpen(false)
    if (savedConsultation?.status === 'COMPLETED') cancelConsultation()
  }
  const hasLoadedAppointment = workspaceLoadedFor === appointmentId
    && workspaceAppointment?.id === appointmentId
  const hasEditableConsultation = hasLoadedAppointment
    && Boolean(savedConsultation?.id)
    && ['DRAFT', 'IN_PROGRESS'].includes(savedConsultation.status)
  const clinicalReadOnly = consultationLoading
    || !hasEditableConsultation
    || savingDraft
    || completingVisit
    || savedConsultation?.status === 'COMPLETED'
  const currentDraft = {
    chiefComplaint,
    clinicalExamination: sanitizeClinicalNoteHtml(clinicalExamination),
    diagnosis,
    careAdvice,
    followUp: {
      required: followUpRequired,
      date: followUpDate,
      time: followUpTime,
    },
    medicines,
    investigations,
  }
  const isDirty = hasEditableConsultation && persistedDraftRef.current !== null
    && consultationFingerprint(currentDraft) !== persistedDraftRef.current
  const appointmentPatient = workspaceAppointment ? {
    id: workspaceAppointment.patientMrn || workspaceAppointment.patientId || '',
    name: workspaceAppointment.patientName || '',
    age: workspaceAppointment.patientAge,
    gender: workspaceAppointment.patientGender || '',
    department: workspaceAppointment.departmentName || workspaceAppointment.department || '',
  } : null
  const patientMatchesAppointment = !patient || !workspaceAppointment?.patientId
    || patient.patientId === workspaceAppointment.patientId
    || patient.id === workspaceAppointment.patientId
    || patient.id === workspaceAppointment.patientMrn
  const displayPatient = appointmentPatient
    ? {
        ...(patientMatchesAppointment ? patient : {}),
        ...appointmentPatient,
        name: appointmentPatient.name || (patientMatchesAppointment ? patient?.name : '') || '',
        age: appointmentPatient.age ?? (patientMatchesAppointment ? patient?.age : undefined),
        gender: appointmentPatient.gender || (patientMatchesAppointment ? patient?.gender : '') || '',
        department: appointmentPatient.department
          || (patientMatchesAppointment ? patient?.department : '') || '',
        lastVisit: patientMatchesAppointment ? patient?.lastVisit : '',
      }
    : patient
  const displayAge = displayPatient?.age == null || displayPatient.age === '—'
    ? '—'
    : `${displayPatient.age} years`
  const pdfDoctor = {
    name: doctorProfile?.fullName || workspaceAppointment?.doctorDisplayName || '—',
    department: doctorProfile?.department || workspaceAppointment?.departmentName || '—',
    qualification: doctorProfile?.qualification || '—',
    appointmentId: workspaceAppointment?.appointmentNumber || workspaceAppointment?.id || '',
  }
  const pdfSignatory = pdfDoctor.qualification === '—'
    ? pdfDoctor.name
    : `${pdfDoctor.name} (${pdfDoctor.qualification})`
  const pdfHospital = hospital || doctorProfile?.hospital || workspaceAppointment?.hospital
  const pdfFollowUpLabel = followUpRequired
    ? followUpDate
      ? `${new Intl.DateTimeFormat('en-GB', {
          day: 'numeric',
          month: 'long',
          year: 'numeric',
          timeZone: 'UTC',
        }).format(new Date(`${followUpDate}T00:00:00Z`))}${followUpTime ? ` · ${followUpTime}` : ''}`
      : 'Date and time not selected'
    : ''
  const pdfClinicalData = {
    clinicalNotes: {
      chiefComplaints: cleanComplaint(chiefComplaint),
      examination: clinicalExamination,
      diagnosis,
    },
    medications: medicines,
    advice: careAdvice ? [careAdvice] : [],
    followUpLabel: pdfFollowUpLabel,
    followUpDate: followUpRequired ? followUpDate : '',
    followUpTime: followUpRequired ? followUpTime : '',
  }
  const pdfPatient = {
    name: workspaceAppointment?.patientName || displayPatient?.name || '—',
    uhid: workspaceAppointment?.patientMrn || displayPatient?.displayId
      || displayPatient?.id || workspaceAppointment?.patientId || '—',
    ageGender: [
      workspaceAppointment?.patientAge != null
        ? `${workspaceAppointment.patientAge} Yrs`
        : '',
      workspaceAppointment?.patientGender || '',
      ].filter(Boolean).join(' / ') || [
        displayPatient?.age != null ? `${displayPatient.age} Yrs` : '',
        displayPatient?.gender || '',
      ].filter(Boolean).join(' / ') || '—',
    visitDate: formatVisitDate(completedVisitDate || workspaceAppointment?.scheduledStartAt),
  }
  const selectedCatalogIds = new Set(
    investigations
      .filter((item) => item.source === 'IN_HOUSE')
      .map((item) => item.catalogItemId),
  )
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
              notify('Doctor profile')
            }
          >
            <span className="doctor-avatar">DR</span>
            <span>
              <b>Doctor</b>
              <small>Clinical workspace</small>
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
          {consultationLoading && <p role="status">Loading assigned consultation…</p>}
          {workflowError && <p className="workflow-error" role="alert">{workflowError}</p>}
          {workflowMessage && <p role="status">{workflowMessage}</p>}
          {!consultationLoading && !workflowError && !hasLoadedAppointment && (
            <p role="status">Appointment details are unavailable. Return to Appointments and select an assigned appointment.</p>
          )}
          {!consultationLoading && !workflowError && hasLoadedAppointment && !savedConsultation && (
            <p role="status">This appointment has not been started. Return to Appointments to start the consultation.</p>
          )}

          <section className="patient-banner" aria-label="Current patient">
            <div className="patient-identity">
              <div className="patient-avatar">
                {displayPatient?.name
                  ? displayPatient.name
                      .split(' ')
                      .map((part) => part[0])
                      .join('')
                  : '—'}
                <span className="online-dot" />
              </div>
              <div>
                <div className="patient-name-row">
                  <h2>{displayPatient?.name || '—'}</h2>
                  <span className="patient-status">
                    {(savedConsultation?.status || workspaceAppointment?.status || '—')
                      .replaceAll('_', ' ')}
                  </span>
                </div>
                <p>
                  <span>{displayPatient?.id || '—'}</span>
                  <i /> {displayAge} <i /> {displayPatient?.gender || '—'} <i />{' '}
                  {displayPatient?.department || '—'}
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
                    : visitType || '—'}</b>
              </span>
              <span>
                <small>CHECK-IN</small>
                <b>{appointmentCheckInLabel(workspaceAppointment)}</b>
              </span>
              <span>
                <small>LAST VISIT</small>
                <b>{displayPatient?.lastVisit || '—'}</b>
              </span>
              <span className="meta-doctor">
                <small>ATTENDING</small>
                <b>
                  <span className="doctor-avatar small">
                    {(workspaceAppointment?.doctorDisplayName || '—').split(' ')
                      .map((part) => part[0]).join('')}
                  </span>{' '}
                  {workspaceAppointment?.doctorDisplayName || '—'}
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
                <div className="consult-topline-actions">
                  <button
                    className="soft-button"
                    type="button"
                    onClick={() => setPrescriptionPreviewOpen(true)}
                  >
                    <Eye size={15} /> Preview
                  </button>
                  <button
                    className="soft-button"
                    type="button"
                    disabled={savingDraft || completingVisit}
                    onClick={cancelConsultation}
                  >
                    Cancel
                  </button>
                </div>
              </div>
              <div className="stepper" aria-label="Consultation steps">
                {steps.map((name, index) => (
                  <button
                    className={`step ${index === step ? 'active' : ''} ${index < step ? 'done' : ''}`}
                    key={name}
                    aria-current={index === step ? 'step' : undefined}
                    onClick={() => goToStep(index)}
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
                  <ClinicalNoteEditor
                    value={clinicalExamination}
                    onChange={setClinicalExamination}
                    disabled={clinicalReadOnly}
                  />
                </div>
              )}
              <div hidden={step !== 1}>
                <fieldset className="consultation-input-guard" disabled={clinicalReadOnly}>
                  <MedicineForm medicines={medicines} onChange={setMedicines} />
                </fieldset>
              </div>
              {step === 2 && (
                <div className="form-section investigation-section">
                  <Field
                    label="Search investigations"
                    value={investigationQuery}
                    onChange={(value) => {
                      setCatalogPage(1)
                      setInvestigationQuery(value)
                    }}
                    onFocus={() => {
                      setCatalogSearchRefresh((current) => current + 1)
                    }}
                    placeholder="Try CBC, X-ray..."
                    disabled={clinicalReadOnly}
                  />
                  {investigations.length > 0 && (
                    <div className="selected-investigations">
                      <h4>Selected investigations</h4>
                      {investigations.map((item) => (
                        <div className="investigation-item" key={item.tempId}>
                          <div className="investigation-item-content">
                            <b>{item.name}</b>
                            <div className="investigation-badges">
                              <span className={`investigation-badge source-${item.source.toLowerCase()}`}>
                                {investigationSourceLabel(item.source)}
                              </span>
                              <span className="investigation-badge">
                                {item.modality === 'LAB' ? 'Lab' : 'Radiology'}
                              </span>
                              {item.catalogRequested && (
                                <span className="investigation-badge catalog-requested">
                                  Catalog requested
                                </span>
                              )}
                            </div>
                            {item.notes && <small>{item.notes}</small>}
                          </div>
                          <button
                            type="button"
                            aria-label={`Remove ${item.name}`}
                            disabled={clinicalReadOnly}
                            onClick={() => setInvestigations((current) =>
                              current.filter((selected) => selected.tempId !== item.tempId))}
                          >
                            <X size={15} /> Remove
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                  <section className="available-investigations" aria-label="Available in-house">
                    <div className="catalog-section-header">
                      <div className="catalog-section-heading">
                        <h4>Available in-house</h4>
                      </div>
                      <button
                        className="soft-button add-custom-investigation"
                        type="button"
                        disabled={clinicalReadOnly}
                        onClick={openCustomInvestigation}
                      >
                        <Plus size={15} /> Add custom / outside test
                      </button>
                    </div>
                    <div className="catalog-modality-filters" role="group" aria-label="Filter in-house tests">
                      {[
                        ['ALL', 'All'],
                        ['LAB', 'Lab'],
                        ['RADIOLOGY', 'Radiology'],
                      ].map(([value, label]) => (
                        <button
                          className={investigationModalityFilter === value ? 'active' : ''}
                          key={value}
                          type="button"
                          aria-pressed={investigationModalityFilter === value}
                          onClick={() => {
                            setCatalogPage(1)
                            setInvestigationModalityFilter(value)
                          }}
                        >
                          {label}
                        </button>
                      ))}
                    </div>
                    {catalogSearchLoading && (
                      <p className="investigation-search-status" role="status">
                        Loading in-house investigations…
                      </p>
                    )}
                    {catalogSearchError && (
                      <p className="investigation-search-error" role="alert">
                        {catalogSearchError}
                      </p>
                    )}
                    {catalogMatches.map((item) => {
                      const alreadySelected = selectedCatalogIds.has(item.id)
                      return (
                        <div className="recommendation" key={item.id}>
                          <span className="recommend-icon">
                            {item.modality === 'LAB'
                              ? <FlaskConical size={16} aria-hidden="true" />
                              : <ScanLine size={16} aria-hidden="true" />}
                          </span>
                          <span>
                            <b>{item.name}</b>
                            <span className="catalog-item-pills">
                              <span className="catalog-source-pill">In-house</span>
                              <span className={`catalog-modality-pill modality-${item.modality.toLowerCase()}`}>
                                {item.modality === 'LAB' ? 'Lab' : 'Radiology'}
                              </span>
                            </span>
                          </span>
                          <button
                            type="button"
                            aria-label={`${alreadySelected ? 'Added' : 'Add'} in-house ${item.name}`}
                            disabled={clinicalReadOnly || alreadySelected}
                            onClick={() => addCatalogInvestigation(item)}
                          >
                            {alreadySelected ? <Check size={15} /> : <Plus size={15} />}
                            {alreadySelected ? 'Added' : 'Add'}
                          </button>
                        </div>
                      )
                    })}
                    {catalogTotalCount === 0 && !catalogSearchLoading && !catalogSearchError && (
                      <p className="investigation-empty-state">
                        {investigationQuery.trim()
                          ? `No in-house tests match "${investigationQuery.trim()}".`
                          : 'No in-house investigations are available for this branch yet.'}
                      </p>
                    )}
                    {catalogTotalCount !== null && !catalogSearchLoading && !catalogSearchError && (
                      <div className="template-results-summary" aria-live="polite">
                        <span>
                          {catalogTotalCount === 0
                            ? 'Showing 0'
                            : `Showing ${(catalogPage - 1) * investigationPageSize + 1}–${Math.min(
                              (catalogPage - 1) * investigationPageSize + catalogMatches.length,
                              catalogTotalCount,
                            )} of ${catalogTotalCount}`}
                        </span>
                        <div className="template-pagination" aria-label="Investigation pages">
                          <button
                            type="button"
                            aria-label="Previous investigations page"
                            disabled={catalogPage === 1}
                            onClick={() => setCatalogPage((current) => current - 1)}
                          >
                            <ChevronLeft size={13} />
                          </button>
                          <span>Page {catalogPage} of {catalogPageCount}</span>
                          <button
                            type="button"
                            aria-label="Next investigations page"
                            disabled={catalogPage >= catalogPageCount}
                            onClick={() => setCatalogPage((current) => current + 1)}
                          >
                            <ChevronRight size={13} />
                          </button>
                        </div>
                      </div>
                    )}
                  </section>
                  {customInvestigationOpen && (
                    <div className="custom-investigation-form">
                      <Field
                        label="Investigation name"
                        value={customInvestigationName}
                        onChange={setCustomInvestigationName}
                        placeholder="Enter test or procedure name"
                        disabled={clinicalReadOnly}
                      />
                      <fieldset className="investigation-choice-group">
                        <legend>Modality</legend>
                        {[
                          ['LAB', 'Lab'],
                          ['RADIOLOGY', 'Radiology'],
                        ].map(([value, label]) => (
                          <label key={value}>
                            <input
                              type="radio"
                              name="custom-investigation-modality"
                              value={value}
                              checked={customInvestigationModality === value}
                              onChange={() => setCustomInvestigationModality(value)}
                              disabled={clinicalReadOnly}
                            />
                            {label}
                          </label>
                        ))}
                      </fieldset>
                      <fieldset className="investigation-choice-group">
                        <legend>Source</legend>
                        {[
                          ['EXTERNAL', 'External / outside'],
                          ['CUSTOM', 'Custom'],
                        ].map(([value, label]) => (
                          <label key={value}>
                            <input
                              type="radio"
                              name="custom-investigation-source"
                              value={value}
                              checked={customInvestigationSource === value}
                              onChange={() => setCustomInvestigationSource(value)}
                              disabled={clinicalReadOnly}
                            />
                            {label}
                          </label>
                        ))}
                      </fieldset>
                      <Field
                        label="Investigation notes"
                        value={customInvestigationNotes}
                        onChange={setCustomInvestigationNotes}
                        placeholder="Optional instructions or context"
                        disabled={clinicalReadOnly}
                      />
                      {customInvestigationError && (
                        <p className="investigation-search-error" role="alert">
                          {customInvestigationError}
                        </p>
                      )}
                      <label className="check-row catalog-request-check">
                        <input
                          type="checkbox"
                          checked={customCatalogRequested}
                          onChange={(event) => setCustomCatalogRequested(event.target.checked)}
                          disabled={clinicalReadOnly}
                        />
                        <span>Request admin to add to in-house catalog</span>
                      </label>
                      <div className="custom-investigation-actions">
                        <button
                          className="soft-button"
                          type="button"
                          onClick={() => setCustomInvestigationOpen(false)}
                        >
                          Cancel
                        </button>
                        <button
                          className="primary-button"
                          type="button"
                          disabled={clinicalReadOnly || !customInvestigationName.trim()}
                          onClick={addCustomInvestigation}
                        >
                          Add investigation
                        </button>
                      </div>
                    </div>
                  )}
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
                  <fieldset className="consultation-input-guard" disabled={clinicalReadOnly}>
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
                  </fieldset>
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
                  {medicines.some((medicine) => !String(medicine.quantity ?? '').trim()) && (
                    <div className="safety-note" role="status">
                      <ShieldCheck size={16} />
                      <span>
                        <b>Prescription quantity needed</b>
                        <small>
                          One or more medicines have a blank Qty. Review the prescription before completing this visit.
                        </small>
                      </span>
                    </div>
                  )}
                  {['Assessment', 'Medicines', 'Investigations', 'Advice & follow-up'].map(
                    (title, index) => (
                      <button className="review-row" key={title} onClick={() => goToStep(index)}>
                        <span>
                          <b>{title}</b>
                          {index === 0 ? (
                            <div className="review-assessment-summary">
                              {chiefComplaint && <span>Chief complaint: {cleanComplaint(chiefComplaint)}</span>}
                              {clinicalExamination && (
                                <div>
                                  <b>Clinical note:</b>
                                  <div
                                    className="review-clinical-note clinical-tiptap"
                                    dangerouslySetInnerHTML={{
                                      __html: sanitizeClinicalNoteHtml(clinicalExamination),
                                    }}
                                  />
                                </div>
                              )}
                              {diagnosis && <span>Impression: {diagnosis}</span>}
                              {!chiefComplaint && !clinicalExamination && !diagnosis
                                && <span>No assessment details entered</span>}
                            </div>
                          ) : (
                            <small>
                              {index === 1
                                ? medicines.length
                                  ? <span className="review-medicine-list">
                                      {medicines.map((item) => (
                                        <span className="review-medicine-row" key={item.id}>
                                          <b>{item.name}</b>
                                          <span>{item.dose}</span>
                                          <span>{item.frequency}</span>
                                          <span>{item.duration} {item.unit}</span>
                                          <span>{item.foodTiming}</span>
                                          <b className="review-medicine-qty">Qty {item.quantity || '—'}</b>
                                        </span>
                                      ))}
                                    </span>
                                  : 'No medicines added'
                                : index === 2
                                  ? investigations.length
                                    ? investigations.map((item) => (
                                        <span className="review-investigation" key={item.tempId}>
                                          <span>{item.name}</span>
                                          <span className={`investigation-badge source-${item.source.toLowerCase()}`}>
                                            {investigationSourceLabel(item.source)}
                                          </span>
                                          {item.catalogRequested && (
                                            <span className="investigation-badge catalog-requested">
                                              Catalog requested
                                            </span>
                                          )}
                                          {item.notes && <small>{item.notes}</small>}
                                        </span>
                                      ))
                                    : 'No investigations selected'
                                  : [
                                      careAdvice && `Advice: ${careAdvice}`,
                                      followUpRequired
                                        ? followUpDate && followUpTime
                                          ? `Follow-up: ${new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' }).format(new Date(`${followUpDate}T00:00:00Z`))} · ${followUpTime}`
                                          : 'Follow-up date and time not selected'
                                        : 'No follow-up required',
                                    ]
                                      .filter(Boolean)
                                      .join(' · ')}
                            </small>
                          )}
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
                    onClick={() => goToStep(Math.max(0, step - 1))}
                  >
                    <ArrowLeft size={15} /> Back
                  </button>
                  <button
                    className="soft-button"
                    disabled={!hasEditableConsultation || savingDraft || completingVisit}
                    onClick={saveDraft}
                  >
                    <FileText size={16} /> {savingDraft ? 'Saving…' : 'Save draft'}
                  </button>
                  <button
                    className="primary-button"
                    disabled={!hasEditableConsultation || consultationLoading || completingVisit
                      || (step === 4 && (!appointmentId || savedConsultation?.status === 'COMPLETED'))}
                    onClick={() => step < 4 ? goToStep(step + 1) : completeVisit()}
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
                  onChange={(value) => {
                    setQuery(value)
                    setShowAllTemplateMatches(false)
                    setTemplatePage(0)
                  }}
                  suggestions={templates.map((item) => `${item.title} · ${item.tag}`)}
                  placeholder="Find a template"
                />
              </div>
              <div className="template-list">
                {visibleTemplates.map((item) => (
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
              <div className="template-results-summary" aria-live="polite">
                <span>
                  {query.trim()
                    ? `Showing ${visibleTemplates.length} of ${filteredTemplates.length} matching`
                    : `Showing ${visibleTemplates.length} of ${templates.length}`}
                </span>
                {!showAllTemplateMatches && (
                  <div className="template-pagination" aria-label="Care template pages">
                    <button
                      type="button"
                      aria-label="Previous template page"
                      disabled={currentTemplatePage === 0}
                      onClick={() => setTemplatePage(currentTemplatePage - 1)}
                    >
                      <ChevronLeft size={13} />
                    </button>
                    <span>Page {currentTemplatePage + 1} of {templatePageCount}</span>
                    <button
                      type="button"
                      aria-label="Next template page"
                      disabled={currentTemplatePage >= templatePageCount - 1}
                      onClick={() => setTemplatePage(currentTemplatePage + 1)}
                    >
                      <ChevronRight size={13} />
                    </button>
                  </div>
                )}
                {query.trim() && filteredTemplates.length > 5 && (
                  <button
                    className="template-results-action"
                    type="button"
                    onClick={() => {
                      setShowAllTemplateMatches((showAll) => !showAll)
                      setTemplatePage(0)
                    }}
                  >
                    {showAllTemplateMatches ? 'Show fewer' : 'Show all matches'}
                  </button>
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
              {tenantBranding}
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
                                medicine.quantity != null ? `Qty ${medicine.quantity}` : null,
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
                disabled={!hasEditableConsultation}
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
      {prescriptionPreviewOpen && (
        <div
          className="template-library-overlay prescription-preview-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) closePrescriptionPreview()
          }}
        >
          <section
            className="panel prescription-preview-modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="prescription-preview-title"
          >
            <div className="panel-heading">
              <div>
                <span className="panel-kicker">PRESCRIPTION PREVIEW</span>
                <h3 id="prescription-preview-title">Prescription</h3>
              </div>
              <div className="prescription-preview-toolbar">
                <label className="prescription-preview-language">
                  <span>Language</span>
                  <select
                    aria-label="Prescription language"
                    value={prescriptionPreviewLanguage}
                    onChange={(event) => setPrescriptionPreviewLanguage(
                      normalizePrescriptionLanguage(event.target.value),
                    )}
                  >
                    <option value="en">English</option>
                    <option value="hi">Hindi</option>
                    <option value="mr">Marathi</option>
                  </select>
                </label>
                <button
                  className="soft-button prescription-preview-print"
                  type="button"
                  onClick={() => window.print()}
                >
                  <Printer size={15} /> Print
                </button>
                <button
                  className="soft-button"
                  type="button"
                  onClick={() => window.print()}
                >
                  Download PDF
                </button>
                <button
                  className="icon-button small-icon"
                  aria-label="Close prescription preview"
                  onClick={closePrescriptionPreview}
                >
                  <X size={17} />
                </button>
              </div>
            </div>
            <div className="prescription-preview-content">
              <Suspense fallback={<p role="status">Loading prescription preview…</p>}>
                <PrescriptionPdfDocument
                  doctor={pdfDoctor}
                  patient={pdfPatient}
                  signatory={pdfSignatory}
                  hospital={pdfHospital}
                  language={normalizePrescriptionLanguage(prescriptionPreviewLanguage)}
                  clinicalData={pdfClinicalData}
                  labTests={investigations}
                />
              </Suspense>
            </div>
            <div className="prescription-preview-footer">
              <button className="soft-button" type="button" onClick={closePrescriptionPreview}>
                {savedConsultation?.status === 'COMPLETED'
                  ? 'Close / Back to Appointments'
                  : 'Close preview'}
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
