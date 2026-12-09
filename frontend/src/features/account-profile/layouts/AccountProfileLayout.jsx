import '../styles/account-profile.css';

import { useState, useEffect } from 'react';
import {
  Check,
  Building2,
  Languages,
  UserRound,
  ArrowRight,
  BadgeCheck,
  LockKeyhole,
  ShieldCheck,
  ContactRound,
  CalendarDays,
  CircleUserRound,
} from 'lucide-react';

import { ProfileHeader } from '../components/ProfileHeader';
import { ProfileSidebar } from '../components/ProfileSidebar';
import { ProfileSection } from '../components/ProfileSection';
import { ProfileContent } from '../components/ProfileContent';
import { SecuritySettings } from '../sections/security/SecuritySettings';
import { ContactInformation } from '../sections/contact/ContactInformation';
import { AccountInformation } from '../sections/account/AccountInformation';
import { PersonalInformation } from '../sections/personal/PersonalInformation';
import { ProfilePreferences } from '../sections/preferences/ProfilePreferences';
import { OwnershipInformation } from '../sections/ownership/OwnershipInformation';
import { EmploymentInformation } from '../sections/employment/EmploymentInformation';
import { HospitalBranchInformation } from '../sections/hospital-branch/HospitalBranchInformation';

const sections = [
  { id: 'personal', label: 'Personal Information', icon: UserRound },
  { id: 'contact', label: 'Contact Information', icon: ContactRound },
  { id: 'employment', label: 'Employment Information', icon: BadgeCheck },
  { id: 'hospital', label: 'Hospital & Branch', icon: Building2 },
  { id: 'ownership', label: 'Ownership Information', icon: ShieldCheck },
  { id: 'account', label: 'Account Information', icon: CircleUserRound },
  { id: 'security', label: 'Security', icon: LockKeyhole },
  { id: 'preferences', label: 'Preferences', icon: Languages },
];

const profileDefaults = {
  fullName: '',
  gender: '',
  dateOfBirth: '',
  email: '',
  mobile: '',
  alternateMobile: '',
  alternateEmail: '',
  residentialAddress: '',
  emergencyContact: '',
  designation: '',
  employmentType: '',
  joiningDate: '',
  qualification: '',
  specialization: '',
  registrationNumber: '',
  registrationAuthority: '',
  registrationJurisdiction: '',
  doctorLevel: '',
  experienceYears: '',
  consultationModes: '',
  preferredLanguage: '',
  timeZone: '',
  dateFormat: '',
  accountId: '',
  accountCreated: '',
  lastLogin: '',
  accountStatus: '',
  role: '',
  hospitalName: '',
  hospitalId: '',
  branchName: '',
  branchCode: '',
  branchStatus: '',
  branchAddress: '',
  department: '',
  workUnit: '',
  reportingManager: '',
  organizationStatus: '',
  ownerName: '',
  ownerEmail: '',
  ownerMobile: '',
  photoUrl: '',
};

const editableKeysBySection = {
  personal: ['fullName', 'gender', 'dateOfBirth'],
  contact: [
    'email',
    'mobile',
    'alternateMobile',
    'alternateEmail',
    'residentialAddress',
    'emergencyContact',
  ],
  employment: ['designation', 'employmentType', 'joiningDate'],
  preferences: ['preferredLanguage', 'timeZone', 'dateFormat'],
};

function isValidEmail(value = '') {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim());
}

function isValidPhone(value = '') {
  const digits = value.replace(/\D/g, '');
  return digits.length >= 7 && digits.length <= 15;
}

