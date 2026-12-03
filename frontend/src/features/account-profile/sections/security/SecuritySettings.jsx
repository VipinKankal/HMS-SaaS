import { KeyRound, LockKeyhole } from 'lucide-react';
import { useState } from 'react';
import { ProfileField } from '../../components/ProfileField';

export function SecuritySettings({ onChangePassword }) {
  const [draft, setDraft] = useState({ current: '', next: '', confirm: '' });
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (event) => {
    event.preventDefault();
    setMessage('');
    if (!draft.current || !draft.next || !draft.confirm) return setMessage('Complete all three fields.');
    if (draft.next !== draft.confirm) return setMessage('The new password and confirmation do not match.');
    if (draft.next.length < 8) return setMessage('The new password must be at least 8 characters.');
    setBusy(true);
    try {
      await onChangePassword?.({ currentPassword: draft.current, newPassword: draft.next });
      setMessage('Password changed successfully.');
      setDraft({ current: '', next: '', confirm: '' });
    } catch (error) {
      setMessage(error instanceof Error ? error.message : 'Unable to change password.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="profile-section-body" onSubmit={submit}>
      <div className="profile-security-note"><LockKeyhole size={16} aria-hidden="true" /><div><strong>Change Password</strong><span>Enter your current password and choose a new password.</span></div></div>
      <div className="profile-password-fields">
        <ProfileField label="Current Password" value={draft.current} editing type="password" onChange={(value) => setDraft((current) => ({ ...current, current: value }))} />
        <ProfileField label="New Password" value={draft.next} editing type="password" onChange={(value) => setDraft((current) => ({ ...current, next: value }))} />
        <ProfileField label="Confirm New Password" value={draft.confirm} editing type="password" onChange={(value) => setDraft((current) => ({ ...current, confirm: value }))} />
      </div>
      {message && <div className={`profile-feedback ${message.startsWith('Password changed') ? 'is-success' : 'is-error'}`} role="status">{message}</div>}
      <div className="profile-form-actions"><button type="submit" className="primary-button" disabled={busy}><KeyRound size={14} aria-hidden="true" /> {busy ? 'Changing...' : 'Change Password'}</button></div>
    </form>
  );
}
