'use client';

import { useEffect } from 'react';
import {
  X,
  Edit3,
  MailPlus,
  UserRoundX,
  ShieldCheck,
  ChevronRight,
} from 'lucide-react';

import { getStaffRoleIcon } from '../staffRoleIcons';
import { fullName, formatStaffDate, roleDescription } from '../../../lib/staff-management-data';

export function StaffProfilePanel({
  member,
  error,
  onClose,
  onEdit,
  onStatus,
  onRemove,
  onResendInvitation,
  onSendPasswordReset,
}) {
  useEffect(() => {
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onClose]);

  const roleDetails =
    member.role === 'Doctor'
      ? [
          ['Professional qualification', member.professionalQualification],
          ['Doctor level', member.doctorLevel],
          ['Experience years', member.experienceYears],
          ['Consultation modes', member.consultationModes],
          ['Specialization', member.specialization],
          ['Medical registration number', member.registrationNumber],
          ['Medical council / authority', member.registrationAuthority],
          ['Jurisdiction', member.registrationJurisdiction],
          ['Designation', member.designation],
        ]
      : member.role === 'Receptionist'
        ? [
            ['Professional qualification', member.professionalQualification],
            ['Designation', member.designation],
            ['Desk assignment', member.deskAssignment],
          ]
        : member.role === 'Lab staff'
          ? [
              ['Professional qualification', member.professionalQualification],
              ['Laboratory section', member.labSection],
              ['Specialization', member.specialization],
              ['Designation', member.designation],
            ]
          : [
              ['Professional qualification', member.professionalQualification],
              ['Medical registration number', member.registrationNumber],
              ['Medical council / authority', member.registrationAuthority],
              ['Jurisdiction', member.registrationJurisdiction],
              ['Modality expertise', member.modalityExpertise],
              ['Specialization', member.specialization],
              ['Designation', member.designation],
            ];
  const address =
    member.residentialAddress ||
    [member.streetAddress, member.city, member.state, member.postalCode, member.country]
      .filter(Boolean)
      .join(', ');
  const status = member.status || 'Unknown';
  const RoleIcon = getStaffRoleIcon(member.role);

  return (
    <div
      className="drawer-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <aside
        className="details-drawer staff-profile-drawer"
        role="dialog"
        aria-modal="true"
        aria-labelledby="staff-profile-title"
        tabIndex={-1}
      >
        <div className="drawer-topline">
          <span className="eyebrow">STAFF PROFILE</span>
          <button className="icon-button" onClick={onClose} aria-label="Close staff profile">
            <X size={17} />
          </button>
        </div>
        <div className="drawer-title staff-profile-title">
          <span className="drawer-title-icon" aria-hidden="true">
            <RoleIcon size={20} />
          </span>
          <div>
            <h2 id="staff-profile-title">{fullName(member)}</h2>
            <span>
              {member.staffId} <i>{'\u00B7'}</i> {member.role}
            </span>
          </div>
        </div>
        {error && (
          <div className="form-error" role="alert">
            {error}
          </div>
        )}
        <div className="drawer-status-row">
          <span className={`status-pill status-${status.toLowerCase().replaceAll(' ', '-')}`}>
            <span className="status-dot" />
            {status}
          </span>
          <span className="staff-profile-role-copy">{roleDescription(member.role)}</span>
        </div>
        <div className="drawer-section-title">
          <span>PROFILE ACTIONS</span>
        </div>
        <div className="drawer-actions staff-profile-actions">
          <button onClick={onEdit}>
            <span className="drawer-action-icon edit-action-icon">
              <Edit3 size={15} />
            </span>
            <span>
              <strong>Edit profile</strong>
              <small>Update all editable staff profile details</small>
            </span>
            <ChevronRight size={15} />
          </button>
          <button onClick={onStatus}>
            <span className="drawer-action-icon status-action-icon">
              <ShieldCheck size={15} />
            </span>
            <span>
              <strong>{status === 'Active' ? 'Deactivate staff' : 'Reactivate staff'}</strong>
              <small>Change this profile&apos;s employment status</small>
            </span>
            <ChevronRight size={15} />
          </button>
          {member.accountStatus === 'Pending Activation' && onResendInvitation && (
            <button onClick={onResendInvitation}>
              <span className="drawer-action-icon status-action-icon">
                <MailPlus size={15} />
              </span>
              <span>
                <strong>Resend activation email</strong>
                <small>Send a new staff account invitation</small>
              </span>
              <ChevronRight size={15} />
            </button>
          )}
          {member.accountStatus === 'Active' && onSendPasswordReset && (
            <button onClick={onSendPasswordReset}>
              <span className="drawer-action-icon status-action-icon">
                <MailPlus size={15} />
              </span>
              <span>
                <strong>Send password reset</strong>
                <small>Email a one-time code to reset this staff account</small>
              </span>
              <ChevronRight size={15} />
            </button>
          )}
          <button className="remove-action" onClick={onRemove}>
            <span className="drawer-action-icon remove-action-icon">
              <UserRoundX size={15} />
            </span>
            <span>
              <strong>Revoke access</strong>
              <small>Retain profile and disable account access</small>
            </span>
            <ChevronRight size={15} />
          </button>
        </div>
        <div className="drawer-divider" />
        <ProfileSection title="PERSONAL INFORMATION">
          <Detail label="First name" value={member.firstName} />
          <Detail label="Middle name" value={member.middleName} />
          <Detail label="Last name" value={member.lastName} />
          <Detail label="Gender" value={member.gender} />
          <Detail label="Date of birth" value={formatStaffDate(member.dateOfBirth)} />
          <Detail label="Email" value={member.email} />
          {member.pendingEmail && <Detail label="Pending email change" value={member.pendingEmail} />}
          <Detail label="Mobile" value={member.mobile} />
          <Detail label="Address" value={address} />
        </ProfileSection>
        <ProfileSection title="EMPLOYMENT">
          <Detail
            label="Department"
            value={member.departmentName || member.departmentNames || member.rolePosition
              || member.departments?.map((department) => department.name).filter(Boolean).join(', ')}
          />
          <Detail label="Employment type" value={member.employmentType} />
          <Detail label="Joining date" value={formatStaffDate(member.joiningDate)} />
          <Detail label="Invitation status" value={member.invitationStatus} />
          <Detail label="Credential status" value={member.credentialStatus} />
          <Detail label="Account status" value={member.accountStatus} />
        </ProfileSection>
        <ProfileSection
          title={`${(member.role || 'Staff').toUpperCase()} INFORMATION`}
         >
          {roleDetails.map(([label, value]) => (
            <Detail label={label} value={value} key={label} />
          ))}
        </ProfileSection>
      </aside>
    </div>
  );
}

function ProfileSection({ title, icon, children }) {
  return (
    <section className="staff-profile-section">
      <h3>
        {icon}
        {title}
      </h3>
      <div className="details-list">{children}</div>
    </section>
  );
}

function Detail({ label, value }) {
  return (
    <div className="detail-row">
      <span>{label}</span>
      <strong>{value || '—'}</strong>
    </div>
  );
}
