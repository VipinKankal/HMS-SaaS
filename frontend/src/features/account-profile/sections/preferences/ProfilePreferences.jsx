import { Languages } from 'lucide-react';
import { ProfileSelect } from '../../components/ProfileField';

export function ProfilePreferences({ draft, editing, editableFields, onChange }) {
  const canEdit = (field) => editing && editableFields.includes(field);
  return (
    <>
      <div className="profile-readonly-notice"><Languages size={15} aria-hidden="true" /><span>Preferences are saved to your profile.</span></div>
      <div className="profile-field-grid">
        <ProfileSelect label="Preferred Language" value={draft.preferredLanguage} editing={canEdit('preferredLanguage')} onChange={(value) => onChange('preferredLanguage', value)} options={['English', 'Hindi', 'Marathi']} />
        <ProfileSelect label="Time Zone" value={draft.timeZone} editing={canEdit('timeZone')} onChange={(value) => onChange('timeZone', value)} options={['Asia/Kolkata', 'UTC']} />
        <ProfileSelect label="Date Format" value={draft.dateFormat} editing={canEdit('dateFormat')} onChange={(value) => onChange('dateFormat', value)} options={['DD/MM/YYYY', 'MM/DD/YYYY', 'YYYY-MM-DD']} />
      </div>
    </>
  );
}
