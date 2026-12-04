import { BadgeCheck } from 'lucide-react';
import { ProfileField, ProfileSelect } from '../../components/ProfileField';

export function EmploymentInformation({ draft, editing, editableFields, onChange }) {
  const canEdit = (field) => editing && editableFields.includes(field);
  return (
    <>
      <div className="profile-readonly-notice"><BadgeCheck size={15} aria-hidden="true" /><span>{editableFields.length ? 'Authorized employment fields can be edited.' : 'Employment information is managed by your hospital administrator.'}</span></div>
      <div className="profile-field-grid">
        <ProfileField label="Designation" value={draft.designation} editing={canEdit('designation')} onChange={(value) => onChange('designation', value)} />
        <ProfileSelect label="Employment Type" value={draft.employmentType} editing={canEdit('employmentType')} onChange={(value) => onChange('employmentType', value)} options={['Full-time', 'Part-time', 'Contract', 'Visiting']} />
        <ProfileField label="Joining Date" value={draft.joiningDate} editing={canEdit('joiningDate')} type="date" onChange={(value) => onChange('joiningDate', value)} />
      </div>
    </>
  );
}
