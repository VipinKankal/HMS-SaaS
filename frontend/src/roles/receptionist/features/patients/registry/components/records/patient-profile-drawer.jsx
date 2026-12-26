'use strict';

import { useRef, useState, useEffect } from 'react';
import { X, RefreshCw, AlertCircle, ShieldCheck } from 'lucide-react';

import { StatusPill, PatientAvatar } from '../patient-bits';
import { fetchPatientProfile } from '../../lib/patients/service';
import { formatDateValue, formatMobileDisplay } from '../../lib/format';
import { initialsOf, calculateAgeFromDob } from '../../lib/patients/mappers';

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
export function PatientProfileDrawer({ patientId, onClose }) {
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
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
        if (active) setProfile(result);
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
  if (!patientId) return null;
  const patient = profile?.patient;
  const name = patient
    ? [patient.firstName, patient.middleName, patient.lastName].filter(Boolean).join(' ')
    : '';
  const contacts = profile?.contacts ?? [];
  const identifiers = profile?.identifiers ?? [];
  const genderName = patient
    ? patient.genderName ||
      profile?.genders.find((master) => master.id === patient.genderId)?.name ||
      '\u2014'
    : '\u2014';
  const bloodGroupName = patient
    ? patient.bloodGroupName ||
      profile?.bloodGroups.find((master) => master.id === patient.bloodGroupId)?.name ||
      '\u2014'
    : '\u2014';
  const ageValue = patient
    ? patient.dateOfBirth
      ? `${calculateAgeFromDob(patient.dateOfBirth)} yrs`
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
                <h3 className="eyebrow">Personal details</h3>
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

              <section aria-label="Identifiers">
                <h3 className="eyebrow">Government identifiers</h3>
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
            Every view of this record is logged
          </p>
          <button type="button" className="btn btn-outline btn-sm" onClick={onClose}>
            Close
          </button>
        </footer>
      </aside>
    </div>
  );
}
