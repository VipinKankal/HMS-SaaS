import { ProfileAvatar } from '../../components/ProfileAvatar';
import { ProfileField, ProfileSelect } from '../../components/ProfileField';

export function PersonalInformation({ profile, draft, editing, editableFields, onChange, onPhotoUpload, onPhotoRemove, showPhotoActions }) {
  const canEdit = (field) => editing && editableFields.includes(field);
  return (
    <>
      <ProfileAvatar
        name={profile.fullName}
        photoUrl={draft.photoUrl}
        editing={editing}
        showActions={showPhotoActions}
        onUpload={onPhotoUpload}
        onRemove={onPhotoRemove}
      />
      <div className="profile-field-grid">
        <ProfileField label="Full Name" value={draft.fullName} editing={canEdit('fullName')} onChange={(value) => onChange('fullName', value)} />
        <ProfileSelect label="Gender" value={draft.gender} editing={canEdit('gender')} onChange={(value) => onChange('gender', value)} options={['Female', 'Male', 'Non-binary', 'Prefer not to say']} />
        <ProfileField label="Date of Birth" value={draft.dateOfBirth} editing={canEdit('dateOfBirth')} type="date" onChange={(value) => onChange('dateOfBirth', value)} />
      </div>
    </>
  );
}
