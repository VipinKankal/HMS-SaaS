import './ProfilePage.css';

import { useRef, useState, useEffect } from 'react';
import { X, Mail, Check, MapPin, Pencil, Upload, FileText, KeyRound, Building2, Languages, UserRound, ArrowRight, BadgeCheck, ChevronDown, LockKeyhole, ShieldCheck, CalendarDays, ContactRound, UserRoundCheck, CircleUserRound, } from 'lucide-react';

import { hospitalAdminBranch, hospitalAdminProfileSeed } from '../../lib/hospital-admin-demo-data';

const sections = [
  { id: 'personal', label: 'Personal Information', icon: UserRound },
  { id: 'contact', label: 'Contact Information', icon: ContactRound },
  { id: 'employment', label: 'Employment Information', icon: BadgeCheck },
  { id: 'hospital', label: 'Hospital & Branch', icon: Building2 },
  { id: 'account', label: 'Account Information', icon: CircleUserRound },
  { id: 'security', label: 'Security', icon: LockKeyhole },
  { id: 'preferences', label: 'Preferences', icon: Languages },
];
const profileDefaults = hospitalAdminProfileSeed;
const editableKeysBySection = {
  personal: ['fullName', 'gender', 'dateOfBirth', 'photoUrl'],
  contact: ['mobile', 'alternateMobile', 'alternateEmail', 'residentialAddress', 'emergencyContact'],
  preferences: ['preferredLanguage', 'timeZone', 'dateFormat'],
};
export function HospitalAdminProfile({ profile = profileDefaults, onSave, completion = { isComplete: false, percentage: 76, missingFields: ['Residential address', 'Emergency contact'] }, initialSection = 'personal', }) {
  const [activeSection, setActiveSection] = useState(initialSection);
  const [editingSection, setEditingSection] = useState(null);
  const [draft, setDraft] = useState(profile);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [pendingEmail, setPendingEmail] = useState('');
  const [passwordDraft, setPasswordDraft] = useState({ current: '', next: '', confirm: '' });
  const [passwordMessage, setPasswordMessage] = useState('');
  const photoInput = useRef(null);
  useEffect(() => {
    setDraft(profile);
  }, [profile]);
  useEffect(() => {
    if (sections.some((section) => section.id === initialSection))
      setActiveSection(initialSection);
  }, [initialSection]);
  const isEditing = editingSection === activeSection;
  const activeItem = sections.find((section) => section.id === activeSection) ?? sections[0];
  const beginEditing = () => {
    setDraft(profile);
    setEditingSection(activeSection);
    setError('');
    setNotice('');
  };
  const cancelEditing = () => {
    setDraft(profile);
    setEditingSection(null);
    setError('');
    setNotice('');
  };
  const saveSection = () => {
    setError('');
    if (activeSection === 'contact') {
      if (!isValidEmail(draft.email)) {
        setError('Enter a valid email address.');
        return;
      }
      if (!isValidPhone(draft.mobile)) {
        setError('Enter a valid mobile number.');
        return;
      }
      if (draft.alternateMobile && !isValidPhone(draft.alternateMobile)) {
        setError('Enter a valid alternate mobile number or leave it blank.');
        return;
      }
      if (draft.alternateEmail && !isValidEmail(draft.alternateEmail)) {
        setError('Enter a valid alternate email address or leave it blank.');
        return;
      }
    }
    if (activeSection === 'personal' && !draft.fullName.trim()) {
      setError('Full name is required.');
      return;
    }
    const keys = editableKeysBySection[activeSection] ?? [];
    const updates = Object.fromEntries(keys.map((key) => [key, draft[key]]));
    const emailChanged = activeSection === 'contact' && draft.email.trim().toLowerCase() !== profile.email.toLowerCase();
    const nextProfile = { ...profile, ...updates };
    if (emailChanged) {
      setPendingEmail(draft.email.trim());
      nextProfile.email = profile.email;
    }
    onSave?.(nextProfile);
    setDraft(nextProfile);
    setEditingSection(null);
    setNotice(emailChanged
      ? 'Your other contact details were saved. The current email stays verified until the replacement address is verified.'
      : 'Changes saved in this prototype.');
  };
  const handlePhotoSelect = (event) => {
    const file = event.target.files?.[0];
    if (!file)
      return;
    if (!file.type.startsWith('image/')) {
      setError('Choose an image file for your profile photo.');
      event.target.value = '';
      return;
    }
    const reader = new FileReader();
    reader.onload = () => setDraft((current) => ({ ...current, photoUrl: String(reader.result) }));
    reader.readAsDataURL(file);
    event.target.value = '';
    setError('');
  };
  const previewEmailVerification = () => {
    if (!pendingEmail)
      return;
    const nextProfile = { ...profile, email: pendingEmail };
    onSave?.(nextProfile);
    setDraft(nextProfile);
    setPendingEmail('');
    setNotice('Email verification preview completed. No verification email was sent.');
  };
  const savePasswordPreview = (event) => {
    event.preventDefault();
    setPasswordMessage('');
    if (!passwordDraft.current || !passwordDraft.next || !passwordDraft.confirm) {
      setPasswordMessage('Complete all three fields to preview this workflow.');
      return;
    }
    if (passwordDraft.next !== passwordDraft.confirm) {
      setPasswordMessage('The new password and confirmation do not match.');
      return;
    }
    setPasswordMessage('Validation preview complete. No password was changed in this static prototype.');
    setPasswordDraft({ current: '', next: '', confirm: '' });
  };
  const updateDraft = (key, value) => setDraft((current) => ({ ...current, [key]: value }));
  return (<main className="page-content profile-page">
    <div className="breadcrumbs"><span>Hospital Admin</span><ArrowRight size={13} aria-hidden="true" /><strong>My Profile</strong></div>
    <header className="profile-page-heading">
      <div><span className="eyebrow">ACCOUNT</span><h1>My Profile</h1><p>View and manage your Hospital Admin profile.</p></div>
      <span className="profile-role-chip"><ShieldCheck size={14} aria-hidden="true" /> Hospital Admin</span>
    </header>

    <div className="prototype-note profile-prototype-note">
      <FileText size={14} aria-hidden="true" />
      <span><strong>Static UI prototype</strong><span className="note-divider">·</span>Changes stay in this page session; profile, email, photo, and password actions are not connected to HMS services.</span>
    </div>

    <section className={`profile-completion-summary ${completion.isComplete ? 'is-complete' : ''}`} aria-label="Profile completion">
      <span className="profile-completion-icon">{completion.isComplete ? <UserRoundCheck size={18} /> : <UserRound size={18} />}</span>
      <div className="profile-completion-copy">
        <div><strong>{completion.isComplete ? 'Profile details complete' : 'Profile completion'}</strong><span>{completion.isComplete ? 'All required preview fields are filled.' : `Missing: ${completion.missingFields.join(', ')}`}</span></div>
        <strong className="profile-completion-percent">{completion.percentage}%</strong>
        <div className="profile-progress-track" role="progressbar" aria-label="Profile completion preview" aria-valuemin={0} aria-valuemax={100} aria-valuenow={completion.percentage}><span style={{ width: `${completion.percentage}%` }} /></div>
      </div>
    </section>

    <div className="profile-layout">
      <nav className="profile-section-nav" aria-label="Profile sections">
        <span className="profile-nav-label">PROFILE SETTINGS</span>
        {sections.map(({ id, label, icon: Icon }) => (<button type="button" key={id} className={`profile-nav-item ${activeSection === id ? 'is-active' : ''}`} aria-current={activeSection === id ? 'page' : undefined} onClick={() => { setActiveSection(id); setEditingSection(null); setError(''); setNotice(''); }}>
          <Icon size={16} aria-hidden="true" /><span>{label}</span><ArrowRight size={13} className="profile-nav-arrow" aria-hidden="true" />
        </button>))}
        <div className="profile-nav-note"><LockKeyhole size={14} aria-hidden="true" /><span>Account and hospital assignments are system controlled.</span></div>
      </nav>

      <section className="profile-section-card" aria-labelledby="profile-section-title">
        <div className="profile-section-header">
          <div><span className="eyebrow">{activeSection === 'security' ? 'ACCOUNT PROTECTION' : 'PROFILE DETAILS'}</span><h2 id="profile-section-title">{activeItem.label}</h2></div>
          {['personal', 'contact', 'preferences'].includes(activeSection) && (isEditing ? (<div className="profile-header-actions">
            <button type="button" className="secondary-button" onClick={cancelEditing}><X size={13} aria-hidden="true" /> Cancel</button>
            <button type="button" className="primary-button" onClick={saveSection}><Check size={14} aria-hidden="true" /> Save Changes</button>
          </div>) : (<button type="button" className="secondary-button" onClick={beginEditing}><Pencil size={13} aria-hidden="true" /> Edit</button>))}
        </div>

        {error && <div className="profile-feedback is-error" role="alert">{error}</div>}
        {notice && <div className="profile-feedback is-success" role="status"><Check size={14} aria-hidden="true" />{notice}</div>}

        {activeSection === 'personal' && (<div className="profile-section-body">
          <div className="profile-photo-row">
            <div className="profile-photo" role="img" aria-label={`${profile.fullName} profile photo`}>
              {draft.photoUrl ? <img src={draft.photoUrl} alt="" aria-hidden="true" /> : <span aria-hidden="true">{getInitials(profile.fullName)}</span>}
            </div>
            <div className="profile-photo-copy"><strong>Profile photo</strong><span>Choose an image to preview your profile photo.</span>
              <div className="profile-photo-actions">
                <input ref={photoInput} className="sr-only" type="file" accept="image/*" onChange={handlePhotoSelect} aria-label="Upload profile photo" />
                <button type="button" className="secondary-button" disabled={!isEditing} onClick={() => photoInput.current?.click()}><Upload size={13} aria-hidden="true" /> Change Photo</button>
                <button type="button" className="profile-remove-photo" disabled={!isEditing || !draft.photoUrl} onClick={() => updateDraft('photoUrl', '')}>Remove</button>
              </div>
            </div>
          </div>
          <div className="profile-field-grid">
            <ProfileField label="Full Name" value={draft.fullName} editing={isEditing} onChange={(value) => updateDraft('fullName', value)} />
            <ProfileSelect label="Gender" value={draft.gender} editing={isEditing} onChange={(value) => updateDraft('gender', value)} options={['Female', 'Male', 'Non-binary', 'Prefer not to say']} />
            <ProfileField label="Date of Birth" value={isEditing ? draft.dateOfBirth : formatDate(draft.dateOfBirth)} editing={isEditing} type="date" onChange={(value) => updateDraft('dateOfBirth', value)} />
          </div>
        </div>)}

        {activeSection === 'contact' && (<div className="profile-section-body">
          <div className="profile-contact-note"><Mail size={15} aria-hidden="true" /><span>Changing your email requires verification. Your current verified address remains active until then.</span></div>
          <div className="profile-field-grid">
            <ProfileField label="Email Address" value={draft.email} editing={isEditing} type="email" badge={isEditing ? '' : 'Verified'} onChange={(value) => updateDraft('email', value)} />
            <ProfileField label="Mobile Number" value={draft.mobile} editing={isEditing} type="tel" onChange={(value) => updateDraft('mobile', value)} />
            <ProfileField label="Alternate Mobile Number" value={draft.alternateMobile} editing={isEditing} optional onChange={(value) => updateDraft('alternateMobile', value)} />
            <ProfileField label="Alternate Email" value={draft.alternateEmail} editing={isEditing} optional type="email" onChange={(value) => updateDraft('alternateEmail', value)} />
            <ProfileField label="Residential Address" value={draft.residentialAddress} editing={isEditing} placeholder="Add your residential address" onChange={(value) => updateDraft('residentialAddress', value)} />
            <ProfileField label="Emergency Contact" value={draft.emergencyContact} editing={isEditing} placeholder="Add an emergency contact" onChange={(value) => updateDraft('emergencyContact', value)} />
          </div>
          {pendingEmail && (<div className="pending-email-card">
            <div><Mail size={15} aria-hidden="true" /><span><strong>Verification preview</strong><small>{pendingEmail} is awaiting verification. Current address: {profile.email}</small></span></div>
            <button type="button" className="secondary-button" onClick={previewEmailVerification}>Preview verification</button>
          </div>)}
        </div>)}

        {activeSection === 'employment' && (<div className="profile-section-body">
          <div className="profile-readonly-notice"><BadgeCheck size={15} aria-hidden="true" /><span>Employment details are displayed as read-only in this prototype.</span></div>
          <div className="profile-field-grid">
            <ProfileField label="Designation" value={profile.designation} />
            <ProfileField label="Employment Type" value={profile.employmentType} />
            <ProfileField label="Joining Date" value={formatDate(profile.joiningDate)} />
          </div>
        </div>)}

        {activeSection === 'hospital' && (<div className="profile-section-body">
          <div className="profile-readonly-notice"><MapPin size={15} aria-hidden="true" /><span>Hospital and branch assignment are managed by the system and cannot be changed here.</span></div>
          <div className="profile-field-grid">
            <ProfileField label="Hospital Name" value={hospitalAdminBranch.hospitalName} />
            <ProfileField label="Hospital ID" value={hospitalAdminBranch.hospitalId} />
            <ProfileField label="Branch Name" value={hospitalAdminBranch.name} />
            <ProfileField label="Branch ID" value={hospitalAdminBranch.code} />
            <ProfileField label="Department" value={hospitalAdminBranch.department} />
            <ProfileField label="Work Unit" value={hospitalAdminBranch.workUnit} />
            <ProfileField label="Reporting Manager" value={hospitalAdminBranch.reportingManager} />
          </div>
        </div>)}

        {activeSection === 'account' && (<div className="profile-section-body">
          <div className="profile-readonly-notice"><ShieldCheck size={15} aria-hidden="true" /><span>Account information is system-generated and read-only.</span></div>
          <div className="profile-field-grid">
            <ProfileField label="Account ID" value={profile.accountId} />
            <ProfileField label="Account Created" value={profile.accountCreated} />
            <ProfileField label="Last Login" value={profile.lastLogin} />
            <ProfileField label="Account Status" value={profile.accountStatus} badge={profile.accountStatus} />
            <ProfileField label="Assigned Role" value={profile.role} />
          </div>
        </div>)}

        {activeSection === 'security' && (<form className="profile-section-body" onSubmit={savePasswordPreview}>
          <div className="profile-security-note"><LockKeyhole size={16} aria-hidden="true" /><div><strong>Change Password</strong><span>Use your current password to preview the password update flow. Password values are not saved.</span></div></div>
          <div className="profile-password-fields">
            <ProfileField label="Current Password" value={passwordDraft.current} editing type="password" onChange={(value) => setPasswordDraft((current) => ({ ...current, current: value }))} />
            <ProfileField label="New Password" value={passwordDraft.next} editing type="password" onChange={(value) => setPasswordDraft((current) => ({ ...current, next: value }))} />
            <ProfileField label="Confirm New Password" value={passwordDraft.confirm} editing type="password" onChange={(value) => setPasswordDraft((current) => ({ ...current, confirm: value }))} />
          </div>
          {passwordMessage && <div className={`profile-feedback ${passwordMessage.startsWith('Validation preview') ? 'is-success' : 'is-error'}`} role="status">{passwordMessage}</div>}
          <div className="profile-form-actions"><button type="submit" className="primary-button"><KeyRound size={14} aria-hidden="true" /> Preview Password Change</button></div>
        </form>)}

        {activeSection === 'preferences' && (<div className="profile-section-body">
          <div className="profile-readonly-notice"><Languages size={15} aria-hidden="true" /><span>Preferences are optional and only update this local UI preview.</span></div>
          <div className="profile-field-grid">
            <ProfileSelect label="Preferred Language" value={draft.preferredLanguage} editing={isEditing} onChange={(value) => updateDraft('preferredLanguage', value)} options={['English', 'Hindi', 'Marathi']} />
            <ProfileSelect label="Time Zone" value={draft.timeZone} editing={isEditing} onChange={(value) => updateDraft('timeZone', value)} options={['Asia/Kolkata', 'UTC']} />
            <ProfileSelect label="Date Format" value={draft.dateFormat} editing={isEditing} onChange={(value) => updateDraft('dateFormat', value)} options={['DD/MM/YYYY', 'MM/DD/YYYY', 'YYYY-MM-DD']} />
          </div>
        </div>)}

        <div className="profile-section-footer"><span><CalendarDays size={13} aria-hidden="true" /> Profile details for {profile.accountId}</span><span>Last updated in this preview</span></div>
      </section>
    </div>
  </main>);
}
function ProfileField({ label, value, editing = false, onChange, type = 'text', optional = false, placeholder = '', badge = '' }) {
  return (<label className="profile-field">
    <span className="profile-field-label">{label}{optional && <i>Optional</i>}{badge && <b><BadgeCheck size={11} aria-hidden="true" />{badge}</b>}</span>
    {editing ? (<input type={type} value={value ?? ''} onChange={(event) => onChange?.(event.target.value)} placeholder={placeholder} />) : (<span className={`profile-field-value ${value ? '' : 'is-empty'}`}>{value || 'Not provided'}</span>)}
  </label>);
}
function ProfileSelect({ label, value, editing, onChange, options }) {
  return (<label className="profile-field">
    <span className="profile-field-label">{label}</span>
    {editing ? (<span className="profile-select-wrap"><select value={value} onChange={(event) => onChange(event.target.value)}>{options.map((option) => <option key={option}>{option}</option>)}</select><ChevronDown size={14} aria-hidden="true" /></span>) : (<span className="profile-field-value">{value || 'Not provided'}</span>)}
  </label>);
}
function getInitials(name = '') {
  return name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]).join('').toUpperCase() || 'HA';
}
function isValidEmail(value = '') {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim());
}
function isValidPhone(value = '') {
  const digits = value.replace(/\D/g, '');
  return digits.length >= 7 && digits.length <= 15;
}
function formatDate(value = '') {
  if (!value)
    return 'Not provided';
  return new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric' }).format(new Date(`${value}T00:00:00`));
}
