'use strict';

import { useRef, useState, useEffect } from 'react';
import { X, Eye, Save, Pencil, EyeOff, RefreshCw, AlertCircle, ShieldCheck, CalendarPlus } from 'lucide-react';

import { StatusPill, PatientAvatar } from '../patient-bits';
import { formatPatientVisit } from '../../../services/patientMappers';
import { formatDateValue, formatMobileDisplay } from '../../lib/format';
import { GENDER_OPTIONS, BLOOD_GROUP_OPTIONS } from '../registration/definitions';
import { formatBookingDateTime } from '../../../../appointments/services/appointmentMappers';
import { initialsOf, genderLabel, bloodGroupLabel, calculateAgeFromDob } from '../../lib/patients/mappers';
import {
  fetchAppointmentList,
  fetchAppointmentPaymentHistory,
} from '../../../../appointments/services/appointmentApi';
import {
  updatePatient,
  fetchPatientProfile,
  fetchPatientDocuments,
  fetchPatientIdentifiers,
} from '../../lib/patients/service';

const CONTACT_LABELS = {
  MOBILE: 'Mobile number',
  ALTERNATE_MOBILE: 'Alternate number',
  EMAIL: 'Email address',
  ADDRESS: 'Address',
  EMERGENCY_CONTACT_NAME: 'Emergency contact',
  EMERGENCY_CONTACT_PHONE: 'Emergency phone',
  EMERGENCY_CONTACT_RELATIONSHIP: 'Relationship',
  EMERGENCY_ARRIVAL_TYPE: 'Arrival type',
  REGISTRATION_REMARKS: 'Registration remarks',
  CONSENT_STATUS: 'Consent status',
  CONSENT_EXCEPTION_REASON: 'Consent exception',
};
function contactLabel(type) {
  return CONTACT_LABELS[type] ?? type.replace(/_/g, ' ').toLowerCase();
}
function isPhoneLike(type) {
  return type.includes('PHONE') || type === 'MOBILE' || type === 'ALTERNATE_MOBILE';
}
function phoneText(value) {
  return /^[6-9]\d{9}$/.test(value) ? `+91 ${formatMobileDisplay(value)}` : value;
}
export function PatientProfileDrawer({ patientId, onClose, onUpdated, onBookAppointment, timeZone }) {
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [editing, setEditing] = useState(false);
  const [editForm, setEditForm] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState('');
  const [revealedIdentifiers, setRevealedIdentifiers] = useState(null);
  const [identifierRevealError, setIdentifierRevealError] = useState('');
  const [appointments, setAppointments] = useState([]);
  const [appointmentPayments, setAppointmentPayments] = useState({});
  const [documents, setDocuments] = useState([]);
  const closeRef = useRef(null);
  const isOpen = Boolean(patientId);
  useEffect(() => {
    if (!patientId) {
      setProfile(null);
      setError('');
      setLoading(false);
      return undefined;
    }
    let active = true;
    const controller = new AbortController();
    setProfile(null);
    setError('');
    setLoading(true);
    fetchPatientProfile(patientId, { signal: controller.signal })
      .then((result) => {
        if (active) {
          setProfile(result);
          setEditForm({
            firstName: result.patient.firstName || '',
            middleName: result.patient.middleName || '',
            lastName: result.patient.lastName || '',
            dateOfBirth: result.patient.dateOfBirth || '',
            genderId: result.patient.genderId || '',
            bloodGroupId: result.patient.bloodGroupId || '',
          });
          setRevealedIdentifiers(null);
          Promise.allSettled([
            fetchPatientDocuments(patientId, { signal: controller.signal }),
            fetchAppointmentList({ patientId, size: 100, signal: controller.signal }),
          ]).then(([documentsResult, appointmentsResult]) => {
            if (!active) return;
            setDocuments(documentsResult.status === 'fulfilled'
              ? (Array.isArray(documentsResult.value) ? documentsResult.value : [])
              : []);
            setAppointments(appointmentsResult.status === 'fulfilled'
              ? (appointmentsResult.value?.content ?? appointmentsResult.value ?? [])
              : []);
          });
        }
      })
      .catch((failure) => {
        if (!active || failure?.name === 'AbortError') return;
        setError(failure?.message || 'The patient record could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      controller.abort();
    };
  }, [patientId, reloadKey]);
  useEffect(() => {
    if (appointments.length === 0) {
      setAppointmentPayments({});
      return undefined;
    }
    let active = true;
    Promise.all(appointments.map(async (appointment) => {
      try {
        const history = await fetchAppointmentPaymentHistory(appointment.id);
        return [appointment.id, Array.isArray(history) ? history : history?.content ?? []];
      } catch {
        return [appointment.id, []];
      }
    })).then((entries) => {
      if (active) setAppointmentPayments(Object.fromEntries(entries));
    });
    return () => { active = false; };
  }, [appointments]);
  useEffect(() => {
    if (!isOpen) return undefined;
    const handleKey = (event) => {
      if (event.key === 'Escape') onClose();
    };
    document.addEventListener('keydown', handleKey);
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    closeRef.current?.focus();
    return () => {
      document.removeEventListener('keydown', handleKey);
      document.body.style.overflow = previousOverflow;
    };
  }, [isOpen, onClose]);
  async function saveIdentity(event) {
    event.preventDefault();
    if (!profile?.patient || !editForm || saving) return;
    const patient = profile.patient;
    const mobileContact = (profile.contacts ?? []).find((contact) => contact.contactType === 'MOBILE');
    const mobileNumber = mobileContact?.contactValue || null;
    setSaving(true);
    setSaveError('');
    try {
      await updatePatient(patientId, {
        firstName: editForm.firstName.trim(),
        middleName: editForm.middleName.trim() || null,
        lastName: editForm.lastName.trim() || null,
        dateOfBirth: editForm.dateOfBirth || null,
        genderId: editForm.genderId || null,
        bloodGroupId: patient.bloodGroupId || null,
        maritalStatus: patient.maritalStatus || null,
        occupation: patient.occupation || null,
        registrationMode: patient.registrationMode || 'STANDARD',
        mobileNumber,
        phoneCountryCode: mobileNumber ? mobileContact.countryCode || 'IN' : null,
      });
      setEditing(false);
      setReloadKey((key) => key + 1);
      onUpdated?.();
    } catch (failure) {
      setSaveError(failure?.message || 'Patient identity could not be updated.');
    } finally {
      setSaving(false);
    }
  }
  async function toggleIdentifierReveal() {
    if (revealedIdentifiers) {
      setRevealedIdentifiers(null);
      setIdentifierRevealError('');
      return;
    }
    try {
      setIdentifierRevealError('');
      setRevealedIdentifiers(await fetchPatientIdentifiers(patientId, { reveal: true }));
    } catch (failure) {
      setIdentifierRevealError(failure?.message || 'You are not authorized to view raw identifiers.');
    }
  }
  if (!patientId) return null;
  const patient = profile?.patient;
  const name = patient
    ? [patient.firstName, patient.middleName, patient.lastName].filter(Boolean).join(' ')
    : '';
  const contacts = profile?.contacts ?? [];
  const identifiers = revealedIdentifiers ?? profile?.identifiers ?? [];
  const genderMaster = profile?.genders.find((master) => master.id === patient?.genderId);
  const genderName = patient
    ? genderLabel(patient.genderCode || patient.genderName || genderMaster?.code || genderMaster?.name)
    : '\u2014';
  const bloodGroupMaster = profile?.bloodGroups.find((master) => master.id === patient?.bloodGroupId);
  const bloodGroupName = patient
    ? bloodGroupLabel(patient.bloodGroupCode || patient.bloodGroupName || bloodGroupMaster?.code || bloodGroupMaster?.name)
    : '\u2014';
  const ageValue = patient
    ? patient.dateOfBirth
      ? timeZone
        ? `${calculateAgeFromDob(patient.dateOfBirth, new Date(), timeZone)} yrs`
        : '\u2014'
      : patient.estimatedAgeYears != null
        ? `${patient.estimatedAgeYears} yrs (approx.)`
        : '\u2014'
    : '\u2014';
  const detailPairs = patient
    ? [
        ['Date of birth', patient.dateOfBirth ? formatDateValue(patient.dateOfBirth) : '\u2014'],
        ['Age', ageValue],
        ['Gender', genderName],
        ['Blood group', bloodGroupName],
        ['Marital status', patient.maritalStatus || '\u2014'],
        [
          'Registration',
          patient.registrationMode === 'EMERGENCY'
            ? 'Emergency registration'
            : 'Standard registration',
        ],
      ]
    : [];
  return (
    <div className="fixed inset-0 z-40 flex justify-end" role="presentation">
      <button
        type="button"
        aria-label="Close patient record"
        onClick={onClose}
        className="animate-fade absolute inset-0 cursor-default bg-[#0f1f1a]/40"
      />
      <aside
        role="dialog"
        aria-modal="true"
        aria-labelledby="profile-title"
        className="animate-drawer relative flex h-full w-[480px] flex-col border-l border-line bg-surface shadow-[-24px_0_60px_-30px_rgba(15,31,26,0.55)]"
      >
        <header className="flex items-start justify-between gap-4 border-b border-line-soft px-7 pb-5 pt-6">
          <div className="min-w-0">
            <p className="eyebrow">Patient record</p>
            {profile && patient ? (
              <div className="mt-3 flex items-center gap-3.5">
                  <PatientAvatar initials={initialsOf(name)} size="lg" />
                  <div className="min-w-0">
                    <h2
                      id="profile-title"
                      className="truncate text-[22px] font-semibold leading-tight tracking-[-0.02em] text-ink"
                    >
                      {name || 'Unnamed patient'}
                    </h2>
                    <div className="mt-1.5 flex items-center gap-2">
                      <span className="font-mono text-[12px] tracking-[0.01em] text-ink-soft">
                        {patient.uhid}
                      </span>
                      <StatusPill status={patient.status === 'ACTIVE' ? 'Active' : 'Inactive'} />
                    </div>
                  </div>
                </div>
            ) : (
              <div className="mt-3 flex items-center gap-3.5">
                <span className="skeleton size-14 animate-pulse rounded-full" />
                <div className="grid gap-2">
                  <span className="skeleton h-5 w-44 animate-pulse" />
                  <span className="skeleton h-3.5 w-28 animate-pulse" />
                </div>
              </div>
            )}
          </div>
          <button
            ref={closeRef}
            type="button"
            onClick={onClose}
            aria-label="Close patient record"
            className="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg border border-line text-ink-soft transition-colors hover:bg-mist hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand"
          >
            <X size={17} aria-hidden="true" />
          </button>
        </header>

        <div className="flex-1 overflow-y-auto px-7 py-6">
          {loading && (
            <div className="grid gap-6" aria-hidden="true">
              <div className="grid grid-cols-2 gap-2">
                {Array.from({ length: 6 }, (_, index) => (
                  <span key={index} className="skeleton h-[62px] animate-pulse rounded-xl" />
                ))}
              </div>
              <div className="grid gap-2">
                <span className="skeleton h-4 w-28 animate-pulse" />
                <span className="skeleton h-16 w-full animate-pulse rounded-xl" />
                <span className="skeleton h-16 w-full animate-pulse rounded-xl" />
              </div>
            </div>
          )}

          {!loading && error && (
            <div className="flex flex-col items-center gap-2 rounded-xl border border-line-soft bg-mist px-6 py-10 text-center">
              <span className="grid size-11 place-items-center rounded-full bg-signal-tint text-signal-strong">
                <AlertCircle size={20} aria-hidden="true" />
              </span>
              <p className="text-[14px] font-semibold text-ink">Record could not be loaded</p>
              <p className="text-[13px] text-ink-soft">{error}</p>
              <button
                type="button"
                className="btn btn-outline btn-sm mt-2"
                onClick={() => setReloadKey((key) => key + 1)}
              >
                <RefreshCw size={14} aria-hidden="true" /> Try again
              </button>
            </div>
          )}

          {!loading && !error && patient && (
            <div className="grid gap-7">
              <section aria-label="Personal details">
                <div className="flex items-center justify-between gap-3">
                  <h3 className="eyebrow">Personal details</h3>
                  {!editing && (
                    <button
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => {
                        setSaveError('');
                        setEditForm({
                          firstName: patient.firstName || '',
                          middleName: patient.middleName || '',
                          lastName: patient.lastName || '',
                          dateOfBirth: patient.dateOfBirth || '',
                          genderId: patient.genderId || '',
                          bloodGroupId: patient.bloodGroupId || '',
                        });
                        setEditing(true);
                      }}
                    >
                      <Pencil size={13} aria-hidden="true" /> Edit identity
                    </button>
                  )}
                </div>
                {editing ? (
                  <form onSubmit={saveIdentity} className="mt-3 grid gap-3 rounded-xl border border-line-soft p-4">
                    {[
                      ['firstName', 'First name', true],
                      ['middleName', 'Middle name', false],
                      ['lastName', 'Last name', false],
                    ].map(([field, label, required]) => (
                      <label key={field} className="grid gap-1 text-[12.5px] font-semibold text-ink-soft">
                        {label}
                        <input
                          className="input"
                          value={editForm?.[field] ?? ''}
                          required={required}
                          maxLength={100}
                          onChange={(event) =>
                            setEditForm((current) => ({ ...current, [field]: event.target.value }))
                          }
                        />
                      </label>
                    ))}
                    <label className="grid gap-1 text-[12.5px] font-semibold text-ink-soft">
                      Date of birth
                      <input
                        type="date"
                        className="input"
                        value={editForm?.dateOfBirth ?? ''}
                        onChange={(event) =>
                          setEditForm((current) => ({ ...current, dateOfBirth: event.target.value }))
                        }
                      />
                    </label>
                    <label className="grid gap-1 text-[12.5px] font-semibold text-ink-soft">
                      Blood group
                      <select
                        className="input"
                        value={editForm?.bloodGroupId ?? ''}
                        onChange={(event) => setEditForm((current) => ({ ...current, bloodGroupId: event.target.value }))}
                      >
                        <option value="">Select blood group</option>
                        {(profile.bloodGroups ?? []).map((group) => {
                          const option = BLOOD_GROUP_OPTIONS.find((item) => item.value === group.code || item.label === group.name);
                          return option ? <option key={group.id} value={group.id}>{option.label}</option> : null;
                        })}
                      </select>
                    </label>
                    <label className="grid gap-1 text-[12.5px] font-semibold text-ink-soft">
                      Gender
                      <select
                        className="input"
                        value={editForm?.genderId ?? ''}
                        onChange={(event) =>
                          setEditForm((current) => ({ ...current, genderId: event.target.value }))
                        }
                      >
                        <option value="">Select gender</option>
                        {(profile.genders ?? []).map((gender) => {
                          const option = GENDER_OPTIONS.find((item) => item.value === gender.code || item.label.toLowerCase() === String(gender.name ?? '').toLowerCase());
                          return option ? <option key={gender.id} value={gender.id}>{option.label}</option> : null;
                        })}
                      </select>
                    </label>
                    {saveError && <p role="alert" className="text-[12.5px] text-signal-strong">{saveError}</p>}
                    <div className="flex justify-end gap-2">
                      <button type="button" className="btn btn-ghost btn-sm" onClick={() => setEditing(false)}>
                        Cancel
                      </button>
                      <button type="submit" className="btn btn-primary btn-sm" disabled={saving}>
                        <Save size={13} aria-hidden="true" /> {saving ? 'Saving…' : 'Save identity'}
                      </button>
                    </div>
                  </form>
                ) : (
                  <dl className="mt-3 grid grid-cols-2 gap-px overflow-hidden rounded-xl border border-line-soft bg-line-soft">
                    {detailPairs.map(([label, value]) => (
                      <div key={label} className="bg-surface px-4 py-3.5">
                        <dt className="eyebrow">{label}</dt>
                        <dd className="mt-1.5 text-[13.5px] font-medium leading-snug text-ink">
                          {value}
                        </dd>
                      </div>
                    ))}
                  </dl>
                )}
              </section>

              <section aria-label="Contact details">
                <h3 className="eyebrow">Contact details</h3>
                {contacts.length === 0 ? (
                  <p className="mt-3 text-[13px] text-ink-soft">
                    No contact details recorded for this patient.
                  </p>
                ) : (
                  <ul className="mt-3 divide-y divide-line-soft overflow-hidden rounded-xl border border-line-soft">
                    {contacts.map((contact) => (
                      <li key={contact.id} className="px-4 py-3">
                        <p className="text-[11.5px] font-medium text-ink-faint">
                          {contactLabel(contact.contactType)}
                        </p>
                        <p
                          className={`mt-1 break-words text-[13.5px] leading-relaxed text-ink ${isPhoneLike(contact.contactType) ? 'font-mono text-[12.5px]' : ''}`}
                        >
                          {isPhoneLike(contact.contactType)
                            ? phoneText(contact.contactValue)
                            : contact.contactValue}
                          {contact.isPrimary && (
                            <span className="ml-2 rounded-full bg-brand-tint px-2 py-0.5 font-sans text-[10.5px] font-semibold text-brand">
                              Primary
                            </span>
                          )}
                        </p>
                      </li>
                    ))}
                  </ul>
                )}
              </section>

              <section aria-label="Last visit">
                <h3 className="eyebrow">Last visit</h3>
                <p
                  className="mt-3 text-[13.5px] font-medium text-ink"
                  title={formatPatientVisit(patient.lastVisitAt, timeZone).title}
                >
                  {formatPatientVisit(patient.lastVisitAt, timeZone).date}
                </p>
              </section>

              <section aria-label="Appointments">
                <h3 className="eyebrow">Appointments</h3>
                {appointments.length === 0 ? (
                  <p className="mt-3 text-[13px] text-ink-soft">No appointments recorded.</p>
                ) : (
                  <ul className="mt-3 divide-y divide-line-soft overflow-hidden rounded-xl border border-line-soft">
                    {appointments.map((appointment) => (
                      <li key={appointment.id} className="grid gap-1 px-4 py-3">
                        <strong className="font-mono text-[12.5px] text-ink">
                          {appointment.appointmentNumber || appointment.id}
                        </strong>
                        <span className="text-[12.5px] text-ink-soft">
                          {appointment.departmentName || '—'} · {appointment.doctorDisplayName || '—'}
                        </span>
                        <span className="text-[12.5px] text-ink-soft">
                          {formatBookingDateTime(appointment.scheduledStartAt)}
                        </span>
                        <span className="text-[12.5px] font-medium text-ink">
                          {appointment.status || '—'}
                        </span>
                      </li>
                    ))}
                  </ul>
                )}
              </section>

              <section aria-label="Billing and payment history">
                <h3 className="eyebrow">Billing & payment history</h3>
                {appointments.every((appointment) =>
                  (appointmentPayments[appointment.id] ?? []).length === 0
                ) ? (
                  <p className="mt-3 text-[13px] text-ink-soft">No payments or receipts recorded.</p>
                ) : (
                  <ul className="mt-3 divide-y divide-line-soft overflow-hidden rounded-xl border border-line-soft">
                    {appointments.flatMap((appointment) =>
                      (appointmentPayments[appointment.id] ?? []).map((payment, index) => (
                        <li key={`${appointment.id}-${payment.id || index}`} className="grid gap-1 px-4 py-3">
                          <strong className="text-[12.5px] text-ink">
                            {payment.receiptNumber || appointment.billNumber || 'No receipt'}
                          </strong>
                          <span className="text-[12.5px] text-ink-soft">
                            {payment.paymentMethod || '—'} · {payment.status || appointment.paymentStatus || 'UNPAID'}
                          </span>
                        </li>
                      ))
                    )}
                  </ul>
                )}
              </section>

              <section aria-label="Documents">
                <h3 className="eyebrow">Documents & notes</h3>
                {documents.length === 0 ? (
                  <p className="mt-3 text-[13px] text-ink-soft">No documents recorded.</p>
                ) : (
                  <ul className="mt-3 divide-y divide-line-soft overflow-hidden rounded-xl border border-line-soft">
                    {documents.map((document) => (
                      <li key={document.id} className="px-4 py-3 text-[12.5px] text-ink">
                        {document.fileName || document.documentType || document.id}
                      </li>
                    ))}
                  </ul>
                )}
              </section>

              <section aria-label="Identifiers">
                <div className="flex items-center justify-between gap-3">
                  <h3 className="eyebrow">Government identifiers</h3>
                  {identifiers.length > 0 && (
                    <button type="button" className="btn btn-outline btn-sm" onClick={toggleIdentifierReveal}>
                      {revealedIdentifiers ? <EyeOff size={13} aria-hidden="true" /> : <Eye size={13} aria-hidden="true" />}
                      {revealedIdentifiers ? 'Hide values' : 'Reveal values'}
                    </button>
                  )}
                </div>
                {identifierRevealError && (
                  <p role="alert" className="mt-2 text-[12px] text-signal-strong">{identifierRevealError}</p>
                )}
                {identifiers.length === 0 ? (
                  <p className="mt-3 text-[13px] text-ink-soft">
                    No ID proof has been recorded for this patient yet.
                  </p>
                ) : (
                  <ul className="mt-3 divide-y divide-line-soft overflow-hidden rounded-xl border border-line-soft">
                    {identifiers.map((identifier) => (
                      <li
                        key={identifier.id}
                        className="flex items-center justify-between gap-4 px-4 py-3"
                      >
                        <span className="text-[13px] text-ink-soft">
                          {identifier.identifierType}
                        </span>
                        <span className="font-mono text-[12.5px] text-ink">
                          {identifier.identifierValue}
                        </span>
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            </div>
          )}
        </div>

        <footer className="flex items-center justify-between gap-3 border-t border-line-soft px-7 py-4">
          <p className="flex items-center gap-2 text-[12px] text-ink-faint">
            <ShieldCheck size={14} className="shrink-0 text-brand" aria-hidden="true" />
            Patient and identifier views are audited
          </p>
          <div className="flex items-center gap-2">
            {onBookAppointment && (
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => {
                  const mobileContact = contacts.find((contact) => contact.contactType === 'MOBILE');
                  onClose?.();
                  onBookAppointment({
                    patient: {
                      backendId: patient.id,
                      id: patient.uhid,
                      uhid: patient.uhid,
                      name,
                      initials: initialsOf(name),
                      gender: genderName,
                      age: ageValue,
                      mobile: mobileContact?.contactValue
                        ? phoneText(mobileContact.contactValue)
                        : 'No mobile on record',
                      status: patient.status === 'ACTIVE' ? 'Active' : 'Inactive',
                    },
                    registration: {
                      registrationMode: patient.registrationMode || 'STANDARD',
                    },
                  });
                }}
              >
                <CalendarPlus size={14} aria-hidden="true" />
                Book appointment
              </button>
            )}
            <button type="button" className="btn btn-outline btn-sm" onClick={onClose}>
              Close
            </button>
          </div>
        </footer>
      </aside>
    </div>
  );
}
