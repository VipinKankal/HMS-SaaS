import { Check, X, Pencil } from 'lucide-react';

export function ProfileEditActions({ canEdit, editing, onEdit, onSave, onCancel }) {
  if (!canEdit) return null;
  if (!editing) {
    return (
      <button type="button" className="secondary-button" onClick={onEdit}>
        <Pencil size={13} aria-hidden="true" /> Edit
      </button>
    );
  }
  return (
    <div className="profile-header-actions">
      <button type="button" className="secondary-button" onClick={onCancel}>
        <X size={13} aria-hidden="true" /> Cancel
      </button>
      <button type="button" className="primary-button" onClick={onSave}>
        <Check size={14} aria-hidden="true" /> Save Changes
      </button>
    </div>
  );
}
