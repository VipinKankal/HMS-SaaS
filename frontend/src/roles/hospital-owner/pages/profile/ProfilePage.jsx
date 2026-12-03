import './ProfilePage.css';

import { useState } from 'react';
import {
  Mail,
  Languages,
  UserRound,
  ArrowRight,
  BadgeCheck,
  LockKeyhole,
  ShieldCheck,
  CalendarDays,
  ContactRound,
  CircleUserRound,
} from 'lucide-react';

const profile = {
  fullName: 'Dr. Ananya Deshmukh',
  gender: 'Female',
  dateOfBirth: '1985-06-14',
  email: 'ananya.deshmukh@carepoint.example',
  mobile: '+91 90000 12345',
  alternateMobile: '+91 90000 54321',
  alternateEmail: 'ananya.alt@carepoint.example',
  residentialAddress: 'Koregaon Park, Pune, Maharashtra',
  emergencyContact: 'Rahul Deshmukh · +91 90000 67890',
  preferredLanguage: 'English',
  timeZone: 'Asia/Kolkata',
  dateFormat: 'DD/MM/YYYY',
  accountId: 'HMS-OWN-2048',
  accountCreated: '2022-03-18',
  lastLogin: '2026-12-03T09:42:00+05:30',
  accountStatus: 'Active',
  role: 'Hospital Owner',
};

const sections = [
  { id: 'personal', label: 'Personal Information', icon: UserRound },
  { id: 'contact', label: 'Contact Information', icon: ContactRound },
  { id: 'account', label: 'Account Information', icon: CircleUserRound },
  { id: 'security', label: 'Security', icon: LockKeyhole },
  { id: 'preferences', label: 'Preferences', icon: Languages },
];

