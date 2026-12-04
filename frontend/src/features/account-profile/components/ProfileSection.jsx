import { ProfileEditActions } from './ProfileEditActions';

export function ProfileSection({ title, activeSection, canEdit, editing, onEdit, onSave, onCancel, children }) {
  return (
    <section className="profile-section-card" aria-labelledby="profile-section-title">
      <div className="profile-section-header">
        <div>
          <span className="eyebrow">{activeSection === 'security' ? 'ACCOUNT PROTECTION' : 'PROFILE DETAILS'}</span>
          <h2 id="profile-section-title">{title}</h2>
        </div>
        <ProfileEditActions canEdit={canEdit} editing={editing} onEdit={onEdit} onSave={onSave} onCancel={onCancel} />
      </div>
      {children}
    </section>
  );
}
