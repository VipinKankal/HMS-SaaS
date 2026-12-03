import { ShieldCheck } from 'lucide-react';

export function ProfileHeader({ roleName, roleBadge }) {
  return (
    <header className="profile-page-heading">
      <div>
        <span className="eyebrow">ACCOUNT</span>
        <h1>My Profile</h1>
        <p>View and manage your {roleName} profile.</p>
      </div>
      <span className="profile-role-chip">
        <ShieldCheck size={14} aria-hidden="true" /> {roleBadge || roleName}
      </span>
    </header>
  );
}
