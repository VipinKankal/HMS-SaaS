'use client';

import { useRef, Children, useState, cloneElement, isValidElement } from 'react';
<<<<<<< HEAD
import {
  X,
  ScanLine,
  ChevronDown,
  ChevronLeft,
  ShieldCheck,
  Stethoscope,
  ChevronRight,
  FlaskConical,
  ClipboardList,
  BriefcaseMedical,
} from 'lucide-react';

import {
  fullName,
  staffRoles,
  formatStaffDate,
  roleDescription,
} from '../../../lib/staff-management-data';

const emptyDraft = () => ({
  role: 'Doctor',
  firstName: '',
  middleName: '',
  lastName: '',
  email: '',
  mobile: '',
  gender: '',
  dateOfBirth: '',
  residentialAddress: '',
  employmentType: 'Full-time',
  joiningDate: '',
  doctorLevel: '',
  experienceYears: '',
  consultationModes: '',
  professionalQualification: '',
  specialization: '',
  registrationNumber: '',
  registrationAuthority: '',
  registrationJurisdiction: '',
  designation: '',
  deskAssignment: '',
  labSection: '',
  modalityExpertise: '',
});
const clearProfessionalFields = (draft) => ({
  ...draft,
  doctorLevel: '',
  experienceYears: '',
  consultationModes: '',
  professionalQualification: '',
  specialization: '',
  registrationNumber: '',
  registrationAuthority: '',
  registrationJurisdiction: '',
  designation: '',
  deskAssignment: '',
  labSection: '',
  modalityExpertise: '',
});
export function StaffFormDialog({ existing, onCancel, onSave }) {
  const [draft, setDraft] = useState(() => (existing ? { ...existing } : emptyDraft()));
  const [invitationRequested, setInvitationRequested] = useState(false);
  const [step, setStep] = useState(1);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const formRef = useRef(null);
  const requestKey = useRef(crypto.randomUUID());
=======
import { X, ScanLine, ChevronDown, ChevronLeft, ShieldCheck, Stethoscope, ChevronRight, FlaskConical, ClipboardList, BriefcaseMedical } from 'lucide-react';

import { fullName, staffRoles, roleDescription, } from '../../../lib/staff-management-data';

const emptyDraft = () => ({
  role: 'Doctor', firstName: '', middleName: '', lastName: '', email: '', mobile: '', gender: '', dateOfBirth: '',
  streetAddress: '', city: '', state: '', postalCode: '', country: '', employmentType: 'Full-time', joiningDate: '',
  professionalQualification: '', specialization: '', registrationNumber: '', registrationAuthority: '', registrationJurisdiction: '',
  designation: '', deskAssignment: '', labSection: '', modalityExpertise: '',
});
const clearProfessionalFields = (draft) => ({
  ...draft,
  professionalQualification: '', specialization: '', registrationNumber: '', registrationAuthority: '', registrationJurisdiction: '',
  designation: '', deskAssignment: '', labSection: '', modalityExpertise: '',
});
export function StaffFormDialog({ existing, onCancel, onSave }) {
  const [draft, setDraft] = useState(() => existing ? { ...existing } : emptyDraft());
  const [invitationRequested, setInvitationRequested] = useState(false);
  const [step, setStep] = useState(1);
  const [error, setError] = useState('');
  const formRef = useRef(null);
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  const update = (field, value) => {
    setDraft((current) => ({ ...current, [field]: value }));
    setError('');
  };
  const updateRole = (role) => {
    setDraft((current) => ({ ...clearProfessionalFields(current), role }));
    setError('');
  };
  const continueToReview = () => {
<<<<<<< HEAD
    if (!formRef.current?.reportValidity()) return;
=======
    if (!formRef.current?.reportValidity())
      return;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    const mobileDigits = draft.mobile.replace(/\D/g, '').length;
    if (mobileDigits < 7 || mobileDigits > 15) {
      setError('Enter a mobile number with 7 to 15 digits, including the country code.');
      return;
    }
<<<<<<< HEAD
    if (draft.dateOfBirth && draft.joiningDate && draft.dateOfBirth >= draft.joiningDate) {
=======
    if (draft.dateOfBirth > draft.joiningDate) {
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
      setError('Joining date must be after the date of birth.');
      return;
    }
    setError('');
    setStep(2);
  };
<<<<<<< HEAD
  const handleSave = async (idempotencyKey) => {
    setSaving(true);
    setError('');
    try {
      await onSave(draft, invitationRequested, idempotencyKey);
    } catch (saveError) {
      setError(saveError.message || 'Unable to save this staff profile.');
    } finally {
      setSaving(false);
    }
  };
=======
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  const roleFields = getRoleFields(draft);
  const reviewRows = [
    ['Staff member', fullName(draft) || '—'],
    ['Role', draft.role],
    ['Email', draft.email],
    ['Mobile', draft.mobile],
    ['Gender', draft.gender],
<<<<<<< HEAD
    ['Date of birth', formatStaffDate(draft.dateOfBirth)],
    ['Employment type', draft.employmentType],
    ['Joining date', formatStaffDate(draft.joiningDate)],
    ['Address', draft.residentialAddress],
    ...roleFields.map(([label, value]) => [label, value]),
    ...(draft.role === 'Doctor'
      ? [
          ['Doctor level', draft.doctorLevel],
          ['Experience years', draft.experienceYears],
          ['Consultation modes', draft.consultationModes],
        ]
      : []),
  ];
  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCancel();
      }}
    >
      <section
        className="form-dialog staff-form-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="staff-form-title"
      >
        <div className="dialog-header">
          <span className="dialog-heading-icon">
            <BriefcaseMedical size={17} />
          </span>
          <div>
            <h2 id="staff-form-title">{existing ? 'Edit staff profile' : 'Add staff profile'}</h2>
            <p className="staff-dialog-subtitle">
              {existing
                ? 'Update staff profile details.'
                : 'Create a staff profile for this branch.'}
            </p>
          </div>
          <button
            className="icon-button dialog-close"
            onClick={onCancel}
            aria-label="Close staff form"
          >
            <X size={17} />
          </button>
        </div>
        <div className="dialog-progress" aria-label={`Step ${step} of 2`}>
          <div className={`progress-step ${step >= 1 ? 'is-current' : ''}`}>
            <span>1</span>Staff details
          </div>
          <span className={`progress-line ${step === 2 ? 'is-complete' : ''}`} />
          <div className={`progress-step ${step === 2 ? 'is-current' : ''}`}>
            <span>2</span>Review
          </div>
        </div>
        {step === 1 ? (
          <form
            ref={formRef}
            className="dialog-body form-body staff-form-body"
            onSubmit={(event) => event.preventDefault()}
          >
            <div className="staff-form-section">
              <div className="staff-form-section-heading">
                <UserSectionIcon />
                <div>
                  <strong>Staff identity</strong>
                  <span>Personal and contact information</span>
                </div>
              </div>
              <div className="field-grid">
                <Field label="Role" required>
                  <div className="select-wrap">
                    <select
                      value={draft.role}
                      disabled={!!existing}
                      onChange={(event) => updateRole(event.target.value)}
                    >
                      {staffRoles.map((role) => (
                        <option key={role}>{role}</option>
                      ))}
                    </select>
                    <ChevronDown size={14} />
                  </div>
                </Field>
                <Field label="Employment type" required>
                  <div className="select-wrap">
                    <select
                      value={draft.employmentType}
                      onChange={(event) => update('employmentType', event.target.value)}
                    >
                      <option>Full-time</option>
                      <option>Part-time</option>
                      <option>Contract</option>
                      <option>Visiting</option>
                    </select>
                    <ChevronDown size={14} />
                  </div>
                </Field>
                <Field label="First name" required>
                  <input
                    autoComplete="given-name"
                    value={draft.firstName}
                    onChange={(event) => update('firstName', event.target.value)}
                    maxLength={80}
                  />
                </Field>
                <Field label="Middle name">
                  <input
                    autoComplete="additional-name"
                    value={draft.middleName}
                    onChange={(event) => update('middleName', event.target.value)}
                    maxLength={80}
                  />
                </Field>
                <Field label="Last name" required>
                  <input
                    autoComplete="family-name"
                    value={draft.lastName}
                    onChange={(event) => update('lastName', event.target.value)}
                    maxLength={80}
                  />
                </Field>
                <Field label="Gender" required>
                  <div className="select-wrap">
                    <select
                      value={draft.gender}
                      onChange={(event) => update('gender', event.target.value)}
                    >
                      <option value="">Select gender</option>
                      <option>Female</option>
                      <option>Male</option>
                      <option>Non-binary</option>
                      <option>Prefer not to say</option>
                    </select>
                    <ChevronDown size={14} />
                  </div>
                </Field>
                <Field label="Email" required>
                  <input
                    type="email"
                    autoComplete="email"
                    value={draft.email}
                    onChange={(event) => update('email', event.target.value)}
                    maxLength={254}
                  />
                </Field>
                <Field label="Mobile" required hint="Include the country calling code.">
                  <input
                    type="tel"
                    autoComplete="tel"
                    inputMode="tel"
                    value={draft.mobile}
                    onChange={(event) => update('mobile', event.target.value)}
                    placeholder="+1 202 555 0123"
                    maxLength={24}
                  />
                </Field>
                <Field label="Date of birth" required>
                  <input
                    type="date"
                    max={new Date(Date.now() - 86400000).toISOString().slice(0, 10)}
                    value={draft.dateOfBirth}
                    onChange={(event) => update('dateOfBirth', event.target.value)}
                  />
                </Field>
                <Field label="Joining date" required>
                  <input
                    type="date"
                    value={draft.joiningDate}
                    onChange={(event) => update('joiningDate', event.target.value)}
                  />
                </Field>
              </div>
            </div>
            <div className="staff-form-section">
              <div className="staff-form-section-heading">
                <ClipboardList size={15} />
                <div>
                  <strong>Address</strong>
                  <span>Current contact address</span>
                </div>
              </div>
              <Field label="Residential address" required hint="Enter the complete address.">
                <textarea
                  rows={4}
                  maxLength={1000}
                  value={draft.residentialAddress || ''}
                  onChange={(event) => update('residentialAddress', event.target.value)}
                />
              </Field>
            </div>
            <div className="staff-form-section">
              <div className="staff-form-section-heading">
                <RoleIcon role={draft.role} />
                <div>
                  <strong>{roleSectionTitle(draft.role)}</strong>
                  <span>{roleDescription(draft.role)}</span>
                </div>
              </div>
              <div className="field-grid">{renderRoleFields(draft, update)}</div>
              {draft.role === 'Doctor' && (
                <div className="field-grid">
                  <Field label="Doctor level">
                    <input
                      value={draft.doctorLevel}
                      onChange={(event) => update('doctorLevel', event.target.value)}
                      maxLength={100}
                    />
                  </Field>
                  <Field label="Experience years">
                    <input
                      type="number"
                      min="0"
                      max="80"
                      step="0.1"
                      value={draft.experienceYears}
                      onChange={(event) => update('experienceYears', event.target.value)}
                    />
                  </Field>
                  <Field label="Consultation modes">
                    <input
                      value={draft.consultationModes}
                      onChange={(event) => update('consultationModes', event.target.value)}
                      maxLength={100}
                    />
                  </Field>
                </div>
              )}
            </div>
            {!existing && (
              <label className="staff-invite-option">
                <input
                  type="checkbox"
                  checked={invitationRequested}
                  onChange={(event) => setInvitationRequested(event.target.checked)}
                />
                <span>
                  <strong>Send staff invitation</strong>
                  <small>The API will send an account invitation to this email address.</small>
                </span>
              </label>
            )}
            {existing && (
              <div className="staff-form-note">
                <ShieldCheck size={14} />
                <span>
                  Staff ID and role cannot be changed here. All other fields shown in this form
                  will be saved to the staff profile.
                </span>
              </div>
            )}
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="dialog-actions">
              <button type="button" className="secondary-button" onClick={onCancel}>
                Cancel
              </button>
              <button type="button" className="primary-button" onClick={continueToReview}>
                {'Review profile '}
                <ChevronRight size={14} />
              </button>
            </div>
          </form>
        ) : (
          <div className="dialog-body review-body staff-review-body">
            <div className="review-callout">
              <ShieldCheck size={15} />
              <span>
                {existing
                  ? 'Review all staff profile changes before saving them.'
                  : 'Review the details before saving. An invitation will be sent only if you selected that option.'}
              </span>
            </div>
            <div className="staff-review-header">
              <span className="staff-review-avatar">
                <RoleIcon role={draft.role} />
              </span>
              <div>
                <strong>{fullName(draft)}</strong>
                <span>
                  {draft.role}
                  {' \u00B7 '}
                  {roleDescription(draft.role)}
                </span>
              </div>
            </div>
            <div className="review-grid staff-review-grid">
              {reviewRows.map(([label, value]) => (
                <div className="review-item" key={label}>
                  <span>{label}</span>
                  <strong>{value || '—'}</strong>
                </div>
              ))}
            </div>
            {!existing && (
              <div className="staff-invitation-review">
                <span>Invitation</span>
                <strong>{invitationRequested ? 'Will be sent' : 'Not requested'}</strong>
              </div>
            )}
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="dialog-actions">
              <button className="secondary-button" onClick={() => setStep(1)}>
                <ChevronLeft size={14} />
                {' Back'}
              </button>
              <button
                className="primary-button"
                disabled={saving}
                onClick={() => handleSave(requestKey.current)}
              >
                {saving ? 'Saving…' : existing ? 'Save changes' : 'Create staff profile'}
              </button>
            </div>
          </div>
        )}
      </section>
    </div>
  );
}
function Field({ label, required = false, hint, children }) {
  return (
    <label className="form-field staff-form-field">
      <span>
        {label}
        {required && <i>Required</i>}
      </span>
      {required ? markRequired(children) : children}
      {hint && <small className="form-helper">{hint}</small>}
    </label>
  );
}
function markRequired(children) {
  return Children.map(children, (child) => {
    if (!isValidElement(child)) return child;
=======
    ['Date of birth', formatDate(draft.dateOfBirth)],
    ['Employment type', draft.employmentType],
    ['Joining date', formatDate(draft.joiningDate)],
    ['Address', [draft.streetAddress, draft.city, draft.state, draft.postalCode, draft.country].filter(Boolean).join(', ')],
    ...roleFields.map(([label, value]) => [label, value]),
  ];
  return <div className="modal-backdrop" onMouseDown={(event) => {
    if (event.target === event.currentTarget)
      onCancel();
  }}><section className="form-dialog staff-form-dialog" role="dialog" aria-modal="true" aria-labelledby="staff-form-title"><div className="dialog-header"><span className="dialog-heading-icon"><BriefcaseMedical size={17} /></span><div><h2 id="staff-form-title">{existing ? 'Edit staff profile' : 'Add staff profile'}</h2><p className="staff-dialog-subtitle">{existing ? 'Update staff identity and profile details.' : 'Create a staff profile for this branch.'}</p></div><button className="icon-button dialog-close" onClick={onCancel} aria-label="Close staff form"><X size={17} /></button></div><div className="dialog-progress" aria-label={`Step ${step} of 2`}><div className={`progress-step ${step >= 1 ? 'is-current' : ''}`}><span>1</span>Staff details</div><span className={`progress-line ${step === 2 ? 'is-complete' : ''}`} /><div className={`progress-step ${step === 2 ? 'is-current' : ''}`}><span>2</span>Review</div></div>{step === 1 ? <form ref={formRef} className="dialog-body form-body staff-form-body" onSubmit={(event) => event.preventDefault()}><div className="staff-form-section"><div className="staff-form-section-heading"><UserSectionIcon /><div><strong>Staff identity</strong><span>Personal and contact information</span></div></div><div className="field-grid"><Field label="Role" required><div className="select-wrap"><select value={draft.role} disabled={!!existing} onChange={(event) => updateRole(event.target.value)}>{staffRoles.map((role) => <option key={role}>{role}</option>)}</select><ChevronDown size={14} /></div></Field><Field label="Employment type" required><div className="select-wrap"><select value={draft.employmentType} onChange={(event) => update('employmentType', event.target.value)}><option>Full-time</option><option>Part-time</option><option>Contract</option></select><ChevronDown size={14} /></div></Field><Field label="First name" required><input autoComplete="given-name" value={draft.firstName} onChange={(event) => update('firstName', event.target.value)} maxLength={80} /></Field><Field label="Middle name"><input autoComplete="additional-name" value={draft.middleName} onChange={(event) => update('middleName', event.target.value)} maxLength={80} /></Field><Field label="Last name" required><input autoComplete="family-name" value={draft.lastName} onChange={(event) => update('lastName', event.target.value)} maxLength={80} /></Field><Field label="Gender" required><div className="select-wrap"><select value={draft.gender} onChange={(event) => update('gender', event.target.value)}><option value="">Select gender</option><option>Female</option><option>Male</option><option>Non-binary</option><option>Prefer not to say</option></select><ChevronDown size={14} /></div></Field><Field label="Email" required><input type="email" autoComplete="email" value={draft.email} onChange={(event) => update('email', event.target.value)} maxLength={254} /></Field><Field label="Mobile" required hint="Include the country calling code."><input type="tel" autoComplete="tel" inputMode="tel" value={draft.mobile} onChange={(event) => update('mobile', event.target.value)} placeholder="+1 202 555 0123" maxLength={24} /></Field><Field label="Date of birth" required><input type="date" max={new Date().toISOString().slice(0, 10)} value={draft.dateOfBirth} onChange={(event) => update('dateOfBirth', event.target.value)} /></Field><Field label="Joining date" required><input type="date" value={draft.joiningDate} onChange={(event) => update('joiningDate', event.target.value)} /></Field></div></div><div className="staff-form-section"><div className="staff-form-section-heading"><ClipboardList size={15} /><div><strong>Address</strong><span>Current contact address</span></div></div><div className="field-grid"><Field label="Street address" required><input autoComplete="street-address" value={draft.streetAddress} onChange={(event) => update('streetAddress', event.target.value)} maxLength={160} /></Field><Field label="City" required><input autoComplete="address-level2" value={draft.city} onChange={(event) => update('city', event.target.value)} maxLength={100} /></Field><Field label="State / province" required><input autoComplete="address-level1" value={draft.state} onChange={(event) => update('state', event.target.value)} maxLength={100} /></Field><Field label="Postal code" required><input autoComplete="postal-code" value={draft.postalCode} onChange={(event) => update('postalCode', event.target.value)} maxLength={24} /></Field><Field label="Country" required><input autoComplete="country-name" value={draft.country} onChange={(event) => update('country', event.target.value)} maxLength={80} /></Field></div></div><div className="staff-form-section"><div className="staff-form-section-heading"><RoleIcon role={draft.role} /><div><strong>{roleSectionTitle(draft.role)}</strong><span>{roleDescription(draft.role)}</span></div></div><div className="field-grid">{renderRoleFields(draft, update)}</div></div>{!existing && <label className="staff-invite-option"><input type="checkbox" checked={invitationRequested} onChange={(event) => setInvitationRequested(event.target.checked)} /><span><strong>Include an invitation preview</strong><small>For this prototype, no email or account invitation will be sent.</small></span></label>}{existing && <div className="staff-form-note"><ShieldCheck size={14} /><span>Staff ID and role are fixed after profile creation in this prototype.</span></div>}{error && <div className="form-error" role="alert">{error}</div>}<div className="dialog-actions"><button type="button" className="secondary-button" onClick={onCancel}>Cancel</button><button type="button" className="primary-button" onClick={continueToReview}>{"Review profile "}<ChevronRight size={14} /></button></div></form> : <div className="dialog-body review-body staff-review-body"><div className="review-callout"><ShieldCheck size={15} /><span>Review the profile details before saving. No external system or invitation will be updated.</span></div><div className="staff-review-header"><span className="staff-review-avatar"><RoleIcon role={draft.role} /></span><div><strong>{fullName(draft)}</strong><span>{draft.role}{" \u00B7 "}{roleDescription(draft.role)}</span></div></div><div className="review-grid staff-review-grid">{reviewRows.map(([label, value]) => <div className="review-item" key={label}><span>{label}</span><strong>{value || '—'}</strong></div>)}</div>{!existing && <div className="staff-invitation-review"><span>Invitation preview</span><strong>{invitationRequested ? 'Requested — not sent' : 'Not requested'}</strong></div>}<div className="dialog-actions"><button className="secondary-button" onClick={() => setStep(1)}><ChevronLeft size={14} />{" Back"}</button><button className="primary-button" onClick={() => onSave(draft, invitationRequested)}>{existing ? 'Save changes' : 'Create staff profile'}</button></div></div>}</section></div>;
}
function Field({ label, required = false, hint, children }) {
  return <label className="form-field staff-form-field"><span>{label}{required && <i>Required</i>}</span>{required ? markRequired(children) : children}{hint && <small className="form-helper">{hint}</small>}</label>;
}
function markRequired(children) {
  return Children.map(children, (child) => {
    if (!isValidElement(child))
      return child;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    if (typeof child.type === 'string' && ['input', 'select', 'textarea'].includes(child.type)) {
      return cloneElement(child, { required: true });
    }
    const props = child.props;
<<<<<<< HEAD
    return props.children ? cloneElement(child, { children: markRequired(props.children) }) : child;
  });
}
function UserSectionIcon() {
  return <BriefcaseMedical size={15} />;
}
function RoleIcon({ role }) {
  const icons = {
    doctor: Stethoscope,
    receptionist: ClipboardList,
    'lab staff': FlaskAndMicroscope,
    'laboratory staff': FlaskAndMicroscope,
    'radiology staff': ScanLine,
  };
  const normalizedRole = String(role || '')
    .trim()
    .toLowerCase()
    .replace(/[_-]+/g, ' ');
  const Icon = icons[normalizedRole] || BriefcaseMedical;
  return <Icon size={16} />;
}
function FlaskAndMicroscope() {
  return <FlaskConical size={16} />;
}
function roleSectionTitle(role) {
  if (role === 'Doctor') return 'Medical credentials';
  if (role === 'Receptionist') return 'Front desk assignment';
  if (role === 'Lab staff') return 'Laboratory information';
=======
    return props.children
      ? cloneElement(child, { children: markRequired(props.children) })
      : child;
  });
}
function UserSectionIcon() { return <BriefcaseMedical size={15} />; }
function RoleIcon({ role }) {
  const icons = { Doctor: Stethoscope, Receptionist: ClipboardList, 'Lab staff': FlaskAndMicroscope, 'Radiology staff': ScanLine };
  const Icon = icons[role];
  return <Icon size={16} />;
}
function FlaskAndMicroscope() { return <FlaskConical size={16} />; }
function roleSectionTitle(role) {
  if (role === 'Doctor')
    return 'Medical credentials';
  if (role === 'Receptionist')
    return 'Front desk assignment';
  if (role === 'Lab staff')
    return 'Laboratory information';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
  return 'Radiology information';
}
function renderRoleFields(draft, update) {
  if (draft.role === 'Doctor')
<<<<<<< HEAD
    return (
      <>
        <Field label="Professional qualification" required>
          <input
            value={draft.professionalQualification}
            onChange={(event) => update('professionalQualification', event.target.value)}
            maxLength={120}
          />
        </Field>
        <Field label="Specialization" required>
          <input
            value={draft.specialization}
            onChange={(event) => update('specialization', event.target.value)}
            maxLength={120}
          />
        </Field>
        <Field label="Medical registration number" required>
          <input
            value={draft.registrationNumber}
            onChange={(event) => update('registrationNumber', event.target.value)}
            maxLength={80}
          />
        </Field>
        <Field label="Medical council / authority" required>
          <input
            value={draft.registrationAuthority}
            onChange={(event) => update('registrationAuthority', event.target.value)}
            maxLength={100}
          />
        </Field>
        <Field label="Jurisdiction" required>
          <input
            value={draft.registrationJurisdiction}
            onChange={(event) => update('registrationJurisdiction', event.target.value)}
            maxLength={100}
          />
        </Field>
        <Field label="Designation" required>
          <input
            value={draft.designation}
            onChange={(event) => update('designation', event.target.value)}
            maxLength={100}
          />
        </Field>
      </>
    );
  if (draft.role === 'Receptionist')
    return (
      <>
        <Field label="Professional qualification" required>
          <input
            value={draft.professionalQualification}
            onChange={(event) => update('professionalQualification', event.target.value)}
            maxLength={120}
          />
        </Field>
        <Field label="Designation" required>
          <input
            value={draft.designation}
            onChange={(event) => update('designation', event.target.value)}
            maxLength={100}
          />
        </Field>
        <Field label="Desk assignment" required>
          <input
            value={draft.deskAssignment}
            onChange={(event) => update('deskAssignment', event.target.value)}
            maxLength={100}
          />
        </Field>
      </>
    );
  if (draft.role === 'Radiology staff')
    return (
      <>
        <Field label="Professional qualification" required>
          <input
            value={draft.professionalQualification}
            onChange={(event) => update('professionalQualification', event.target.value)}
            maxLength={120}
          />
        </Field>
        <Field label="Medical registration number" required>
          <input
            value={draft.registrationNumber}
            onChange={(event) => update('registrationNumber', event.target.value)}
            maxLength={80}
          />
        </Field>
        <Field label="Medical council / authority" required>
          <input
            value={draft.registrationAuthority}
            onChange={(event) => update('registrationAuthority', event.target.value)}
            maxLength={100}
          />
        </Field>
        <Field label="Jurisdiction" required>
          <input
            value={draft.registrationJurisdiction}
            onChange={(event) => update('registrationJurisdiction', event.target.value)}
            maxLength={100}
          />
        </Field>
        <Field label="Modality expertise" required>
          <input
            value={draft.modalityExpertise}
            onChange={(event) => update('modalityExpertise', event.target.value)}
            maxLength={120}
          />
        </Field>
        <Field label="Designation" required>
          <input
            value={draft.designation}
            onChange={(event) => update('designation', event.target.value)}
            maxLength={100}
          />
        </Field>
        <Field label="Specialization">
          <input
            value={draft.specialization}
            onChange={(event) => update('specialization', event.target.value)}
            maxLength={120}
          />
        </Field>
      </>
    );
  if (draft.role === 'Lab staff')
    return (
      <>
        <Field label="Professional qualification" required>
          <input
            value={draft.professionalQualification}
            onChange={(event) => update('professionalQualification', event.target.value)}
            maxLength={120}
          />
        </Field>
        <Field label="Laboratory section" required>
          <input
            value={draft.labSection}
            onChange={(event) => update('labSection', event.target.value)}
            maxLength={100}
          />
        </Field>
        <Field label="Specialization">
          <input
            value={draft.specialization}
            onChange={(event) => update('specialization', event.target.value)}
            maxLength={120}
          />
        </Field>
        <Field label="Designation" required>
          <input
            value={draft.designation}
            onChange={(event) => update('designation', event.target.value)}
            maxLength={100}
          />
        </Field>
      </>
    );
  return (
    <>
      <Field label="Professional qualification" required>
        <input
          value={draft.professionalQualification}
          onChange={(event) => update('professionalQualification', event.target.value)}
          maxLength={120}
        />
      </Field>
      <Field label="Modality expertise" required>
        <input
          value={draft.modalityExpertise}
          onChange={(event) => update('modalityExpertise', event.target.value)}
          maxLength={120}
        />
      </Field>
      <Field label="Specialization">
        <input
          value={draft.specialization}
          onChange={(event) => update('specialization', event.target.value)}
          maxLength={120}
        />
      </Field>
      <Field label="Designation">
        <input
          value={draft.designation}
          onChange={(event) => update('designation', event.target.value)}
          maxLength={120}
        />
      </Field>
    </>
  );
=======
    return <><Field label="Professional qualification" required><input value={draft.professionalQualification} onChange={(event) => update('professionalQualification', event.target.value)} maxLength={120} /></Field><Field label="Specialization" required><input value={draft.specialization} onChange={(event) => update('specialization', event.target.value)} maxLength={120} /></Field><Field label="Medical registration number" required><input value={draft.registrationNumber} onChange={(event) => update('registrationNumber', event.target.value)} maxLength={80} /></Field><Field label="Medical council / authority" required><input value={draft.registrationAuthority} onChange={(event) => update('registrationAuthority', event.target.value)} maxLength={120} /></Field><Field label="Jurisdiction" required><input value={draft.registrationJurisdiction} onChange={(event) => update('registrationJurisdiction', event.target.value)} maxLength={120} /></Field><Field label="Designation" required><input value={draft.designation} onChange={(event) => update('designation', event.target.value)} maxLength={120} /></Field></>;
  if (draft.role === 'Receptionist')
    return <><Field label="Designation" required><input value={draft.designation} onChange={(event) => update('designation', event.target.value)} maxLength={120} /></Field><Field label="Desk assignment" required><input value={draft.deskAssignment} onChange={(event) => update('deskAssignment', event.target.value)} maxLength={120} /></Field></>;
  if (draft.role === 'Lab staff')
    return <><Field label="Professional qualification" required><input value={draft.professionalQualification} onChange={(event) => update('professionalQualification', event.target.value)} maxLength={120} /></Field><Field label="Laboratory section" required><input value={draft.labSection} onChange={(event) => update('labSection', event.target.value)} maxLength={120} /></Field><Field label="Specialization"><input value={draft.specialization} onChange={(event) => update('specialization', event.target.value)} maxLength={120} /></Field><Field label="Designation"><input value={draft.designation} onChange={(event) => update('designation', event.target.value)} maxLength={120} /></Field></>;
  return <><Field label="Professional qualification" required><input value={draft.professionalQualification} onChange={(event) => update('professionalQualification', event.target.value)} maxLength={120} /></Field><Field label="Modality expertise" required><input value={draft.modalityExpertise} onChange={(event) => update('modalityExpertise', event.target.value)} maxLength={120} /></Field><Field label="Specialization"><input value={draft.specialization} onChange={(event) => update('specialization', event.target.value)} maxLength={120} /></Field><Field label="Designation"><input value={draft.designation} onChange={(event) => update('designation', event.target.value)} maxLength={120} /></Field></>;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
}
function getRoleFields(draft) {
  if (draft.role === 'Doctor')
    return [
<<<<<<< HEAD
      ['Professional qualification', draft.professionalQualification],
      ['Specialization', draft.specialization],
      ['Medical registration number', draft.registrationNumber],
      ['Medical council / authority', draft.registrationAuthority],
      ['Jurisdiction', draft.registrationJurisdiction],
      ['Designation', draft.designation],
    ];
  if (draft.role === 'Receptionist')
    return [
      ['Professional qualification', draft.professionalQualification],
      ['Designation', draft.designation],
      ['Desk assignment', draft.deskAssignment],
    ];
  if (draft.role === 'Radiology staff')
    return [
      ['Professional qualification', draft.professionalQualification],
      ['Medical registration number', draft.registrationNumber],
      ['Medical council / authority', draft.registrationAuthority],
      ['Jurisdiction', draft.registrationJurisdiction],
      ['Modality expertise', draft.modalityExpertise],
      ['Designation', draft.designation],
      ['Specialization', draft.specialization],
    ];
  if (draft.role === 'Lab staff')
    return [
      ['Professional qualification', draft.professionalQualification],
      ['Laboratory section', draft.labSection],
      ['Specialization', draft.specialization],
      ['Designation', draft.designation],
    ];
  return [
    ['Professional qualification', draft.professionalQualification],
    ['Modality expertise', draft.modalityExpertise],
    ['Specialization', draft.specialization],
    ['Designation', draft.designation],
  ];
}
=======
      ['Professional qualification', draft.professionalQualification], ['Specialization', draft.specialization],
      ['Medical registration number', draft.registrationNumber], ['Medical council / authority', draft.registrationAuthority],
      ['Jurisdiction', draft.registrationJurisdiction], ['Designation', draft.designation],
    ];
  if (draft.role === 'Receptionist')
    return [['Designation', draft.designation], ['Desk assignment', draft.deskAssignment]];
  if (draft.role === 'Lab staff')
    return [
      ['Professional qualification', draft.professionalQualification], ['Laboratory section', draft.labSection],
      ['Specialization', draft.specialization], ['Designation', draft.designation],
    ];
  return [
    ['Professional qualification', draft.professionalQualification], ['Modality expertise', draft.modalityExpertise],
    ['Specialization', draft.specialization], ['Designation', draft.designation],
  ];
}
function formatDate(value) {
  if (!value)
    return '—';
  const [year, month, day] = value.split('-').map(Number);
  return new Intl.DateTimeFormat('en', { dateStyle: 'medium', timeZone: 'UTC' }).format(new Date(Date.UTC(year, month - 1, day)));
}
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