export function AccountProfileLayout({
  profile: profileInput,
  onSave,
  onPhotoUpload,
  onPhotoRemove,
  onChangePassword,
  loading = false,
  loadError = '',
  onRetry,
  initialSection = 'personal',
  roleName = 'Hospital Admin',
  role = 'HOSPITAL_ADMIN',
  editableFieldsBySection = editableKeysBySection,
  showPhotoActions = true,
  embedded = false,
  allowedSections,
}) {
  const profile = profileInput ?? profileDefaults;
  const [activeSection, setActiveSection] = useState(initialSection);
  const [editingSection, setEditingSection] = useState(null);
  const [draft, setDraft] = useState(profile);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  useEffect(() => setDraft(profile), [profile]);
  useEffect(() => setActiveSection(initialSection), [initialSection]);

  const visibleSections = allowedSections
    ? sections.filter((section) => allowedSections.includes(section.id))
    : sections;
  const activeItem =
    visibleSections.find((section) => section.id === activeSection) ?? visibleSections[0];

  useEffect(() => {
    if (
      visibleSections.length &&
      !visibleSections.some((section) => section.id === activeSection)
    ) {
      setActiveSection(visibleSections[0].id);
    }
  }, [allowedSections, activeSection, visibleSections]);

  const editing = editingSection === activeSection;
  const editableFields = editableFieldsBySection[activeSection] ?? [];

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

  const updateDraft = (key, value) => setDraft((current) => ({ ...current, [key]: value }));

  const saveSection = async () => {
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
    if (activeSection === 'personal' && !draft.fullName?.trim()) {
      setError('Full name is required.');
      return;
    }
    if (activeSection === 'employment' && role !== 'HOSPITAL_ADMIN') {
      setError('Employment information is read-only for this role.');
      return;
    }

    const updates = Object.fromEntries(editableFields.map((key) => [key, draft[key]]));
    try {
      if (!onSave) throw new Error('Profile updates are not available.');
      const savedProfile = await onSave({ ...profile, ...updates });
      setDraft(savedProfile ?? { ...profile, ...updates });
      setEditingSection(null);
      setNotice('Changes saved to your account.');
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : 'Unable to save profile changes.');
    }
  };

  const handlePhotoUpload = async (file) => {
    setError('');
    setNotice('');
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      setError('Choose a JPEG, PNG, or WebP image for your profile photo.');
      return;
    }
    if (file.size > 3 * 1024 * 1024) {
      setError('Profile photo must be 3 MB or smaller.');
      return;
    }
    try {
      if (!onPhotoUpload) throw new Error('Profile photo upload is not available.');
      const savedProfile = await onPhotoUpload(file);
      if (savedProfile) setDraft(savedProfile);
      setNotice('Profile photo updated.');
    } catch (photoError) {
      setError(
        photoError instanceof Error ? photoError.message : 'Unable to update profile photo.'
      );
    }
  };

  const handlePhotoRemove = async () => {
    setError('');
    setNotice('');
    try {
      if (!onPhotoRemove) throw new Error('Profile photo removal is not available.');
      const savedProfile = await onPhotoRemove();
      if (savedProfile) setDraft(savedProfile);
      setNotice('Profile photo removed.');
    } catch (photoError) {
      setError(
        photoError instanceof Error ? photoError.message : 'Unable to remove profile photo.'
      );
    }
  };

  const pageClassName = embedded
    ? 'profile-page profile-page-embedded'
    : 'page-content profile-page';
  if (loading && !profileInput) {
    return (
      <main className={pageClassName}>
        <div className="profile-page-inner">
          <div className="profile-load-state" role="status">
            <strong>Loading your profile</strong>
            <span>Retrieving account and branch details.</span>
          </div>
        </div>
      </main>
    );
  }
  if (loadError && !profileInput) {
    return (
      <main className={pageClassName}>
        <div className="profile-page-inner">
          <div className="profile-load-state" role="alert">
            <strong>Your profile could not be loaded</strong>
            <span>{loadError}</span>
            <button type="button" className="filter-reset" onClick={onRetry}>
              Retry
            </button>
          </div>
        </div>
      </main>
    );
  }

  let sectionContent = null;
  if (activeSection === 'personal') {
    sectionContent = (
      <PersonalInformation
        profile={profile}
        draft={draft}
        editing={editing}
        editableFields={editableFields}
        onChange={updateDraft}
        onPhotoUpload={handlePhotoUpload}
        onPhotoRemove={handlePhotoRemove}
        showPhotoActions={showPhotoActions}
      />
    );
  } else if (activeSection === 'contact') {
    sectionContent = (
      <ContactInformation
        draft={draft}
        editing={editing}
        editableFields={editableFields}
        onChange={updateDraft}
      />
    );
  } else if (activeSection === 'employment') {
    sectionContent = (
      <EmploymentInformation
        draft={draft}
        editing={editing}
        editableFields={editableFields}
        onChange={updateDraft}
      />
    );
  } else if (activeSection === 'hospital') {
    sectionContent = <HospitalBranchInformation profile={profile} role={role} />;
  } else if (activeSection === 'ownership') {
    sectionContent = <OwnershipInformation profile={profile} role={role} />;
  } else if (activeSection === 'account') {
    sectionContent = <AccountInformation profile={profile} />;
  } else if (activeSection === 'security') {
    sectionContent = <SecuritySettings onChangePassword={onChangePassword} />;
  } else if (activeSection === 'preferences') {
    sectionContent = (
      <ProfilePreferences
        draft={draft}
        editing={editing}
        editableFields={editableFields}
        onChange={updateDraft}
      />
    );
  }

  return (
    <main className={pageClassName}>
      <div className="profile-page-inner">
        <div className="breadcrumbs">
          <span>{roleName}</span>
          <ArrowRight size={13} aria-hidden="true" />
          <strong>My Profile</strong>
        </div>
        <ProfileHeader roleName={roleName} roleBadge={profile.role || roleName} />
        <div className="profile-layout">
          <ProfileSidebar
            sections={visibleSections}
            activeSection={activeSection}
            onSectionChange={(section) => {
              setActiveSection(section);
              setEditingSection(null);
              setError('');
              setNotice('');
            }}
          />
          <ProfileSection
            title={activeItem?.label}
            activeSection={activeSection}
            canEdit={editableFields.length > 0 && activeSection !== 'security'}
            editing={editing}
            onEdit={beginEditing}
            onSave={saveSection}
            onCancel={cancelEditing}
          >
            {error && (
              <div className="profile-feedback is-error" role="alert">
                {error}
              </div>
            )}
            {notice && (
              <div className="profile-feedback is-success" role="status">
                <Check size={14} aria-hidden="true" />
                {notice}
              </div>
            )}
            <ProfileContent>{sectionContent}</ProfileContent>
            <div className="profile-section-footer">
              <span>
                <CalendarDays size={13} aria-hidden="true" /> Profile details for{' '}
                {profile.accountId}
              </span>
              <span>Managed by your HMS account</span>
            </div>
          </ProfileSection>
        </div>
      </div>
    </main>
  );
}
