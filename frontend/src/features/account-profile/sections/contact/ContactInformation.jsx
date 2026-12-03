import { Mail } from 'lucide-react';
import { ProfileField } from '../../components/ProfileField';

export function ContactInformation({ draft, editing, editableFields, onChange }) {
  const canEdit = (field) => editing && editableFields.includes(field);
  return (
    <>
      <div className="profile-contact-note"><Mail size={15} aria-hidden="true" /><span>Changes to your email and contact information update your HMS account.</span></div>
      <div className="profile-field-grid">
        <ProfileField label="Email Address" value={draft.email} editing={canEdit('email')} type="email" badge={!editing ? 'Verified' : ''} onChange={(value) => onChange('email', value)} />
        <ProfileField label="Mobile Number" value={draft.mobile} editing={canEdit('mobile')} type="tel" onChange={(value) => onChange('mobile', value)} />
        <ProfileField label="Alternate Mobile Number" value={draft.alternateMobile} editing={canEdit('alternateMobile')} optional onChange={(value) => onChange('alternateMobile', value)} />
        <ProfileField label="Alternate Email" value={draft.alternateEmail} editing={canEdit('alternateEmail')} optional type="email" onChange={(value) => onChange('alternateEmail', value)} />
        <ProfileField label="Residential Address" value={draft.residentialAddress} editing={canEdit('residentialAddress')} placeholder="Add your residential address" onChange={(value) => onChange('residentialAddress', value)} />
        <ProfileField label="Emergency Contact" value={draft.emergencyContact} editing={canEdit('emergencyContact')} placeholder="Add an emergency contact" onChange={(value) => onChange('emergencyContact', value)} />
      </div>
    </>
  );
}
