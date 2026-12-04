import { MapPin } from 'lucide-react';
import { ProfileField } from '../../components/ProfileField';

export function HospitalBranchInformation({ profile, role }) {
  return (
    <>
      <div className="profile-readonly-notice"><MapPin size={15} aria-hidden="true" /><span>Hospital and branch assignment are managed by the system and cannot be changed here.</span></div>
      <div className="profile-field-grid">
        <ProfileField label="Hospital Name" value={profile.hospitalName} />
        <ProfileField label="Hospital ID" value={profile.hospitalId} />
        <ProfileField label="Branch Name" value={profile.branchName} />
        <ProfileField label="Branch ID" value={profile.branchCode} />
        <ProfileField label="Branch Status" value={profile.branchStatus} />
        <ProfileField label="Branch Address" value={profile.branchAddress} />
        {role !== 'HOSPITAL_OWNER' && (
          <>
            <ProfileField label="Department" value={profile.department} />
            <ProfileField label="Work Unit" value={profile.workUnit} />
            <ProfileField label="Reporting Manager" value={profile.reportingManager} />
          </>
        )}
      </div>
    </>
  );
}
