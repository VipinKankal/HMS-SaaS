import React, { useState, useEffect } from 'react';
import {
  X,
  Info,
  LogOut,
  History,
  BedDouble,
  ArrowRight,
  HeartPulse,
  CircleCheck,
  ShieldCheck,
  WalletCards,
} from 'lucide-react';

import IPDPatientAdmissionFields from './IPDPatientAdmissionFields';
import { getSessionManager } from '../../../../../services/sessionManager';
import {
  fetchBed,
  createDischarge,
  fetchAdmissions,
  finalizeDischarge,
  fetchDischargeWorkflow,
  fetchActiveBedAssignment,
} from '../services/ipdApi';

function localDischargeTime() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date());
  const value = (type) => parts.find((part) => part.type === type)?.value || '';
  return `${value('year')}-${value('month')}-${value('day')}T${value('hour')}:${value('minute')}`;
}

function localDateTimeFromInstant(value) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(date);
  const result = (type) => parts.find((part) => part.type === type)?.value || '';
  return `${result('year')}-${result('month')}-${result('day')}T${result('hour')}:${result('minute')}`;
}

function instantFromKolkataLocal(value) {
  if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(value)) {
    throw new Error('Discharge date and time are invalid.');
  }
  return new Date(`${value}:00+05:30`).toISOString();
}

function formatClearanceTime(value) {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  const dateLabel = date.toLocaleDateString('en-GB', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  });
  const timeLabel = date.toLocaleTimeString('en-US', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  });
  return `${dateLabel} · ${timeLabel}`;
}

function formatCurrency(value) {
  if (value == null || !Number.isFinite(Number(value))) return '—';
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(Number(value));
}

function getPaymentStatus(billing) {
  const outstanding = billing?.outstandingAmount == null
    ? Number.NaN
    : Number(billing.outstandingAmount);
  const paid = billing?.totalPaid == null ? Number.NaN : Number(billing.totalPaid);
  if (Number.isFinite(outstanding) && Number.isFinite(paid)) {
    if (outstanding <= 0) return 'Paid';
    if (paid > 0) return 'Partially paid';
    return 'Due';
  }
  return billing?.status?.replaceAll('_', ' ') || 'Not available';
}

