import { ShieldCheck } from 'lucide-react';
import { ProfileField } from '../../components/ProfileField';

export function OwnershipInformation({ profile, role }) {
  if (role !== 'HOSPITAL_OWNER') return null;
  return (
    <>
      <div className="profile-readonly-notice"><ShieldCheck size={15} aria-hidden="true" /><span>Ownership information is read-only and derived from the authenticated hospital owner account.</span></div>
      <div className="profile-field-grid">
        <ProfileField label="Organization" value={profile.hospitalName} />
        <ProfileField label="Organization Code" value={profile.hospitalId} />
        <ProfileField label="Organization Status" value={profile.organizationStatus} />
        <ProfileField label="Ownership Role" value={profile.role} />
        <ProfileField label="Registered Owner" value={profile.ownerName} />
        <ProfileField label="Owner Email" value={profile.ownerEmail} />
        <ProfileField label="Owner Mobile" value={profile.ownerMobile} />
      </div>
    </>
  );
}