export function HospitalOwnerProfile({ embedded = false }) {
  const [activeSection, setActiveSection] = useState('personal');
  const activeItem = sections.find((section) => section.id === activeSection) ?? sections[0];
  const pageClassName = embedded
    ? 'profile-page profile-page-embedded'
    : 'page-content profile-page';

  return (
    <main className={pageClassName}>
      <div className="breadcrumbs">
        <span>Hospital Owner</span>
        <ArrowRight size={13} aria-hidden="true" />
        <strong>My Profile</strong>
      </div>

      <header className="profile-page-heading">
        <div>
          <span className="eyebrow">ACCOUNT</span>
          <h1>My Profile</h1>
          <p>Demo preview of a Hospital Owner profile.</p>
        </div>
        <span className="profile-role-chip">
          <ShieldCheck size={14} aria-hidden="true" />
          {profile.role} · Demo
        </span>
      </header>

      <div className="profile-layout">
        <nav className="profile-section-nav" aria-label="Profile sections">
          <span className="profile-nav-label">PROFILE SETTINGS</span>
          {sections.map(({ id, label, icon: Icon }) => (
            <button
              type="button"
              key={id}
              className={`profile-nav-item ${activeSection === id ? 'is-active' : ''}`}
              aria-current={activeSection === id ? 'page' : undefined}
              onClick={() => setActiveSection(id)}
            >
              <Icon size={16} aria-hidden="true" />
              <span>{label}</span>
              <ArrowRight size={13} className="profile-nav-arrow" aria-hidden="true" />
            </button>
          ))}
          <div className="profile-nav-note">
            <LockKeyhole size={14} aria-hidden="true" />
            <span>Demo profile only. No account data is changed.</span>
          </div>
        </nav>

        <section className="profile-section-card" aria-labelledby="profile-section-title">
          <div className="profile-section-header">
            <div>
              <span className="eyebrow">
                {activeSection === 'security' ? 'ACCOUNT PROTECTION' : 'DEMO PROFILE'}
              </span>
              <h2 id="profile-section-title">{activeItem.label}</h2>
            </div>
          </div>

          {activeSection === 'personal' && (
            <div className="profile-section-body">
              <div className="profile-photo-row">
                <div className="profile-photo" role="img" aria-label="AD profile initials">
                  <span aria-hidden="true">AD</span>
                </div>
                <div className="profile-photo-copy">
                  <strong>{profile.fullName}</strong>
                  <span>Sample profile information for UI demonstration.</span>
                </div>
              </div>
              <div className="profile-field-grid">
                <ProfileField label="Full Name" value={profile.fullName} />
                <ProfileField label="Gender" value={profile.gender} />
                <ProfileField label="Date of Birth" value={formatDate(profile.dateOfBirth)} />
              </div>
            </div>
          )}

          {activeSection === 'contact' && (
            <div className="profile-section-body">
              <div className="profile-readonly-notice">
                <Mail size={15} aria-hidden="true" />
                <span>These sample contact details are for demonstration only.</span>
              </div>
              <div className="profile-field-grid">
                <ProfileField label="Email Address" value={profile.email} badge="Verified" />
                <ProfileField label="Mobile Number" value={profile.mobile} />
                <ProfileField label="Alternate Mobile Number" value={profile.alternateMobile} />
                <ProfileField label="Alternate Email" value={profile.alternateEmail} />
                <ProfileField label="Residential Address" value={profile.residentialAddress} />
                <ProfileField label="Emergency Contact" value={profile.emergencyContact} />
              </div>
            </div>
          )}

          {activeSection === 'account' && (
            <div className="profile-section-body">
              <div className="profile-readonly-notice">
                <ShieldCheck size={15} aria-hidden="true" />
                <span>Sample account information. All values are read-only.</span>
              </div>
              <div className="profile-field-grid">
                <ProfileField label="Account ID" value={profile.accountId} />
                <ProfileField label="Account Created" value={formatDate(profile.accountCreated)} />
                <ProfileField label="Last Login" value={formatDateTime(profile.lastLogin)} />
                <ProfileField
                  label="Account Status"
                  value={profile.accountStatus}
                  badge={profile.accountStatus}
                />
                <ProfileField label="Assigned Role" value={profile.role} />
              </div>
            </div>
          )}

          {activeSection === 'security' && (
            <div className="profile-section-body">
              <div className="profile-security-note">
                <LockKeyhole size={16} aria-hidden="true" />
                <div>
                  <strong>Account protection</strong>
                  <span>Password management is not available in this demo.</span>
                </div>
              </div>
              <div className="profile-field-grid">
                <ProfileField label="Password" value="••••••••••••" />
                <ProfileField label="Two-Factor Authentication" value="Enabled" />
                <ProfileField label="Last Security Review" value="03 Dec 2026" />
              </div>
            </div>
          )}

          {activeSection === 'preferences' && (
            <div className="profile-section-body">
              <div className="profile-readonly-notice">
                <Languages size={15} aria-hidden="true" />
                <span>Sample display preferences.</span>
              </div>
              <div className="profile-field-grid">
                <ProfileField label="Preferred Language" value={profile.preferredLanguage} />
                <ProfileField label="Time Zone" value={profile.timeZone} />
                <ProfileField label="Date Format" value={profile.dateFormat} />
              </div>
            </div>
          )}

          <div className="profile-section-footer">
            <span>
              <CalendarDays size={13} aria-hidden="true" />
              Demo profile · {profile.accountId}
            </span>
            <span>Sample data only</span>
          </div>
        </section>
      </div>
    </main>
  );
}

function ProfileField({ label, value, badge = '' }) {
  return (
    <div className="profile-field">
      <span className="profile-field-label">
        {label}
        {badge && (
          <b>
            <BadgeCheck size={11} aria-hidden="true" />
            {badge}
          </b>
        )}
      </span>
      <span className="profile-field-value">{value}</span>
    </div>
  );
}

function formatDate(value) {
  const date = new Date(`${value.slice(0, 10)}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? 'Not provided'
    : new Intl.DateTimeFormat('en-GB', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
      }).format(date);
}

function formatDateTime(value) {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? 'Not provided'
    : new Intl.DateTimeFormat('en-GB', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      }).format(date);
}
