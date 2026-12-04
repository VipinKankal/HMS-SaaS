import { ShieldCheck } from 'lucide-react';

import { ProfileField } from '../../components/ProfileField';

export function formatDate(value = '') {
  if (!value) return 'Not provided';
  const date = new Date(`${value.slice(0, 10)}T00:00:00`);
  return Number.isNaN(date.getTime()) ? 'Not provided'
    : new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric' }).format(date);
}

export function formatDateTime(value = '') {
  if (!value) return 'Not provided';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? 'Not provided'
    : new Intl.DateTimeFormat('en-GB', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' }).format(date);
}

export function AccountInformation({ profile }) {
  return (
    <>
      <div className="profile-readonly-notice"><ShieldCheck size={15} aria-hidden="true" /><span>Account information is system-generated and read-only.</span></div>
      <div className="profile-field-grid">
        <ProfileField label="Account ID" value={profile.accountId} />
        <ProfileField label="Account Created" value={formatDate(profile.accountCreated)} />
        <ProfileField label="Last Login" value={formatDateTime(profile.lastLogin)} />
        <ProfileField label="Account Status" value={profile.accountStatus} badge={profile.accountStatus} />
        <ProfileField label="Assigned Role" value={profile.role} />
      </div>
    </>
  );
}
