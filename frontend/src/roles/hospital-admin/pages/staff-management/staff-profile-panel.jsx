'use client';
import { jsx as _jsx, jsxs as _jsxs, Fragment as _Fragment } from "react/jsx-runtime";
import { useEffect } from 'react';
import { BriefcaseMedical, ChevronRight, ClipboardList, Edit3, ShieldCheck, UserRound, UserRoundX, X } from 'lucide-react';
import { fullName, roleDescription } from '../../services/staff-management-data';
export function StaffProfilePanel({ member, onClose, onEdit, onStatus, onRemove }) {
    useEffect(() => {
        const handleKeyDown = (event) => { if (event.key === 'Escape')
            onClose(); };
        window.addEventListener('keydown', handleKeyDown);
        return () => window.removeEventListener('keydown', handleKeyDown);
    }, [onClose]);
    const roleDetails = member.role === 'Doctor' ? [
        ['Professional qualification', member.professionalQualification], ['Specialization', member.specialization],
        ['Medical registration number', member.registrationNumber], ['Medical council / authority', member.registrationAuthority],
        ['Jurisdiction', member.registrationJurisdiction], ['Designation', member.designation],
    ] : member.role === 'Receptionist' ? [
        ['Designation', member.designation], ['Desk assignment', member.deskAssignment],
    ] : member.role === 'Lab staff' ? [
        ['Professional qualification', member.professionalQualification], ['Laboratory section', member.labSection],
        ['Specialization', member.specialization], ['Designation', member.designation],
    ] : [
        ['Professional qualification', member.professionalQualification], ['Modality expertise', member.modalityExpertise],
        ['Specialization', member.specialization], ['Designation', member.designation],
    ];
    return _jsx("div", { className: "drawer-backdrop", onMouseDown: (event) => { if (event.target === event.currentTarget)
            onClose(); }, children: _jsxs("aside", { className: "details-drawer staff-profile-drawer", role: "dialog", "aria-modal": "true", "aria-labelledby": "staff-profile-title", tabIndex: -1, children: [_jsxs("div", { className: "drawer-topline", children: [_jsx("span", { className: "eyebrow", children: "STAFF PROFILE" }), _jsx("button", { className: "icon-button", onClick: onClose, "aria-label": "Close staff profile", children: _jsx(X, { size: 17 }) })] }), _jsxs("div", { className: "drawer-title staff-profile-title", children: [_jsx("span", { className: "drawer-title-icon", children: _jsx(BriefcaseMedical, { size: 19 }) }), _jsxs("div", { children: [_jsx("h2", { id: "staff-profile-title", children: fullName(member) }), _jsxs("span", { children: [member.staffId, " ", _jsx("i", { children: "\u00B7" }), " ", member.role] })] })] }), _jsxs("div", { className: "drawer-status-row", children: [_jsxs("span", { className: `status-pill status-${member.status.toLowerCase()}`, children: [_jsx("span", { className: "status-dot" }), member.status] }), _jsx("span", { className: "staff-profile-role-copy", children: roleDescription(member.role) })] }), member.status === 'Removed' && _jsxs("div", { className: "staff-removed-notice", children: [_jsx(UserRoundX, { size: 15 }), _jsx("span", { children: "This sample profile is marked removed and hidden from the current staff list." })] }), _jsx("div", { className: "drawer-section-title", children: _jsx("span", { children: "PROFILE ACTIONS" }) }), _jsxs("div", { className: "drawer-actions staff-profile-actions", children: [member.status !== 'Removed' && _jsxs(_Fragment, { children: [_jsxs("button", { onClick: onEdit, children: [_jsx("span", { className: "drawer-action-icon edit-action-icon", children: _jsx(Edit3, { size: 15 }) }), _jsxs("span", { children: [_jsx("strong", { children: "Edit profile" }), _jsx("small", { children: "Update staff details and role information" })] }), _jsx(ChevronRight, { size: 15 })] }), _jsxs("button", { onClick: onStatus, children: [_jsx("span", { className: "drawer-action-icon status-action-icon", children: _jsx(ShieldCheck, { size: 15 }) }), _jsxs("span", { children: [_jsx("strong", { children: member.status === 'Active' ? 'Deactivate staff' : 'Reactivate staff' }), _jsx("small", { children: "Change this profile's active roster status" })] }), _jsx(ChevronRight, { size: 15 })] }), _jsxs("button", { className: "remove-action", onClick: onRemove, children: [_jsx("span", { className: "drawer-action-icon remove-action-icon", children: _jsx(UserRoundX, { size: 15 }) }), _jsxs("span", { children: [_jsx("strong", { children: "Remove staff" }), _jsx("small", { children: "Mark this profile as removed" })] }), _jsx(ChevronRight, { size: 15 })] })] }), member.status === 'Removed' && _jsxs("div", { className: "staff-removed-action-copy", children: [_jsx(UserRound, { size: 15 }), " No further actions are available for this removed sample profile."] })] }), _jsx("div", { className: "drawer-divider" }), _jsxs(ProfileSection, { title: "PERSONAL INFORMATION", icon: _jsx(UserRound, { size: 13 }), children: [_jsx(Detail, { label: "First name", value: member.firstName }), _jsx(Detail, { label: "Middle name", value: member.middleName }), _jsx(Detail, { label: "Last name", value: member.lastName }), _jsx(Detail, { label: "Gender", value: member.gender }), _jsx(Detail, { label: "Date of birth", value: formatDate(member.dateOfBirth) }), _jsx(Detail, { label: "Email", value: member.email }), _jsx(Detail, { label: "Mobile", value: member.mobile }), _jsx(Detail, { label: "Address", value: [member.streetAddress, member.city, member.state, member.postalCode, member.country].filter(Boolean).join(', ') })] }), _jsxs(ProfileSection, { title: "EMPLOYMENT", icon: _jsx(ClipboardList, { size: 13 }), children: [_jsx(Detail, { label: "Employment type", value: member.employmentType }), _jsx(Detail, { label: "Joining date", value: formatDate(member.joiningDate) }), _jsx(Detail, { label: "Invitation preview", value: member.invitationRequested ? 'Requested in preview · not sent' : 'Not requested' })] }), _jsx(ProfileSection, { title: `${member.role.toUpperCase()} INFORMATION`, icon: _jsx(BriefcaseMedical, { size: 13 }), children: roleDetails.map(([label, value]) => _jsx(Detail, { label: label, value: value }, label)) }), _jsxs("div", { className: "staff-profile-footer", children: [_jsx(ShieldCheck, { size: 13 }), _jsx("span", { children: "Sample data shown for interface review only." })] })] }) });
}
function ProfileSection({ title, icon, children }) {
    return _jsxs("section", { className: "staff-profile-section", children: [_jsxs("h3", { children: [icon, title] }), _jsx("div", { className: "details-list", children: children })] });
}
function Detail({ label, value }) {
    return _jsxs("div", { className: "detail-row", children: [_jsx("span", { children: label }), _jsx("strong", { children: value || '—' })] });
}
function formatDate(value) {
    if (!value)
        return '—';
    const [year, month, day] = value.split('-').map(Number);
    return new Intl.DateTimeFormat('en', { dateStyle: 'medium', timeZone: 'UTC' }).format(new Date(Date.UTC(year, month - 1, day)));
}
