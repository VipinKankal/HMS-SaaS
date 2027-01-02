'use client';

import { useNavigate } from 'react-router-dom';
import { lazy, useMemo, Suspense, useState, useEffect } from 'react';
import {
  X,
  Printer,
  FileText,
  ChevronLeft,
  ShieldCheck,
  Stethoscope,
  ChevronRight,
  CalendarDays,
  FlaskConical,
} from 'lucide-react';

import { sanitizeClinicalNoteHtml } from './clinical-note-editor';
import { fetchDoctorPatientHistory } from '../services/doctorPatientHistoryApi.js';
import LabWorkflowTimeline from '../../../components/laboratory/LabWorkflowTimeline';

const PrescriptionPdfDocument = lazy(() => import('../../../pdftemplate/PrescriptionPdfDocument'));
const LabReportDocument = lazy(() => import('../../../pdftemplate/LabReportDocument'));
const PAGE_SIZE = 5;

function cleanComplaint(value) {
  let complaint = String(value || '').trim();
  const label = /^(?:(?:chief\s+)?complaint|c\/o)/i;
  while (label.test(complaint)) {
    const matchedLabel = complaint.match(label)[0];
    const remainder = complaint.slice(matchedLabel.length);
    if (remainder && !/^[\s:-]/.test(remainder) && !/^[A-Z]/.test(remainder)) break;
    complaint = remainder.replace(/^[\s:-]+/, '').trim();
  }
  return complaint;
}

function formatVisitDate(value, includeTime = true) {
  if (!value) return 'Date unavailable';
  const parsed = /^\d{4}-\d{2}-\d{2}$/.test(value)
    ? new Date(`${value}T00:00:00Z`)
    : new Date(value);
  if (Number.isNaN(parsed.getTime())) return 'Date unavailable';
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    ...(includeTime ? { hour: '2-digit', minute: '2-digit' } : {}),
  }).format(parsed);
}

function visitDate(visit) {
  return visit.completedAt || visit.consultation?.completedAt || visit.createdAt || visit.checkInAt;
}

function isHistoryVisit(visit) {
  return Boolean(normalizedVisitType(visit));
}

function normalizedVisitType(visit) {
  const normalize = (value) =>
    String(
      typeof value === 'object' && value !== null ? value.name || value.value || '' : value || ''
    )
      .toLowerCase()
      .replace(/[\s_-]+/g, '');
  return (
    [
      visit.visitTypeName,
      visit.visitType,
      visit.appointmentType,
      visit.appointmentTypeName,
      visit.consultationType,
      visit.appointment?.type,
      visit.appointment?.appointmentTypeName,
    ]
      .map(normalize)
      .find((type) => ['newconsultation', 'followup'].includes(type)) || ''
  );
}

function visitTypeLabel(visit) {
  return normalizedVisitType(visit) === 'newconsultation' ? 'New consultation' : 'Follow up';
}

function pdfMedicine(item) {
  return {
    ...item,
    name: item.medicineName || item.name,
    dose: item.dose || item.dosage,
    dosage: item.frequency || item.dosage || item.dose,
    qty: item.quantity ?? item.qty,
    instructions: undefined,
  };
}

function labReportData(document) {
  const resultsByItem = new Map(document.results.map((result) => [result.labOrderItemId, result]));
  return {
    sampleInfo: {
      regNo: document.report?.reportNumber || document.order.orderNumber,
      registeredAt: document.report?.generatedAt || document.order.orderedAt,
      reportedAt: document.report?.finalizedAt || document.report?.generatedAt,
    },
    panels: (document.order.items || []).map((item) => ({
      department: 'PATHOLOGY',
      panelName: item.testNameSnapshot || 'Laboratory test',
      parameters: (resultsByItem.get(item.id)?.values || []).map((value) => ({
        name: value.parameterName,
        value: value.resultValue ?? '—',
        unit: value.unit || '',
        refRange: value.referenceRange || '',
        flag: value.flag || '',
      })),
    })),
    interpretations: [],
    notes: document.results.map((result) => result.resultSummary).filter(Boolean),
  };
}