export function IPDDischargeForm({
  sessionRole,
  initialAdmission = null,
  initialPatient = null,
  onCancel = () => {},
  onSubmit = () => {},
  onRefresh = () => {},
  onToast = () => {},
  onOpenBilling,
}) {
  const [admissionId, setAdmissionId] = useState(() => initialAdmission?.id ?? '');
  const [activeAdmission, setActiveAdmission] = useState(initialAdmission);
  const [assignment, setAssignment] = useState(null);
  const [bed, setBed] = useState(null);
  const [effectiveDischargeAt, setEffectiveDischargeAt] = useState(localDischargeTime);
  const [dischargeType, setDischargeType] = useState('');
  const [dischargeReason, setDischargeReason] = useState('');
  const [handoverReceivedBy, setHandoverReceivedBy] = useState('');
  const [handoverRelationship, setHandoverRelationship] = useState('');
  const [handoverContactNumber, setHandoverContactNumber] = useState('');
  const [workflow, setWorkflow] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const medicalClearance = workflow?.medicalClearance;
  const billingClearance = workflow?.billingClearance;
  const paymentStatusLabel = getPaymentStatus(billingClearance);
  const medicalStatus = medicalClearance?.status;
  const auth = sessionRole ? getSessionManager(sessionRole).getAuth() : null;
  const currentStaff = auth?.user;
  const currentStaffName = [
    currentStaff?.firstName,
    currentStaff?.middleName,
    currentStaff?.lastName,
  ].filter(Boolean).join(' ') || 'Not available';
  const currentStaffRole = (auth?.selectedRole || sessionRole || '')
    .split('_')
    .map((part) => part.charAt(0) + part.slice(1).toLowerCase())
    .join(' ') || 'Not available';
  const attendingDoctorName = activeAdmission?.attendingDoctorName
    || (medicalClearance?.authorizationType === 'TREATING_DOCTOR'
      ? medicalClearance.doctorName
      : '');
  const clearanceRecordedAt = formatClearanceTime(medicalClearance?.decidedAt);
  const medicalStatusLabel = medicalStatus === 'APPROVED'
    ? 'Cleared'
    : medicalStatus === 'REJECTED'
      ? 'Rejected'
      : medicalStatus === 'PENDING'
        ? 'Pending'
        : 'Not available';
  const clearanceDescription = medicalStatus === 'APPROVED'
    ? 'A treating or authorized covering doctor approved this patient for discharge.'
    : medicalStatus === 'REJECTED'
      ? medicalClearance?.reason || 'Medical clearance requires further review.'
      : medicalStatus === 'PENDING'
        ? medicalClearance?.reason || 'A treating or authorized covering doctor must record clearance.'
        : 'Clearance details will appear after the discharge draft is created.';

  function handleAdmissionSelection({ admission }) {
    setActiveAdmission(admission);
    setAdmissionId(admission?.id ?? '');
    setAssignment(null);
    setBed(null);
    setWorkflow(null);
    setEffectiveDischargeAt(localDischargeTime());
    setDischargeType('');
    setDischargeReason('');
    setHandoverReceivedBy('');
    setHandoverRelationship('');
    setHandoverContactNumber('');
    setError('');
  }

  useEffect(() => {
    let active = true;
    if (!admissionId) return () => { active = false; };
    fetchActiveBedAssignment(admissionId, sessionRole).then(async (activeAssignment) => {
      if (!active) return;
      setAssignment(activeAssignment);
      if (activeAssignment?.bedId) setBed(await fetchBed(activeAssignment.bedId, sessionRole));
    }).catch((requestError) => {
      if (active) setError(requestError.message || 'Admission placement could not be loaded.');
    });
    return () => { active = false; };
  }, [admissionId, sessionRole]);

  useEffect(() => {
    let active = true;
    if (!admissionId) {
      return () => {
        active = false;
      };
    }

    async function loadWorkflow() {
      try {
        const currentWorkflow = await fetchDischargeWorkflow(admissionId, sessionRole);
        if (active) {
          setWorkflow(currentWorkflow);
          setDischargeType(currentWorkflow.discharge?.dischargeType || '');
          setDischargeReason(currentWorkflow.discharge?.dischargeReason || '');
          setHandoverReceivedBy(currentWorkflow.discharge?.handoverReceivedBy || '');
          setHandoverRelationship(currentWorkflow.discharge?.handoverRelationship || '');
          setHandoverContactNumber(currentWorkflow.discharge?.handoverContactNumber || '');
          if (currentWorkflow.discharge?.effectiveDischargeAt) {
            setEffectiveDischargeAt(localDateTimeFromInstant(currentWorkflow.discharge.effectiveDischargeAt));
          }
        }
      } catch (requestError) {
        if (active && !/discharge not found/i.test(requestError.message || '')) {
          setError(requestError.message || 'Discharge workflow could not be loaded.');
        }
        if (active) setWorkflow(null);
      }
    }

    loadWorkflow();
    return () => {
      active = false;
    };
  }, [admissionId, sessionRole]);

  async function handleCreateDraft(event) {
    event.preventDefault();
    if (!admissionId || submitting) return;
    if (!effectiveDischargeAt || !dischargeType || !dischargeReason.trim()
      || !handoverReceivedBy.trim() || !handoverRelationship || !handoverContactNumber.trim()) {
      setError('Complete all required discharge and handover details before creating a draft.');
      return;
    }
    setError('');
    setSubmitting(true);
    try {
      const currentAdmissions = await fetchAdmissions({ status: 'ADMITTED' }, sessionRole);
      if (!currentAdmissions.some((admission) => admission.id === admissionId)) {
        throw new Error('This admission is no longer active.');
      }
      await createDischarge(admissionId, {
        dischargeType,
        dischargeReason: dischargeReason.trim(),
        handoverReceivedBy: handoverReceivedBy.trim(),
        handoverRelationship,
        handoverContactNumber: handoverContactNumber.trim(),
        effectiveDischargeAt: instantFromKolkataLocal(effectiveDischargeAt),
      }, ...(sessionRole ? [sessionRole] : []));
      setWorkflow(await fetchDischargeWorkflow(
        admissionId,
        ...(sessionRole ? [sessionRole] : []),
      ));
      onToast('Discharge draft created.');
    } catch (requestError) {
      setError(requestError.message || 'Discharge draft could not be created.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleFinalize() {
    if (submitting || !workflow?.finalizationEligible || !workflow?.discharge?.id) return;
    setSubmitting(true);
    setError('');
    try {
      const finalized = await finalizeDischarge(
        workflow.discharge.id,
        ...(sessionRole ? [sessionRole] : []),
      );
      onRefresh();
      onSubmit(finalized);
    } catch (requestError) {
      setError(requestError.message || 'Discharge could not be finalized.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="ipd-admission-drawer-backdrop" onClick={onCancel}>
      <div
        className="ipd-admission-drawer ipd-discharge-modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ipd-discharge-title"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="ipd-modal-header">
          <div className="ipd-modal-title-group">
            <span className="ipd-modal-icon"><BedDouble size={18} /></span>
            <div>
              <h3 id="ipd-discharge-title" className="ipd-modal-title">Discharge patient</h3>
            </div>
          </div>
          <button type="button" className="ipd-modal-close" aria-label="Close" onClick={onCancel}><X size={16} /></button>
        </div>

        <form className="ipd-modal-body ipd-discharge-modal-body" onSubmit={handleCreateDraft}>
          <IPDPatientAdmissionFields
            sessionRole={sessionRole}
            initialAdmission={initialAdmission}
            initialPatient={initialPatient}
            onSelectionChange={handleAdmissionSelection}
          />
          {activeAdmission && bed && (
            <dl className="ipd-discharge-location-grid">
              <div><dt>Ward</dt><dd>{bed.wardName || bed.wardId}</dd></div>
              <div><dt>Room</dt><dd>{bed.roomNumber || bed.roomId}</dd></div>
              <div><dt>Bed</dt><dd>{bed.bedNumber || bed.id}</dd></div>
            </dl>
          )}

          <section className="ipd-discharge-form" role="region" aria-labelledby="ipd-discharge-details-title">
            <h4 id="ipd-discharge-details-title">Discharge details</h4>
            <div className="ipd-discharge-field">
              <label htmlFor="discharge-date">Discharge date <span aria-hidden="true">*</span></label>
              <input
                id="discharge-date"
                type="date"
                required
                value={effectiveDischargeAt.slice(0, 10)}
                onChange={(event) => setEffectiveDischargeAt((current) => `${event.target.value}T${current.slice(11, 16)}`)}
              />
            </div>
            <div className="ipd-discharge-field">
              <label htmlFor="discharge-time">Discharge time <span aria-hidden="true">*</span></label>
              <input
                id="discharge-time"
                type="time"
                required
                value={effectiveDischargeAt.slice(11, 16)}
                onChange={(event) => setEffectiveDischargeAt((current) => `${current.slice(0, 10)}T${event.target.value}`)}
              />
            </div>
            <div className="ipd-discharge-field">
              <label htmlFor="discharge-type">Discharge type <span aria-hidden="true">*</span></label>
              <select
                id="discharge-type"
                required
                value={dischargeType}
                onChange={(event) => setDischargeType(event.target.value)}
              >
                <option value="">Select discharge type</option>
                <option value="NORMAL">Normal Discharge</option>
                <option value="DOR">Discharge on Request (DOR)</option>
                <option value="DAMA_LAMA">Against Medical Advice (DAMA/LAMA)</option>
                <option value="REFERRED_TO_ANOTHER_HOSPITAL">Referred to Another Hospital</option>
                <option value="ABSCONDED">Absconded</option>
                <option value="DEATH">Death</option>
              </select>
            </div>
            <div className="ipd-discharge-field ipd-discharge-reason">
              <label htmlFor="discharge-reason">Discharge reason <span aria-hidden="true">*</span></label>
              <textarea
                id="discharge-reason"
                required
                maxLength={4000}
                value={dischargeReason}
                onChange={(event) => setDischargeReason(event.target.value)}
              />
            </div>
          </section>

          <section className="ipd-medical-clearance" aria-labelledby="ipd-medical-clearance-title">
            <div className="ipd-medical-clearance-header">
              <div className="ipd-medical-clearance-heading">
                <span className="ipd-medical-clearance-icon"><HeartPulse size={18} /></span>
                <div>
                  <div className="ipd-medical-clearance-title-row">
                    <span>04</span>
                    <h4 id="ipd-medical-clearance-title">Medical clearance</h4>
                  </div>
                  <p>Clinical authorization is recorded by the treating or authorized covering doctor.</p>
                </div>
              </div>
              <span className={`ipd-medical-clearance-status ${medicalStatus === 'APPROVED' ? 'is-cleared' : medicalStatus === 'REJECTED' ? 'is-rejected' : 'is-pending'}`}>
                <span />
                {medicalStatusLabel}
              </span>
            </div>
            <div className={`ipd-medical-clearance-record ${medicalStatus === 'APPROVED' ? 'is-cleared' : ''}`}>
              <span className="ipd-medical-clearance-check"><CircleCheck size={20} /></span>
              <div className="ipd-medical-clearance-content">
                <strong>
                  {medicalStatus === 'APPROVED'
                    ? 'Medical clearance recorded'
                    : medicalStatus === 'REJECTED'
                      ? 'Medical clearance requires review'
                      : medicalStatus === 'PENDING'
                        ? 'Medical clearance pending'
                        : 'Medical clearance not loaded'}
                </strong>
                <p>{clearanceDescription}</p>
                <div className="ipd-medical-clearance-meta">
                  <span><small>ATTENDING DOCTOR</small><strong>{attendingDoctorName || '—'}</strong></span>
                  <span><small>CLEARANCE BY</small><strong>{medicalClearance?.doctorName || '—'}</strong></span>
                  <span><small>RECORDED</small><strong>{clearanceRecordedAt || '—'}</strong></span>
                </div>
              </div>
              <span className="ipd-medical-clearance-shield" aria-label="Clinical authorization">
                <ShieldCheck size={18} />
              </span>
            </div>
          </section>

          <section className="ipd-financial-verification" aria-labelledby="ipd-financial-verification-title">
            <header className="ipd-financial-verification-header">
              <div className="ipd-medical-clearance-heading">
                <span className="ipd-financial-verification-icon"><WalletCards size={18} /></span>
                <div>
                  <div className="ipd-medical-clearance-title-row">
                    <span>05</span>
                    <h4 id="ipd-financial-verification-title">Financial verification</h4>
                  </div>
                  <p>Read-only admission summary from the IPD billing ledger.</p>
                </div>
              </div>
              <span className={`ipd-financial-status ${paymentStatusLabel === 'Paid' ? 'is-paid' : paymentStatusLabel === 'Partially paid' ? 'is-partial' : ''}`}>
                <span />
                {paymentStatusLabel}
              </span>
            </header>
            <div className="ipd-financial-verification-body">
              <div className="ipd-financial-summary">
                <div className="ipd-financial-outstanding">
                  <span>OUTSTANDING AMOUNT</span>
                  <strong>{formatCurrency(billingClearance?.outstandingAmount)}</strong>
                </div>
                <dl className="ipd-financial-breakdown">
                  <div><dt>Total charges</dt><dd>{formatCurrency(billingClearance?.totalIpdBill)}</dd></div>
                  <div><dt>Discount</dt><dd>{formatCurrency(null)}</dd></div>
                  <div><dt>Applicable tax</dt><dd>{formatCurrency(null)}</dd></div>
                  <div><dt>Payments received</dt><dd>{formatCurrency(billingClearance?.totalPaid)}</dd></div>
                  <div><dt>Advance <small>Included in payments</small></dt><dd>{formatCurrency(null)}</dd></div>
                  <div><dt>Refunds</dt><dd>{formatCurrency(null)}</dd></div>
                </dl>
                {onOpenBilling && (
                  <div className="ipd-financial-actions">
                    <button type="button" onClick={onOpenBilling}>View full bill <ArrowRight size={14} /></button>
                    <button type="button" onClick={onOpenBilling}><History size={14} /> Payment history <ArrowRight size={14} /></button>
                  </div>
                )}
              </div>
              <aside className="ipd-financial-notice">
                <Info size={15} />
                <p>Outstanding balance does not automatically block clinical discharge. Follow the hospital’s authorized financial exception policy.</p>
              </aside>
            </div>
          </section>

          <section className="ipd-handover-information" aria-labelledby="ipd-handover-title">
            <header className="ipd-handover-header">
              <h4 id="ipd-handover-title">Handover information</h4>
              <span className={currentStaff?.id ? 'is-verified' : ''}>
                {currentStaff?.id ? 'STAFF IDENTITY VERIFIED' : 'IDENTITY UNAVAILABLE'}
              </span>
            </header>
            <div className="ipd-handover-staff">
              <span>Handed over by</span>
              <strong>{currentStaffName} · {currentStaffRole}</strong>
            </div>
            <div className="ipd-handover-fields">
              <div className="ipd-discharge-field">
                <label htmlFor="handover-received-by">Received by <span aria-hidden="true">*</span></label>
                <input
                  id="handover-received-by"
                  required
                  maxLength={200}
                  value={handoverReceivedBy}
                  onChange={(event) => setHandoverReceivedBy(event.target.value)}
                />
              </div>
              <div className="ipd-discharge-field">
                <label htmlFor="handover-relationship">Relationship <span aria-hidden="true">*</span></label>
                <select
                  id="handover-relationship"
                  required
                  value={handoverRelationship}
                  onChange={(event) => setHandoverRelationship(event.target.value)}
                >
                  <option value="">Select relationship</option>
                  <option value="SELF">Self</option>
                  <option value="SPOUSE">Spouse</option>
                  <option value="PARENT">Parent</option>
                  <option value="CHILD">Child</option>
                  <option value="SIBLING">Sibling</option>
                  <option value="RELATIVE">Relative</option>
                  <option value="FRIEND">Friend</option>
                  <option value="OTHER">Other</option>
                </select>
              </div>
              <div className="ipd-discharge-field">
                <label htmlFor="handover-contact-number">Contact number <span aria-hidden="true">*</span></label>
                <input
                  id="handover-contact-number"
                  type="tel"
                  required
                  maxLength={30}
                  value={handoverContactNumber}
                  onChange={(event) => setHandoverContactNumber(event.target.value)}
                />
              </div>
            </div>
          </section>

          {error && <div role="alert">{error}</div>}
          {workflow?.blockers?.length > 0 && (
            <div className="ipd-discharge-blockers" role="alert">
              <strong>Discharge blocked</strong>
              <ul>
                {workflow.blockers.map((blocker) => (
                  <li key={blocker}>
                    {blocker === 'IPD_MEDICAL_CLEARANCE_REQUIRED'
                      ? 'Medical clearance is required.'
                      : blocker === 'IPD_BILLING_SETTLEMENT_REQUIRED'
                        ? 'Billing must be reconciled and fully settled.'
                        : blocker === 'ACTIVE_OCCUPIED_BED_REQUIRED'
                          ? 'An active occupied bed assignment is required.'
                          : blocker.replaceAll('_', ' ').toLowerCase()}
                  </li>
                ))}
              </ul>
            </div>
          )}
          <div className="ipd-modal-footer">
            <button type="button" className="ipd-btn-secondary" onClick={onCancel}>Cancel</button>
            <button type="submit" className="ipd-btn-primary" disabled={!admissionId || submitting}>
              <LogOut size={15} /> Create discharge draft
            </button>
            {workflow?.finalizationEligible && workflow.discharge?.id && (
              <button type="button" className="ipd-btn-primary" onClick={handleFinalize} disabled={submitting}>
                Complete Discharge
              </button>
            )}
          </div>
        </form>
      </div>
    </div>
  );
}

export default IPDDischargeForm;
