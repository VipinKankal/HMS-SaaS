import { ArrowRight, LockKeyhole } from 'lucide-react';

export function ProfileSidebar({ sections, activeSection, onSectionChange }) {
  return (
    <nav className="profile-section-nav" aria-label="Profile sections">
      <span className="profile-nav-label">PROFILE SETTINGS</span>
      {sections.map(({ id, label, icon: Icon }) => (
        <button
          type="button"
          key={id}
          className={`profile-nav-item ${activeSection === id ? 'is-active' : ''}`}
          aria-current={activeSection === id ? 'page' : undefined}
          onClick={() => onSectionChange(id)}
        >
          <Icon size={16} aria-hidden="true" />
          <span>{label}</span>
          <ArrowRight size={13} className="profile-nav-arrow" aria-hidden="true" />
        </button>
      ))}
      <div className="profile-nav-note">
        <LockKeyhole size={14} aria-hidden="true" />
        <span>Account and hospital assignments are system controlled.</span>
      </div>
    </nav>
  );
}
