import { useRef, useMemo, useState, useEffect } from 'react';
import {
  Check,
  Siren,
  UserPlus,
  ArrowLeft,
  ArrowRight,
  AlertCircle,
  LockKeyhole,
  ShieldCheck,
} from 'lucide-react';

import { StepRail } from './step-rail';
import { DocumentPreviewDialog } from './fields';
import { StandardStepPanel } from './standard-panels';
import { EmergencyStepPanel } from './emergency-panels';
import { pad2, formatDateValue, formatTimeOfDay } from '../../lib/format';
import {
  INITIAL_FORM,
  STANDARD_STEPS,
  EMERGENCY_STEPS,
  documentFileError,
  MAX_DOCUMENT_COUNT,
} from './definitions';
import {
  registerPatient,
  fetchGenderMasters,
  fetchBloodGroupMasters,
  fetchPatientMobileDuplicate,
} from '../../lib/patients/service';
import {
  normalizeMobile,
  calculateAgeFromDob,
  buildRegistrationPayload,
  validateRegistrationForm,
  EMERGENCY_CONSENT_STATUSES,
  toUiPatientFromRegistration,
} from '../../lib/patients/mappers';

export function RegistrationWorkspace({ mode, onCancel, onRegister, onToast }) {
  const emergency = mode === 'emergency';
  const steps = emergency ? EMERGENCY_STEPS : STANDARD_STEPS;
  const [stepIndex, setStepIndex] = useState(0);
  const [maxStep, setMaxStep] = useState(0);
  const [form, setForm] = useState({ ...INITIAL_FORM });
  const [errors, setErrors] = useState({});
  const [banner, setBanner] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState(null);
  const [genderMasters, setGenderMasters] = useState([]);
  const [bloodGroupMasters, setBloodGroupMasters] = useState([]);
  const [mastersLoading, setMastersLoading] = useState(true);
  const [mastersError, setMastersError] = useState('');
  const [mastersReloadKey, setMastersReloadKey] = useState(0);
  const [documents, setDocuments] = useState([]);
  const [documentErrors, setDocumentErrors] = useState([]);
  const [previewDocument, setPreviewDocument] = useState(null);
  const [mobileCheck, setMobileCheck] = useState({
    pending: false,
    message: '',
    warn: false,
  });
  const [idempotencyKey, setIdempotencyKey] = useState(
    () => globalThis.crypto?.randomUUID?.() ?? `patient-${Date.now()}`
  );
  const objectUrls = useRef(/* @__PURE__ */ new Set());
  const mobileCheckSequence = useRef(0);
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setMastersLoading(true);
    Promise.all([
      fetchGenderMasters({ signal: controller.signal }),
      fetchBloodGroupMasters({ signal: controller.signal }),
    ])
      .then(([genders, groups]) => {
        if (!active) return;
        setGenderMasters(genders);
        setBloodGroupMasters(groups);
        setMastersError('');
      })
      .catch((failure) => {
        if (!active || failure?.name === 'AbortError') return;
        setMastersError(failure?.message || 'Gender and blood group options could not be loaded.');
      })
      .finally(() => {
        if (active) setMastersLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [mastersReloadKey]);
  useEffect(
    () => () => {
      const urls = objectUrls.current;
      if (typeof URL.revokeObjectURL === 'function') {
        urls.forEach((url) => URL.revokeObjectURL(url));
      }
      urls.clear();
    },
    []
  );
  const step = steps[stepIndex];
  const isLastStep = stepIndex === steps.length - 1;
  function scrollToTop() {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }
  function setField(name, value) {
    setForm((current) => {
      const next = { ...current, [name]: value };
      if (name === 'identity' && value === 'unknown') {
        next.firstName = '';
        next.middleName = '';
        next.lastName = '';
      }
      return next;
    });
    setErrors((current) => {
      if (!(name in current)) return current;
      const next = { ...current };
      delete next[name];
      return next;
    });
    setBanner('');
    if (name === 'mobile') {
      mobileCheckSequence.current += 1;
      setMobileCheck({ pending: false, message: '', warn: false });
    }
  }
  function revokeUrl(url) {
    if (!url) return;
    if (objectUrls.current.delete(url) && typeof URL.revokeObjectURL === 'function') {
      URL.revokeObjectURL(url);
    }
  }
  function addDocuments(files) {
    const next = [...documents];
    const nextErrors = [];
    files.forEach((file) => {
      const fileError = documentFileError(file);
      if (fileError) {
        nextErrors.push(`${file.name}: ${fileError}`);
        return;
      }
      const duplicate = next.some(
        (document) =>
          document.file.name === file.name &&
          document.file.size === file.size &&
          document.file.lastModified === file.lastModified
      );
      if (duplicate) {
        nextErrors.push(`${file.name}: this file is already attached.`);
        return;
      }
      if (next.length >= MAX_DOCUMENT_COUNT) {
        nextErrors.push(`${file.name}: no more than ${MAX_DOCUMENT_COUNT} files can be attached.`);
        return;
      }
      const previewUrl = typeof URL.createObjectURL === 'function' ? URL.createObjectURL(file) : '';
      if (previewUrl) objectUrls.current.add(previewUrl);
      next.push({
        id: `${file.name}:${file.size}:${file.lastModified}`,
        file,
        previewUrl,
      });
    });
    setDocuments(next);
    setDocumentErrors(nextErrors);
    setBanner('');
  }
  function removeDocument(documentId) {
    const target = documents.find((document) => document.id === documentId);
    if (target) revokeUrl(target.previewUrl);
    setDocuments((current) => current.filter((document) => document.id !== documentId));
    setPreviewDocument((current) => (current?.id === documentId ? null : current));
  }
  function clearDocuments() {
    documents.forEach((document) => revokeUrl(document.previewUrl));
    setDocuments([]);
    setDocumentErrors([]);
    setPreviewDocument(null);
  }
  async function handleMobileBlur() {
    const sequence = ++mobileCheckSequence.current;
    const mobileNumber = normalizeMobile(form.mobile, form.country);
    setMobileCheck({ pending: false, message: '', warn: false });
    if (emergency || !mobileNumber) return;
    setMobileCheck({ pending: true, message: '', warn: false });
    try {
      const duplicate = await fetchPatientMobileDuplicate(mobileNumber);
      if (sequence !== mobileCheckSequence.current) return;
      setMobileCheck(
        duplicate
          ? {
              pending: false,
              warn: true,
              message:
                'A patient record already uses this mobile number. Continue only if this is a different person.',
            }
          : { pending: false, message: '', warn: false }
      );
    } catch {
      if (sequence !== mobileCheckSequence.current) return;
      setMobileCheck({
        pending: false,
        warn: true,
        message: 'This mobile number could not be checked. You can still continue.',
      });
    }
  }
  function stepErrorsFor(index) {
    const target = steps[index];
    if (emergency) {
      if (target.id !== 'consent') return {};
      const next = {};
      if (!EMERGENCY_CONSENT_STATUSES.includes(form.consentStatus)) {
        next.consentStatus = 'Select the consent status.';
      }
      if (form.consentStatus === 'Unavailable' && !form.consentReason.trim()) {
        next.consentReason = 'Document why consent is unavailable.';
      }
      return next;
    }
    const all = validateRegistrationForm(form, {
      genderMasters,
      bloodGroupMasters,
      hasIdProofDocument: documents.length > 0,
    });
    return Object.fromEntries(
      Object.entries(all).filter(([field]) => target.fields.includes(field))
    );
  }
  function handleNext() {
    const target = steps[stepIndex];
    const stepErrors = stepErrorsFor(stepIndex);
    setErrors((current) => {
      const next = { ...current };
      target.fields.forEach((field) => delete next[field]);
      return { ...next, ...stepErrors };
    });
    if (Object.keys(stepErrors).length > 0) {
      setBanner('Please correct the highlighted fields to continue.');
      return;
    }
    setBanner('');
    const nextIndex = Math.min(stepIndex + 1, steps.length - 1);
    setStepIndex(nextIndex);
    setMaxStep((current) => Math.max(current, nextIndex));
    scrollToTop();
  }
  function handleBack() {
    if (stepIndex === 0 || submitting) return;
    setBanner('');
    setStepIndex(stepIndex - 1);
    scrollToTop();
  }
  function jumpToStep(index) {
    if (index < 0 || index > maxStep || index === stepIndex) return;
    setBanner('');
    setStepIndex(index);
    scrollToTop();
  }
  async function handleRegister() {
    if (submitting) return;
    if (!emergency) {
      const all = validateRegistrationForm(form, {
        genderMasters,
        bloodGroupMasters,
        hasIdProofDocument: documents.length > 0,
      });
      if (Object.keys(all).length > 0) {
        setErrors(all);
        const targetIndex = steps.findIndex((target) => target.fields.some((field) => all[field]));
        if (targetIndex >= 0 && targetIndex !== stepIndex) {
          setStepIndex(targetIndex);
          setBanner('Some details need attention before this patient can be registered.');
          scrollToTop();
        } else {
          setBanner('Please correct the highlighted fields to register the patient.');
        }
        return;
      }
    } else {
      const consentIndex = steps.findIndex((target) => target.id === 'consent');
      const consentErrors = stepErrorsFor(consentIndex);
      if (Object.keys(consentErrors).length > 0) {
        setErrors(consentErrors);
        if (consentIndex !== stepIndex) {
          setStepIndex(consentIndex);
          setBanner('Consent status is required before registering an emergency patient.');
          scrollToTop();
        } else {
          setBanner('Please correct the highlighted fields to register the patient.');
        }
        return;
      }
    }
    setSubmitting(true);
    setBanner('');
    try {
      const payload = buildRegistrationPayload(form, {
        mode: emergency ? 'emergency' : 'normal',
        genderMasters,
        bloodGroupMasters,
        hasIdProofDocument: documents.length > 0,
      });
      payload.idProofType = form.idType || '';
      const registration = await registerPatient(
        payload,
        documents.map((document) => document.file),
        idempotencyKey
      );
      const patient = toUiPatientFromRegistration(registration, emergency ? 'emergency' : 'normal');
      const nextResult = {
        patient,
        registration,
        uhid: registration.uhid || patient.id,
        warnings: registration.registrationWarnings ?? [],
        registeredAt: registration.createdAt || /* @__PURE__ */ new Date().toISOString(),
        documentCount: documents.length,
      };
      clearDocuments();
      setResult(nextResult);
      onToast?.(`Patient registered successfully. UHID: ${registration.uhid || patient.id}`);
      scrollToTop();
    } catch (failure) {
      setBanner(
        failure instanceof Error && failure.message
          ? failure.message
          : 'Patient registration failed. Please try again.'
      );
    } finally {
      setSubmitting(false);
    }
  }
  function registerAnother() {
    clearDocuments();
    setForm({ ...INITIAL_FORM });
    setStepIndex(0);
    setMaxStep(0);
    setErrors({});
    setBanner('');
    setMobileCheck({ pending: false, message: '', warn: false });
    setResult(null);
    mobileCheckSequence.current += 1;
    setIdempotencyKey(globalThis.crypto?.randomUUID?.() ?? `patient-${Date.now()}`);
    scrollToTop();
  }
  const draft = useMemo(() => {
    const fullName = [form.firstName, form.middleName, form.lastName]
      .map((part) => part.trim())
      .filter(Boolean)
      .join(' ');
    if (emergency) {
      const ageFromDob = form.dob ? calculateAgeFromDob(form.dob) : '\u2014';
      return [
        {
          label: 'Patient',
          value: form.identity === 'unknown' ? 'Unknown patient' : fullName || '\u2014',
        },
        {
          label: 'Age',
          value: form.age
            ? `${form.age} yrs`
            : ageFromDob === '\u2014'
              ? '\u2014'
              : `${ageFromDob} yrs`,
        },
        { label: 'Attendant', value: form.attendantName || '\u2014' },
        { label: 'Consent', value: form.consentStatus || '\u2014' },
        {
          label: 'Documents',
          value: `${documents.length} attached${form.idType ? ` · ${form.idType}` : ''}`,
        },
      ];
    }
    return [
      { label: 'Patient', value: fullName || '\u2014' },
      { label: 'Date of birth', value: form.dob ? formatDateValue(form.dob) : '\u2014' },
      { label: 'Mobile', value: form.mobile ? `+91 ${form.mobile}` : '\u2014' },
      {
        label: 'Documents',
        value: `${documents.length} attached${form.idType ? ` · ${form.idType}` : ''}`,
      },
    ];
  }, [form, documents.length, emergency]);
  const ctx = {
    mode,
    form,
    errors,
    setField,
    genderMasters,
    bloodGroupMasters,
    documents,
    documentErrors,
    addDocuments,
    removeDocument,
    viewDocument: setPreviewDocument,
    mobileCheck,
    onMobileBlur: handleMobileBlur,
    onEditStep: (targetId) => {
      const index = steps.findIndex((target) => target.id === targetId);
      if (index >= 0) jumpToStep(index);
    },
  };
  if (result) {
    return (
      <div className="patient-registry">
        <main className="mx-auto w-full max-w-[1440px] px-10 pb-16 pt-10">
          <div className="mx-auto w-full max-w-[760px]">
            <div className="panel overflow-hidden">
              <div className="flex flex-col items-center px-10 pb-9 pt-12 text-center">
                <span className="animate-pop grid size-16 place-items-center rounded-full bg-brand-tint text-brand">
                  <Check size={30} strokeWidth={2.6} aria-hidden="true" />
                </span>
                <p className="eyebrow mt-6">Registration complete</p>
                <h1 className="mt-2.5 text-[30px] font-semibold leading-tight tracking-[-0.03em] text-ink">
                  {result.patient.name} is registered
                </h1>
                <p className="mt-2 text-[14px] text-ink-soft">
                  {emergency
                    ? 'Emergency patient record created. Details can be completed later.'
                    : 'The patient record is created and ready for the next visit.'}
                </p>
                <div className="mt-7 flex items-center gap-3 rounded-xl border border-brand-line bg-brand-wash px-5 py-3.5">
                  <span className="eyebrow">Patient ID</span>
                  <span className="font-mono text-[20px] font-semibold tracking-[0.02em] text-brand">
                    {result.uhid}
                  </span>
                </div>
                <dl className="mt-8 grid w-full grid-cols-3 gap-px overflow-hidden rounded-xl border border-line-soft bg-line-soft text-left">
                  <div className="bg-surface px-5 py-4">
                    <dt className="eyebrow">Intake</dt>
                    <dd className="mt-1.5 text-[13.5px] font-medium text-ink">
                      {emergency ? 'Emergency registration' : 'Standard registration'}
                    </dd>
                  </div>
                  <div className="bg-surface px-5 py-4">
                    <dt className="eyebrow">Registered at</dt>
                    <dd className="mt-1.5 font-mono text-[13px] text-ink">
                      {formatTimeOfDay(result.registeredAt)}
                    </dd>
                  </div>
                  <div className="bg-surface px-5 py-4">
                    <dt className="eyebrow">ID documents</dt>
                    <dd className="mt-1.5 text-[13.5px] font-medium text-ink">
                      {result.documentCount > 0
                        ? `${result.documentCount} attached`
                        : 'None attached'}
                    </dd>
                  </div>
                </dl>
                {result.warnings.length > 0 && (
                  <div
                    role="alert"
                    className="mt-6 w-full rounded-xl border border-signal-line bg-signal-tint px-4 py-3.5 text-left"
                  >
                    <p className="flex items-center gap-2 text-[13px] font-semibold text-signal-strong">
                      <AlertCircle size={15} aria-hidden="true" />
                      Some linked details need attention
                    </p>
                    <ul className="mt-2 grid list-disc gap-1 pl-5 text-[12.5px] leading-relaxed text-signal-strong">
                      {result.warnings.map((warning) => (
                        <li key={warning}>{warning}</li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
              <div className="flex items-center justify-between gap-4 border-t border-line-soft bg-mist px-8 py-5">
                <button type="button" className="btn btn-outline" onClick={registerAnother}>
                  Register another patient
                </button>
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => onRegister?.(result.patient)}
                >
                  Go to patient records
                  <ArrowRight size={15} aria-hidden="true" />
                </button>
              </div>
            </div>
            <p className="mt-4 flex items-center justify-center gap-2 text-[12px] text-ink-faint">
              <ShieldCheck size={14} className="text-brand" aria-hidden="true" />
              Access to the new record is logged against your staff account.
            </p>
          </div>
        </main>
      </div>
    );
  }
  const HeaderIcon = emergency ? Siren : UserPlus;
  return (
    <div className="patient-registry">
      <main className="patient-registration-main mx-auto w-full max-w-[1440px] px-10 pb-16 pt-8">
        <div className="flex items-end justify-between gap-8">
          <div>
            <button type="button" onClick={onCancel} className="back-link">
              <ArrowLeft size={14} aria-hidden="true" />
              Patient records
            </button>
            <div className="mt-4 flex items-center gap-4">
              <span
                className={`grid size-12 shrink-0 place-items-center rounded-xl border ${emergency ? 'border-signal-line bg-signal-tint text-signal-strong' : 'border-brand-line bg-brand-tint text-brand'}`}
              >
                <HeaderIcon size={21} aria-hidden="true" />
              </span>
              <div>
                <h1 className="text-[30px] font-semibold leading-[1.1] tracking-[-0.03em] text-ink">
                  {emergency ? 'Emergency registration' : 'New patient registration'}
                </h1>
                <p className="mt-1 text-[14px] text-ink-soft">
                  {emergency
                    ? 'Fast-track intake for urgent care. Only the essentials are required.'
                    : 'Complete the intake in guided steps. You can go back and edit any step before registering.'}
                </p>
              </div>
            </div>
          </div>
          <div className="flex shrink-0 items-center gap-2.5 pb-1.5">
            <span className={`pill ${emergency ? 'pill-signal' : 'pill-active'}`}>
              <i aria-hidden="true" />
              {emergency ? 'Emergency intake' : 'Standard intake'}
            </span>
            <span className="flex items-center gap-1.5 rounded-full border border-line bg-surface px-3 py-1.5 text-[11.5px] font-medium text-ink-soft">
              Step {stepIndex + 1} of {steps.length}
            </span>
          </div>
        </div>

        <div className="patient-registration-layout mt-7 grid grid-cols-[260px_minmax(0,1fr)] items-start gap-6">
          <StepRail
            steps={steps}
            currentIndex={stepIndex}
            maxStep={maxStep}
            onJump={jumpToStep}
            draft={draft}
          />

          <section className="registration-form-panel panel relative" aria-label="Registration form">
            <div
              aria-hidden="true"
              className="absolute inset-x-0 top-0 h-[3px] overflow-hidden rounded-t-[13px] bg-line-soft"
            >
              <div
                className="h-full bg-brand transition-[width] duration-300"
                style={{ width: `${((stepIndex + 1) / steps.length) * 100}%` }}
              />
            </div>

            <div className="registration-panel-heading border-b border-line-soft px-8 pb-6 pt-8">
              <p className="eyebrow">
                Step {pad2(stepIndex + 1)} of {pad2(steps.length)} ·{' '}
                {emergency ? 'Emergency' : 'Standard'} registration
              </p>
              <h2 className="mt-2 text-[24px] font-semibold leading-tight tracking-[-0.02em] text-ink">
                {step.title}
              </h2>
              <p className="mt-1.5 max-w-[660px] text-[13.5px] leading-relaxed text-ink-soft">
                {step.description}
              </p>
            </div>

            <div className="px-8 py-7">
              {emergency && (
                <div className="mb-6 flex items-start gap-3 rounded-xl border border-signal-line bg-signal-tint px-4 py-3">
                  <Siren
                    size={16}
                    aria-hidden="true"
                    className="mt-0.5 shrink-0 text-signal-strong"
                  />
                  <p className="text-[12.5px] leading-relaxed text-signal-strong">
                    <span className="font-semibold">Emergency workflow.</span> Missing information
                    or ID proof will not block registration. Unknown patients receive a temporary
                    identity.
                  </p>
                </div>
              )}

              {mastersError && (
                <div
                  role="alert"
                  className="mb-6 flex items-center justify-between gap-4 rounded-xl border border-signal-line bg-signal-tint px-4 py-3"
                >
                  <p className="flex items-center gap-2 text-[12.5px] font-medium text-signal-strong">
                    <AlertCircle size={15} aria-hidden="true" />
                    {mastersError}
                  </p>
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    onClick={() => setMastersReloadKey((key) => key + 1)}
                  >
                    Retry
                  </button>
                </div>
              )}

              {banner && (
                <div
                  role="alert"
                  className="mb-6 flex items-start gap-2.5 rounded-xl border border-signal-line bg-signal-tint px-4 py-3"
                >
                  <AlertCircle
                    size={16}
                    aria-hidden="true"
                    className="mt-0.5 shrink-0 text-signal-strong"
                  />
                  <p className="text-[13px] font-medium leading-relaxed text-signal-strong">
                    {banner}
                  </p>
                </div>
              )}

              {emergency ? (
                <EmergencyStepPanel stepId={step.id} ctx={ctx} />
              ) : (
                <StandardStepPanel stepId={step.id} ctx={ctx} />
              )}
            </div>

            <div className="patient-registration-actions flex items-center justify-between gap-4 border-t border-line-soft bg-mist px-8 py-5">
              <button type="button" onClick={onCancel} className="btn btn-ghost">
                Cancel
              </button>
              <div className="flex items-center gap-3">
                {stepIndex > 0 && (
                  <button
                    type="button"
                    className="btn btn-outline"
                    onClick={handleBack}
                    disabled={submitting}
                  >
                    <ArrowLeft size={15} aria-hidden="true" />
                    Back
                  </button>
                )}
                {isLastStep ? (
                  <button
                    type="button"
                    className={`btn ${emergency ? 'btn-signal-solid' : 'btn-primary'}`}
                    onClick={handleRegister}
                    disabled={submitting}
                  >
                    {submitting ? (
                      <>
                        <span className="spinner" aria-hidden="true" />
                        Registering patient…
                      </>
                    ) : (
                      <>
                        <ShieldCheck size={15} aria-hidden="true" />
                        {emergency ? 'Register emergency patient' : 'Register patient'}
                      </>
                    )}
                  </button>
                ) : (
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={handleNext}
                    disabled={mastersLoading}
                  >
                    Continue
                    <ArrowRight size={15} aria-hidden="true" />
                  </button>
                )}
              </div>
            </div>
          </section>
        </div>

        <p className="patient-registration-footnote mt-4 flex items-center gap-2 pl-[284px] text-[12px] text-ink-faint">
          <LockKeyhole size={13} aria-hidden="true" />
          Draft entries stay on this screen until registration is completed. Patient IDs are
          generated automatically.
        </p>
      </main>

      <DocumentPreviewDialog file={previewDocument} onClose={() => setPreviewDocument(null)} />
    </div>
  );
}