export default function PatientProfile({ patient, doctorProfile, onStartConsultation }) {
  const navigate = useNavigate();
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(false);
  const [historyError, setHistoryError] = useState('');
  const [labReportsError, setLabReportsError] = useState('');
  const [selectedVisitId, setSelectedVisitId] = useState('');
  const [currentPage, setCurrentPage] = useState(1);
  const [activeDocument, setActiveDocument] = useState(null);
  const patientId = patient?.patientId || patient?.id;

  useEffect(() => {
    if (!patientId) {
      setHistory([]);
      setSelectedVisitId('');
      return undefined;
    }
    const controller = new AbortController();
    setLoading(true);
    setHistoryError('');
    setLabReportsError('');
    setHistory([]);
    setSelectedVisitId('');
    setCurrentPage(1);
    fetchDoctorPatientHistory(patientId, { signal: controller.signal })
      .then(({ visits, labReportsError: reportsError }) => {
        if (controller.signal.aborted) return;
        const historyVisits = visits
          .filter(isHistoryVisit)
          .sort(
            (first, second) => new Date(visitDate(second) || 0) - new Date(visitDate(first) || 0)
          );
        setHistory(historyVisits);
        setLabReportsError(reportsError);
        setSelectedVisitId(historyVisits[0]?.id || '');
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        setHistoryError(error.message || 'Patient history could not be loaded.');
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [patientId]);

  useEffect(() => {
    if (!activeDocument) return undefined;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.body.style.overflow = previousOverflow;
    };
  }, [activeDocument]);

  const selectedVisit = useMemo(
    () => history.find((visit) => visit.id === selectedVisitId) || history[0] || null,
    [history, selectedVisitId]
  );
  const totalPages = Math.max(1, Math.ceil(history.length / PAGE_SIZE));
  const firstVisitIndex = (currentPage - 1) * PAGE_SIZE;
  const visibleVisits = history.slice(firstVisitIndex, firstVisitIndex + PAGE_SIZE);
  const lastVisitIndex = Math.min(firstVisitIndex + visibleVisits.length, history.length);
  const consultation = selectedVisit?.consultation;
  const selectedVisitComplaint = cleanComplaint(consultation?.chiefComplaint);
  const medications = (
    activeDocument?.kind === 'prescription' ? activeDocument.prescription.items || [] : []
  ).map(pdfMedicine);
  const activeLabReport = activeDocument?.kind === 'lab-report' ? activeDocument.document : null;

  if (!patient) return <p className="portal-empty">No patient history is available yet.</p>;

  return (
    <div className="history-page">
      <div className="patient-profile-heading">
        <p className="portal-kicker">YOUR PATIENTS / PATIENT HISTORY</p>
        <div className="patient-profile-heading-actions">
          <button
            className="portal-row-button-ph"
            type="button"
            onClick={() => navigate(window.history.length > 1 ? -1 : '/doctor/appointments')}
          >
            <ChevronLeft size={14} /> Back
          </button>
          <button
            className="portal-row-button-ph"
            type="button"
            disabled={!selectedVisit?.appointmentId}
            onClick={() => onStartConsultation(selectedVisit?.appointmentId)}
          >
            <Stethoscope size={14} /> Start consultation
          </button>
        </div>
      </div>

      <div className="patient-profile-combined-card">
        <div className="patient-profile-left-column">
          <section className="patient-profile-identity" aria-label="Patient identity">
            <div className="patient-profile-identity-main">
              <span className="portal-patient-avatar">
                {(patient.name || 'Patient')
                  .split(' ')
                  .map((part) => part[0])
                  .join('')}
              </span>
              <div className="patient-profile-name">
                <h3
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 4,
                    margin: 0,
                    fontSize: '10px',
                    lineHeight: 1.3,
                    maxWidth: '100%',
                    minWidth: 0,
                  }}
                >
                  <span
                    style={{
                      overflow: 'hidden',
                      textOverflow: 'ellipsis',
                      whiteSpace: 'nowrap',
                    }}
                  >
                    {patient.name || 'Patient'}
                  </span>
                  <ShieldCheck
                    size={11}
                    strokeWidth={2.2}
                    aria-label="Verified patient record"
                    style={{ flexShrink: 0, display: 'block', color: 'blue' }}
                  />
                </h3>
                <p style={{ fontSize: '8px' }}>
                  {patient.displayId || patient.id || '—'} · {patient.age ?? '—'} years ·{' '}
                  {patient.gender || '—'}
                </p>
                <p style={{ fontSize: '8px' }}>
                  Mobile: {patient.mobileNumber || patient.phone || patient.mobile || '—'}
                </p>
              </div>
            </div>
          </section>
          {loading && <p role="status">Loading patient history…</p>}
          {historyError && <p role="alert">{historyError}</p>}
          {!loading && !historyError && history.length === 0 && (
            <p className="portal-empty">
              No new consultation or follow-up visits are available for this patient in the current
              branch.
            </p>
          )}
          <p
            className="portal-kicker"
            id="patient-journey-title"
            style={{ margin: 0, marginTop: 22 }}
          >
            PATIENT JOURNEY
          </p>
          <ol className="patient-profile-timeline" aria-label="Patient visit history">
            {visibleVisits.map((visit) => {
              const complaint =
                cleanComplaint(visit.consultation?.chiefComplaint) ||
                visit.visitNumber ||
                'OPD visit';
              return (
                <li key={visit.id}>
                  <button
                    className={`patient-profile-visit${visit.id === selectedVisit?.id ? ' is-selected' : ''}`}
                    type="button"
                    aria-pressed={visit.id === selectedVisit?.id}
                    onClick={() => setSelectedVisitId(visit.id)}
                  >
                    <span className="history-timeline-icon">
                      <CalendarDays size={17} />
                    </span>
                    <span className="patient-profile-visit-content">
                      <span className="patient-profile-visit-title">
                        <strong
                          title={complaint}
                          style={{
                            display: 'block',
                            flex: 1,
                            minWidth: 0,
                            overflow: 'hidden',
                            textOverflow: 'ellipsis',
                            whiteSpace: 'nowrap',
                            fontWeight: 500,
                            fontSize: '10px',
                            lineHeight: '20px',
                            color: '#111827',
                          }}
                        >
                          {complaint}
                        </strong>
                        <span
                          className="patient-profile-record-tag"
                          style={{ whiteSpace: 'nowrap' }}
                        >
                          {visitTypeLabel(visit)}
                        </span>
                      </span>
                      <span className="patient-profile-visit-date">
                        {formatVisitDate(visitDate(visit))}
                      </span>
                      <span className="history-clinician">
                        {visit.doctorName || doctorProfile?.fullName || 'Doctor'}
                        {' · '}
                        {visit.departmentName || patient.department || 'Department unavailable'}
                      </span>
                    </span>
                  </button>
                </li>
              );
            })}
          </ol>
          {history.length > 0 && (
            <nav
              className="patient-profile-pagination"
              aria-label="Visit history pagination"
              style={{ gap: 6, paddingTop: 4, marginTop: 4 }}
            >
              <span
                className="patient-profile-pagination-summary"
                aria-live="polite"
                style={{ fontSize: '11px' }}
              >
                Showing {firstVisitIndex + 1}–{lastVisitIndex} of {history.length} visits
              </span>
              <div className="patient-profile-pagination-controls">
                <button
                  className="patient-profile-page-button"
                  type="button"
                  disabled={currentPage === 1}
                  style={{ fontSize: '11px', padding: '3px 8px', minHeight: 'auto' }}
                  onClick={() => setCurrentPage((page) => Math.max(1, page - 1))}
                >
                  <ChevronLeft size={13} aria-hidden="true" /> Previous
                </button>
                <span
                  className="patient-profile-page-indicator"
                  aria-current="page"
                  style={{ fontSize: '11px', padding: '0 4px' }}
                >
                  Page {currentPage} of {totalPages}
                </span>
                <button
                  className="patient-profile-page-button"
                  type="button"
                  disabled={currentPage === totalPages}
                  style={{ fontSize: '11px', padding: '3px 8px', minHeight: 'auto' }}
                  onClick={() => setCurrentPage((page) => Math.min(totalPages, page + 1))}
                >
                  Next <ChevronRight size={13} aria-hidden="true" />
                </button>
              </div>
            </nav>
          )}
        </div>

        <section
          className="patient-profile-card patient-profile-visits"
          aria-label="Patient files and journey"
        >
          <div className="patient-profile-card-heading">
            <div>
              <p className="portal-kicker">PATIENT FILES / JOURNEY</p>
              <h2>
                {selectedVisit
                  ? `Visit date: ${formatVisitDate(visitDate(selectedVisit), false)}`
                  : loading
                    ? 'Loading visit details…'
                    : historyError
                      ? 'Visit details unavailable'
                      : 'No visit selected'}
              </h2>
              {selectedVisitComplaint && (
                <p
                  title={`C/o: ${selectedVisitComplaint}`}
                  style={{
                    maxWidth: '100%',
                    overflow: 'hidden',
                    textOverflow: 'ellipsis',
                    whiteSpace: 'nowrap',
                  }}
                >
                  C/o: {selectedVisitComplaint}
                </p>
              )}
            </div>
          </div>
          <div style={{ maxHeight: 320, overflowY: 'auto' }}>
            {selectedVisit && (
              <div className="patient-history-document-group">
                <h3>Prescriptions</h3>
                {(selectedVisit.prescriptions || []).map((prescription) => (
                  <button
                    className="patient-history-document"
                    type="button"
                    key={prescription.id}
                    aria-label={`View prescription ${prescription.prescriptionNumber || ''}`}
                    onClick={() => setActiveDocument({ kind: 'prescription', prescription })}
                  >
                    <FileText size={22} />
                    <span>
                      <b>Prescription {prescription.prescriptionNumber || ''}</b>
                      <small>
                        {prescription.items?.[0]?.medicineName || 'Open prescription preview'}
                      </small>
                    </span>
                    <span className="patient-history-thumbnail">Rx</span>
                  </button>
                ))}
              </div>
            )}
            {(selectedVisit || labReportsError) && (
              <div className="patient-history-document-group">
                <h3>Lab Reports</h3>
                {(selectedVisit?.labOrders || []).length > 0 && (
                  <div className="patient-history-lab-workflows">
                    {selectedVisit.labOrders.map((order) => (
                      <article key={order.id}>
                        <strong>{order.tokenNumber || order.orderNumber || 'Lab booking'}</strong>
                        <small>
                          Referred by {order.orderedByDoctorName || selectedVisit.doctorName || 'Doctor'}
                        </small>
                        <LabWorkflowTimeline status={order.workflowStatus || order.status} />
                      </article>
                    ))}
                  </div>
                )}
                {labReportsError ? (
                  <p role="status">
                    {labReportsError === 'permission'
                      ? 'Lab reports are unavailable because your account is missing the LAB_RESULT_VIEW permission.'
                      : 'Lab reports could not be loaded. Please try again later.'}
                  </p>
                ) : (
                  <>
                    {(selectedVisit?.labReports || []).map((document) => (
                      <button
                        className="patient-history-document"
                        type="button"
                        key={document.order.id}
                        aria-label={`View report ${document.report?.reportNumber || document.order.orderNumber || ''}`}
                        onClick={() => setActiveDocument({ kind: 'lab-report', document })}
                      >
                        <FlaskConical size={22} />
                        <span>
                          <b>
                            {document.report?.reportNumber ||
                              document.order.orderNumber ||
                              'Lab report'}
                          </b>
                          <small>
                            {document.order.items
                              ?.map((item) => item.testNameSnapshot)
                              .filter(Boolean)
                              .join(', ') || 'Open laboratory report'}
                          </small>
                        </span>
                        <span className="patient-history-thumbnail">Report</span>
                      </button>
                    ))}
                  </>
                )}
              </div>
            )}
            {selectedVisit &&
              !labReportsError &&
              (selectedVisit.prescriptions || []).length === 0 &&
              (selectedVisit.labReports || []).length === 0 && <p>No documents for this visit</p>}
          </div>
        </section>
      </div>

      {activeDocument && (
        <div
          className="template-library-overlay prescription-preview-overlay"
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setActiveDocument(null);
          }}
        >
          <section
            className="panel prescription-preview-modal patient-history-preview-modal"
            role="dialog"
            aria-modal="true"
            aria-label={
              activeDocument.kind === 'prescription' ? 'Prescription Preview' : 'Lab Report'
            }
          >
            <div className="panel-heading" style={{
              position: 'sticky',
              top: 0,
              zIndex: 1,
              padding: '8px 14px',
              borderBottom: '1px solid var(--border-subtle)',
              background: 'var(--surface)',
            }}>
              <h3>
                {activeDocument.kind === 'prescription' ? 'Prescription Preview' : 'Lab Report'}
              </h3>
              <div className="prescription-preview-toolbar prescription-preview-actions"
                style={{ gap: 6, flexWrap: 'nowrap' }}>
                <button className="soft-button" type="button"
                  style={{
                    height: 28, minHeight: 28, padding: '0 8px', fontSize: '11px',
                    gap: 6, whiteSpace: 'nowrap',
                  }}
                  onClick={() => window.print()}>
                  <Printer size={13} /> Print
                </button>
                <button className="soft-button" type="button"
                  style={{
                    height: 28, minHeight: 28, padding: '0 8px', fontSize: '11px',
                    gap: 6, whiteSpace: 'nowrap',
                  }}
                  onClick={() => window.print()}>
                  Download PDF
                </button>
                <button
                  className="icon-button small-icon"
                  type="button"
                  style={{
                    height: 28, minHeight: 28, padding: '0 8px', fontSize: '11px',
                    gap: 6, whiteSpace: 'nowrap',
                  }}
                  aria-label="Close document preview"
                  onClick={() => setActiveDocument(null)}
                >
                  <X size={13} />
                </button>
              </div>
            </div>
            <div className="prescription-preview-content">
              <Suspense fallback={<p role="status">Loading document preview…</p>}>
                {activeDocument.kind === 'prescription' ? (
                  <PrescriptionPdfDocument
                    doctor={{
                      name: selectedVisit?.doctorName || doctorProfile?.fullName || '—',
                      department: selectedVisit?.departmentName || patient.department || '—',
                      qualification: doctorProfile?.qualification || '—',
                      appointmentId: selectedVisit?.appointmentId || '',
                    }}
                    patient={{
                      name: patient.name || '—',
                      uhid: patient.displayId || patient.id || '—',
                      ageGender: `${patient.age ?? '—'} Yrs / ${patient.gender || '—'}`,
                      visitDate: formatVisitDate(visitDate(selectedVisit), false),
                    }}
                    clinicalData={{
                      clinicalNotes: {
                        chiefComplaints: cleanComplaint(consultation?.chiefComplaint),
                        examination: sanitizeClinicalNoteHtml(consultation?.examinationNotes || ''),
                        diagnosis: consultation?.assessment || '',
                      },
                      medications,
                      advice: [consultation?.advice].filter(Boolean),
                      followUpDate: consultation?.followUp?.date || '',
                      followUpTime: consultation?.followUp?.time || '',
                    }}
                    labTests={(selectedVisit?.consultation?.investigations || []).map((item) => ({
                      testName: item.name,
                      notes: item.notes,
                    }))}
                  />
                ) : (
                  <LabReportDocument
                    doctor={{
                      name: activeLabReport?.order?.orderedByDoctorName
                        || selectedVisit?.doctorName
                        || doctorProfile?.fullName
                        || '—',
                    }}
                    patient={{
                      name: patient.name || '—',
                      uhid: patient.displayId || patient.id || '—',
                      ageGender: `${patient.age ?? '—'} YRS / ${patient.gender || '—'}`,
                      visitDate: formatVisitDate(visitDate(selectedVisit), false),
                    }}
                    reportData={labReportData(activeLabReport)}
                  />
                )}
              </Suspense>
            </div>
          </section>
        </div>
      )}
    </div>
  );
}
