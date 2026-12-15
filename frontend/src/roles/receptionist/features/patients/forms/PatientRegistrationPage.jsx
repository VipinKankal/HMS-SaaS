import '../styles/PatientManagement.css';

import { useState, useEffect } from 'react';
import { UserPlus, AlertCircle, ShieldCheck } from 'lucide-react';

import { IndianPhoneInput } from '../../../../../components/IndianPhoneInput';
import {
  registerPatient,
  fetchGenderMasters,
  fetchBloodGroupMasters,
} from '../services/patientApi';
import {
  calculateAgeFromDob,
  buildRegistrationPayload,
  validateRegistrationForm,
  toUiPatientFromRegistration,
} from '../services/patientMappers';

const ids = [
  'Aadhaar Card',
  'PAN Card',
  'Voter ID',
  'Driving Licence',
  'Passport',
  'Other Government ID',
];
const relationships = ['Spouse', 'Parent', 'Child', 'Sibling', 'Friend', 'Other'];
const states = [
  'Delhi',
  'Maharashtra',
  'Karnataka',
  'Tamil Nadu',
  'Uttar Pradesh',
  'West Bengal',
  'Other',
];
function Field({ label, required, error, children }) {
  return (
    <label className={`patient-field ${error ? 'has-error' : ''}`}>
      <span>
        {label}
        {required && <b> *</b>}
      </span>
      {children}
      {error && <span className="patient-field-error" role="alert">{error}</span>}
    </label>
  );
}
function Select({ children, ...props }) {
  return (
    <select {...props}>
      <option value="">Select {props['aria-label']?.toLowerCase() ?? 'option'}</option>
      {children}
    </select>
  );
}
function Section({ title, detail, children }) {
  return (
    <section className="patient-form-section">
      <div className="patient-section-heading">
        <div>
          <h3>{title}</h3>
          {detail && <p>{detail}</p>}
        </div>
      </div>
      <div className="patient-field-grid">{children}</div>
    </section>
  );
}

export function PatientRegistrationPage({ mode = 'normal', onCancel, onToast, onRegister }) {
  const [identity, setIdentity] = useState('known');
  const [review, setReview] = useState(false);
  const [dob, setDob] = useState('');
  const [country, setCountry] = useState('India');
  const [consent, setConsent] = useState('');
  const [showEmergencyReason, setShowEmergencyReason] = useState(false);
  const [genderMasters, setGenderMasters] = useState([]);
  const [bloodGroupMasters, setBloodGroupMasters] = useState([]);
  const [genderError, setGenderError] = useState('');
  const [bloodGroupError, setBloodGroupError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [registrationError, setRegistrationError] = useState('');
  useEffect(() => {
    let active = true;
    fetchGenderMasters()
      .then((masters) => {
        if (active) {
          setGenderMasters(masters);
          setGenderError('');
        }
      })
      .catch((failure) => {
        if (active) setGenderError(failure.message || 'Gender options could not be loaded.');
      });
    fetchBloodGroupMasters()
      .then((groups) => {
        if (active) {
          setBloodGroupMasters(groups);
          setBloodGroupError('');
        }
      })
      .catch((failure) => {
        if (active) setBloodGroupError(failure.message || 'Blood group options could not be loaded.');
      });
    return () => {
      active = false;
    };
  }, []);
  const age = dob ? calculateAgeFromDob(dob) : '—';
  const today = (() => {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
  })();

  function handleFormChange(event) {
    const { name, checked } = event.target;
    if (name === 'country') setCountry(event.target.value);
    if (name === 'consent') setConsent(checked ? 'on' : '');
    setReview(false);
    setRegistrationError('');
    if (name) {
      setFieldErrors((current) => {
        if (!current[name]) return current;
        const next = { ...current };
        delete next[name];
        return next;
      });
    }
  }

  async function submit(event) {
    event.preventDefault();
    if (submitting) return;
    const form = Object.fromEntries(new FormData(event.currentTarget).entries());
    if (mode === 'normal') {
      const errors = validateRegistrationForm(form, { genderMasters, bloodGroupMasters });
      setFieldErrors(errors);
      if (Object.keys(errors).length > 0) {
        setReview(false);
        return;
      }
    }
    if (!review) {
      setRegistrationError('');
      setReview(true);
      return;
    }
    setSubmitting(true);
    try {
      const payload = buildRegistrationPayload(form, { mode, genderMasters, bloodGroupMasters });
      const registration = await registerPatient(payload);
      const patient = toUiPatientFromRegistration(registration, mode);
      onRegister(patient);
      onToast(
        registration.registrationWarnings?.length
          ? `${patient.name} registered, but some linked details failed to save: ${registration.registrationWarnings.join('; ')}`
          : `${patient.name} registered · ${patient.id}`
      );
      onCancel();
    } catch (failure) {
      const message = failure?.message || 'Patient registration failed.';
      setRegistrationError(message);
      onToast(message);
    } finally {
      setSubmitting(false);
    }
  }
  return (
    <div className="patients-page patient-registration-page">
      <section className="patient-form-card">
        <div className="patient-form-header">
          <div>
            <button className="patient-back" onClick={onCancel}>
              ← Patient records
            </button>
            <div className="patient-form-title">
              <div className={`form-title-icon ${mode === 'emergency' ? 'emergency' : ''}`}>
                {mode === 'emergency' ? <AlertCircle size={19} /> : <UserPlus size={19} />}
              </div>
              <div>
                <h2>{mode === 'emergency' ? 'Emergency registration' : 'Standard registration'}</h2>
                <p>
                  {mode === 'emergency'
                    ? 'Register with the minimum available information. Care should not be delayed.'
                    : 'Add a patient to the clinic records.'}
                </p>
              </div>
            </div>
          </div>
          <span className={`form-mode-badge ${mode === 'emergency' ? 'emergency' : ''}`}>
            {mode === 'emergency' ? 'EMERGENCY' : 'NORMAL'}
          </span>
        </div>
        {mode === 'emergency' && (
          <div className="emergency-notice">
            <AlertCircle size={17} />
            <p>
              <strong>Emergency workflow</strong>
              <br />
              Missing information or ID proof will not prevent registration. Unknown patients
              receive a temporary identity.
            </p>
          </div>
        )}
        {genderError && <div className="patient-form-error" role="alert">{genderError}</div>}
        {bloodGroupError && <div className="patient-form-error" role="alert">{bloodGroupError}</div>}
        {registrationError && <div className="patient-form-error" role="alert">{registrationError}</div>}
        {review && (
          <div className="review-callout">
            <ShieldCheck size={17} />
            <p>
              <strong>Ready to register</strong>
              <br />
              Review the information below, then select{' '}
              {mode === 'emergency' ? 'Register emergency patient' : 'Register patient'} to finish.
            </p>
          </div>
        )}
        <form className="patient-form" onSubmit={submit} onChange={handleFormChange} noValidate>
          {mode === 'normal' ? (
            <>
              <Section
                title="Personal information"
                detail="Basic identity details for the patient record."
              >
                <Field label="First name" required error={fieldErrors.firstName}>
                  <input name="firstName" required placeholder="Enter first name" />
                </Field>
                <Field label="Middle name" error={fieldErrors.middleName}>
                  <input name="middleName" placeholder="Enter middle name" />
                </Field>
                <Field label="Last name" required error={fieldErrors.lastName}>
                  <input name="lastName" required placeholder="Enter last name" />
                </Field>
                <Field label="Gender" required error={fieldErrors.gender}>
                  <Select name="gender" required aria-label="gender">
                    <option>Female</option>
                    <option>Male</option>
                    <option>Non-binary</option>
                    <option>Prefer not to say</option>
                  </Select>
                </Field>
                <Field label="Date of birth" required error={fieldErrors.dob}>
                  <input
                    name="dob"
                    type="date"
                    required
                    max={today}
                    value={dob}
                    onChange={(event) => setDob(event.target.value)}
                  />
                </Field>
                <Field label="Age">
                  <input readOnly value={age} aria-label="Age, automatically calculated" />
                </Field>
                <Field label="Blood group" error={fieldErrors.bloodGroup}>
                  <Select name="bloodGroup" aria-label="blood group">
                    {bloodGroupMasters.map((group) => (
                      <option key={group.id} value={group.name}>
                        {group.name}
                      </option>
                    ))}
                  </Select>
                </Field>
                <Field label="Marital status" error={fieldErrors.maritalStatus}>
                  <Select name="maritalStatus" aria-label="marital status">
                    <option>Single</option>
                    <option>Married</option>
                    <option>Divorced</option>
                    <option>Widowed</option>
                  </Select>
                </Field>
              </Section>
              <Section title="Contact information">
                <Field label="Mobile number" required error={fieldErrors.mobile}>
                  <IndianPhoneInput
                    name="mobile"
                    type="tel"
                    required
                    inputMode="numeric"
                    maxLength={16}
                    placeholder="98765 43210"
                  />
                </Field>
                <Field label="Emergency contact name" error={fieldErrors.emergencyName}>
                  <input name="emergencyName" placeholder="Contact name" />
                </Field>
                <Field label="Emergency contact number" error={fieldErrors.emergencyNumber}>
                  <IndianPhoneInput name="emergencyNumber" type="tel" inputMode="numeric" maxLength={16} placeholder="Phone number" />
                </Field>
                <Field label="Relationship" error={fieldErrors.relationship}>
                  <Select name="relationship" aria-label="relationship">
                    {relationships.map((item) => (
                      <option key={item}>{item}</option>
                    ))}
                  </Select>
                </Field>
              </Section>
              <Section title="Address information">
                <Field label="Address line 1">
                  <input name="address1" placeholder="Street address" />
                </Field>
                <Field label="Address line 2">
                  <input name="address2" placeholder="Apartment, suite, etc." />
                </Field>
                <Field label="City">
                  <input name="city" placeholder="City" />
                </Field>
                <Field label="State">
                  <Select name="state" aria-label="state">
                    {states.map((item) => (
                      <option key={item}>{item}</option>
                    ))}
                  </Select>
                </Field>
                <Field label="PIN code" error={fieldErrors.pin}>
                  <input
                    name="pin"
                    inputMode="numeric"
                    placeholder="6-digit PIN"
                  />
                </Field>
                <Field label="Country" error={fieldErrors.country}>
                  <Select
                    name="country"
                    aria-label="country"
                    value={country}
                    onChange={(event) => setCountry(event.target.value)}
                  >
                    <option>India</option>
                  </Select>
                </Field>
              </Section>
              <Section
                title="Patient ID proof"
                detail="Optional · Documents are sensitive and should only be accessed by authorized staff."
              >
                <Field label="ID proof type" error={fieldErrors.idType}>
                  <Select name="idType" aria-label="ID proof type">
                    {ids.map((item) => (
                      <option key={item}>{item}</option>
                    ))}
                  </Select>
                </Field>
                <Field label="ID number" error={fieldErrors.idNumber}>
                  <input
                    name="idNumber"
                    type="text"
                    autoComplete="off"
                    placeholder="Enter ID number"
                  />
                </Field>
              </Section>
              <Section>
                <label className="consent-check">
                  <input
                    name="consent"
                    type="checkbox"
                    required
                    checked={Boolean(consent)}
                    onChange={(event) => setConsent(event.target.checked ? 'on' : '')}
                  />
                  <span>
                    I confirm the patient has provided consent to register their information.{' '}
                    <b>*</b>
                  </span>
                </label>
                {fieldErrors.consent && (
                  <span className="patient-field-error consent-error" role="alert">{fieldErrors.consent}</span>
                )}
              </Section>
            </>
          ) : (
            <>
              <Section
                title="Patient identity"
                detail="Proceed with the information currently available."
              >
                <fieldset className="identity-choice">
                  <legend>
                    Patient identity <b>*</b>
                  </legend>
                  <label>
                    <input
                      type="radio"
                      name="identity"
                      checked={identity === 'known'}
                      onChange={() => setIdentity('known')}
                    />{' '}
                    Known patient
                  </label>
                  <label>
                    <input
                      type="radio"
                      name="identity"
                      checked={identity === 'unknown'}
                      onChange={() => setIdentity('unknown')}
                    />{' '}
                    Unknown patient
                  </label>
                </fieldset>
                {identity === 'known' && (
                    <>
                      <Field label="Patient first name" required>
                      <input name="firstName" required placeholder="Enter name if known" />
                      </Field>
                      <Field label="Patient middle name">
                        <input name="middleName" placeholder="Enter middle name if known" />
                      </Field>
                      <Field label="Patient last name" required>
                        <input name="lastName" required placeholder="Enter last name if known" />
                      </Field>
                    </>
                )}
                <Field label="Gender">
                  <Select name="gender" aria-label="gender">
                    <option>Female</option>
                    <option>Male</option>
                    <option>Non-binary</option>
                    <option>Prefer not to say</option>
                  </Select>
                </Field>
                <Field label="Date of birth">
                  <input name="dob" type="date" />
                </Field>
                <Field label="Approximate age">
                  <input name="age" type="number" min="0" max="130" placeholder="Years" />
                </Field>
                <Field label="Mobile number">
                  <IndianPhoneInput name="mobile" type="tel" inputMode="numeric" maxLength={16} placeholder="Optional" />
                </Field>
              </Section>
              <Section title="Attendant information">
                <Field label="Attendant name">
                  <input name="attendantName" placeholder="Name" />
                </Field>
                <Field label="Attendant mobile">
                  <IndianPhoneInput name="attendantMobile" type="tel" inputMode="numeric" maxLength={16} placeholder="Phone number" />
                </Field>
                <Field label="Relationship with patient">
                  <Select name="relationship" aria-label="relationship">
                    {relationships.map((item) => (
                      <option key={item}>{item}</option>
                    ))}
                  </Select>
                </Field>
              </Section>
              <Section title="Emergency arrival information">
                <Field label="Arrival type">
                  <Select name="arrivalType" aria-label="arrival type">
                    <option>Walk-in</option>
                    <option>Ambulance</option>
                    <option>Referred</option>
                    <option>Other</option>
                  </Select>
                </Field>
                <Field label="Arrival date & time">
                  <input readOnly value="Recorded automatically at registration" />
                </Field>
                <Field label="Administrative remarks">
                  <textarea name="remarks" placeholder="Optional administrative notes" />
                </Field>
              </Section>
              <Section
                title="Patient ID proof"
                detail="Optional · Upload multiple documents if available."
              >
                <Field label="ID proof type">
                  <Select name="idType" aria-label="ID proof type">
                    {ids.map((item) => (
                      <option key={item}>{item}</option>
                    ))}
                  </Select>
                </Field>
                <Field label="ID number">
                  <input
                    name="idNumber"
                    type="password"
                    autoComplete="off"
                    placeholder="Hidden for privacy"
                  />
                </Field>
              </Section>
              <Section
                title="Consent information"
                detail="Consent unavailability must be documented; emergency registration can proceed."
              >
                <Field label="Consent status" required>
                  <Select
                    name="consentStatus"
                    required
                    aria-label="consent status"
                    value={consent}
                    onChange={(event) => {
                      setConsent(event.target.value);
                      setShowEmergencyReason(event.target.value === 'Unavailable');
                    }}
                  >
                    <option>Obtained</option>
                    <option>Unavailable</option>
                    <option>Not applicable</option>
                  </Select>
                </Field>
                {showEmergencyReason && (
                  <Field label="Reason consent is unavailable" required>
                    <textarea
                      name="consentReason"
                      required
                      placeholder="Document why consent could not be obtained"
                    />
                  </Field>
                )}
              </Section>
            </>
          )}
          <div className="patient-form-actions">
            <button type="button" className="patient-cancel" onClick={onCancel}>
              Cancel
            </button>
            <button
              type="reset"
              className="patient-reset"
              onClick={() => {
                setReview(false);
                setDob('');
                setCountry('India');
                setConsent('');
                setFieldErrors({});
                setRegistrationError('');
              }}
            >
              Reset
            </button>
            <button type="submit" className="primary-action" disabled={submitting}>
              {submitting ? (
                <>Registering patient…</>
              ) : review ? (
                <>
                  <ShieldCheck size={15} />{' '}
                  {mode === 'emergency' ? 'Register emergency patient' : 'Register patient'}
                </>
              ) : (
                <>
                  {mode === 'emergency' ? 'Review emergency registration' : 'Review registration'}{' '}
                  <span aria-hidden="true">→</span>
                </>
              )}
            </button>
          </div>
        </form>
        <div className="patient-security-foot">
          <ShieldCheck size={15} /> Patient IDs are generated automatically. Access to patient
          records and documents is restricted and audited.
        </div>
      </section>
    </div>
  );
}
