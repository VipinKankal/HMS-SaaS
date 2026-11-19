'use client';
import { jsx as _jsx, jsxs as _jsxs } from "react/jsx-runtime";
import { useMemo, useState } from 'react';
import { Building2, ChevronRight, ClipboardList, FilePlus2, Filter, FlaskConical, Search, ScanLine, ShieldCheck, Sparkles, Stethoscope, UserRound, UsersRound, X, } from 'lucide-react';
import { fullName, initialStaff, rolePosition, staffRoles } from '../../services/staff-management-data';
import { StaffFormDialog } from './staff-form-dialog';
import { StaffProfilePanel } from './staff-profile-panel';
import { StaffWorkflowDialog } from './staff-workflow-dialog';
const roleIcons = {
    Doctor: Stethoscope,
    Receptionist: ClipboardList,
    'Lab staff': FlaskConical,
    'Radiology staff': ScanLine,
};
export function StaffManagement() {
    const [staff, setStaff] = useState(initialStaff);
    const [search, setSearch] = useState('');
    const [roleFilter, setRoleFilter] = useState('All roles');
    const [statusFilter, setStatusFilter] = useState('Current staff');
    const [selectedId, setSelectedId] = useState(null);
    const [formRecord, setFormRecord] = useState(undefined);
    const [workflow, setWorkflow] = useState(null);
    const [notice, setNotice] = useState('');
    const selectedMember = staff.find((member) => member.id === selectedId) ?? null;
    const activeCount = staff.filter((member) => member.status === 'Active').length;
    const inactiveCount = staff.filter((member) => member.status === 'Inactive').length;
    const removedCount = staff.filter((member) => member.status === 'Removed').length;
    const filteredStaff = useMemo(() => {
        const query = search.trim().toLowerCase();
        return staff.filter((member) => {
            const matchesQuery = !query || [member.staffId, fullName(member), member.email, member.mobile, member.role, rolePosition(member)]
                .join(' ').toLowerCase().includes(query);
            const matchesRole = roleFilter === 'All roles' || member.role === roleFilter;
            const matchesStatus = statusFilter === 'Current staff'
                ? member.status !== 'Removed'
                : statusFilter === 'All statuses' || member.status === statusFilter;
            return matchesQuery && matchesRole && matchesStatus;
        });
    }, [roleFilter, search, staff, statusFilter]);
    const showNotice = (message) => {
        setNotice(message);
        window.setTimeout(() => setNotice(''), 3400);
    };
    const saveStaff = (draft, invitationRequested) => {
        if (formRecord) {
            setStaff((current) => current.map((member) => member.id === formRecord.id
                ? { ...member, ...draft }
                : member));
            showNotice('Staff profile updated in this preview.');
        }
        else {
            const nextNumber = Math.max(0, ...staff.map((member) => Number(member.staffId.split('-').at(-1)) || 0)) + 1;
            const newMember = {
                ...draft,
                id: crypto.randomUUID(),
                staffId: `STF-${String(nextNumber).padStart(3, '0')}`,
                status: 'Active',
                invitationRequested,
            };
            setStaff((current) => [newMember, ...current]);
            showNotice(invitationRequested
                ? 'Staff profile added in this preview. No invitation was sent.'
                : 'Staff profile added in this preview.');
        }
        setFormRecord(undefined);
    };
    const applyWorkflow = (reason) => {
        if (!workflow)
            return;
        const { action, member } = workflow;
        setStaff((current) => current.map((item) => item.id === member.id
            ? { ...item, status: action === 'remove' ? 'Removed' : item.status === 'Active' ? 'Inactive' : 'Active' }
            : item));
        if (action === 'status') {
            showNotice(`${member.staffId} status changed in this preview.`);
        }
        else {
            setSelectedId(null);
            showNotice(reason.trim()
                ? `${member.staffId} marked removed in this preview. Removal reason stored only in this session.`
                : `${member.staffId} marked removed in this preview.`);
        }
        setWorkflow(null);
    };
    const resetFilters = () => {
        setSearch('');
        setRoleFilter('All roles');
        setStatusFilter('Current staff');
    };
    return _jsxs("div", { className: "page-content staff-page", children: [_jsxs("div", { className: "breadcrumbs", children: [_jsx("span", { children: "Hospital Admin" }), _jsx(ChevronRight, { size: 13 }), _jsx("span", { children: "Staff & teams" }), _jsx(ChevronRight, { size: 13 }), _jsx("strong", { children: "Staff Management" })] }), _jsxs("section", { className: "page-heading", children: [_jsxs("div", { children: [_jsxs("div", { className: "title-line", children: [_jsx("h1", { children: "Staff Management" }), _jsxs("span", { className: "management-badge", children: [_jsx(ShieldCheck, { size: 12 }), " Management"] })] }), _jsx("p", { children: "Manage staff profiles and role-specific information for this branch." })] }), _jsxs("button", { className: "primary-button", onClick: () => setFormRecord(null), children: [_jsx(FilePlus2, { size: 16 }), " Add staff"] })] }), _jsxs("div", { className: "prototype-note", children: [_jsx(Sparkles, { size: 14 }), _jsxs("span", { children: [_jsx("strong", { children: "Static-data prototype" }), _jsx("span", { className: "note-divider", children: "\u00B7" }), " Sample records only; changes reset when you leave. No API or invitation is connected."] })] }), _jsxs("section", { className: "summary-grid staff-summary-grid", "aria-label": "Staff summary", children: [_jsx(SummaryCard, { icon: _jsx(UsersRound, { size: 17 }), label: "Total staff", value: activeCount + inactiveCount, supporting: "Current branch", tint: "blue" }), _jsx(SummaryCard, { icon: _jsx(ShieldCheck, { size: 17 }), label: "Active", value: activeCount, supporting: "Current staff", tint: "teal" }), _jsx(SummaryCard, { icon: _jsx(UserRound, { size: 17 }), label: "Inactive", value: inactiveCount, supporting: "Not in active roster", tint: "violet" }), _jsx(SummaryCard, { icon: _jsx(Building2, { size: 17 }), label: "Removed", value: removedCount, supporting: "Hidden from current list", tint: "amber" })] }), _jsxs("section", { className: "records-panel staff-records-panel", "aria-labelledby": "staff-directory-title", children: [_jsxs("div", { className: "records-topline", children: [_jsxs("div", { children: [_jsx("span", { className: "eyebrow", children: "BRANCH DIRECTORY" }), _jsx("h2", { id: "staff-directory-title", children: "Staff directory" })] }), _jsxs("span", { className: "record-total", children: [filteredStaff.length, " ", filteredStaff.length === 1 ? 'profile' : 'profiles'] })] }), _jsx("div", { className: "staff-role-filters", role: "group", "aria-label": "Filter staff by role", children: ['All roles', ...staffRoles].map((role) => {
                            const count = role === 'All roles'
                                ? staff.filter((member) => member.status !== 'Removed').length
                                : staff.filter((member) => member.role === role && member.status !== 'Removed').length;
                            return _jsxs("button", { type: "button", className: `staff-role-filter ${roleFilter === role ? 'is-active' : ''}`, "aria-pressed": roleFilter === role, onClick: () => setRoleFilter(role), children: [role !== 'All roles' && (() => { const Icon = roleIcons[role]; return _jsx(Icon, { size: 14 }); })(), _jsx("span", { children: role }), _jsx("small", { children: count })] }, role);
                        }) }), _jsxs("div", { className: "filters-row staff-filters-row", children: [_jsxs("label", { className: "search-field", children: [_jsx(Search, { size: 16 }), _jsx("span", { className: "sr-only", children: "Search staff profiles" }), _jsx("input", { value: search, onChange: (event) => setSearch(event.target.value), placeholder: "Search by name, ID, email, or mobile..." })] }), _jsxs("label", { className: "filter-select", children: [_jsx(Filter, { size: 15 }), _jsx("span", { className: "sr-only", children: "Staff status" }), _jsxs("select", { value: statusFilter, onChange: (event) => setStatusFilter(event.target.value), children: [_jsx("option", { children: "Current staff" }), _jsx("option", { children: "All statuses" }), _jsx("option", { children: "Active" }), _jsx("option", { children: "Inactive" }), _jsx("option", { children: "Removed" })] })] }), _jsx("button", { className: "filter-reset", onClick: resetFilters, children: "Reset" })] }), filteredStaff.length ? _jsx("div", { className: "table-scroll", children: _jsxs("table", { className: "record-table staff-table", children: [_jsx("thead", { children: _jsxs("tr", { children: [_jsx("th", { children: "Staff member" }), _jsx("th", { children: "Role" }), _jsx("th", { children: "Contact" }), _jsx("th", { children: "Assignment" }), _jsx("th", { children: "Status" }), _jsx("th", { children: _jsx("span", { className: "sr-only", children: "Actions" }) })] }) }), _jsx("tbody", { children: filteredStaff.map((member) => {
                                        const Icon = roleIcons[member.role];
                                        return _jsxs("tr", { children: [_jsx("td", { children: _jsxs("div", { className: "record-primary", children: [_jsx("span", { className: `row-icon staff-row-icon staff-icon-${member.role.toLowerCase().replaceAll(' ', '-')}`, children: _jsx(Icon, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: fullName(member) }), _jsx("small", { children: member.staffId })] })] }) }), _jsx("td", { children: _jsx("span", { className: "staff-role-label", children: member.role }) }), _jsx("td", { children: _jsxs("div", { className: "staff-contact", children: [_jsx("strong", { children: member.email }), _jsx("small", { children: member.mobile })] }) }), _jsx("td", { children: _jsx("span", { className: "staff-assignment", title: rolePosition(member), children: rolePosition(member) || '—' }) }), _jsx("td", { children: _jsx(StatusPill, { status: member.status }) }), _jsx("td", { children: _jsxs("button", { className: "view-action", onClick: () => setSelectedId(member.id), children: [_jsx("span", { children: "View profile" }), _jsx(ChevronRight, { size: 14 })] }) })] }, member.id);
                                    }) })] }) }) : _jsxs("div", { className: "empty-state", children: [_jsx("div", { className: "empty-icon", children: _jsx(Search, { size: 20 }) }), _jsx("strong", { children: "No staff profiles found" }), _jsx("span", { children: search || roleFilter !== 'All roles' || statusFilter !== 'Current staff' ? 'Try another search or reset the filters.' : 'Add a staff profile to get started.' }), _jsx("button", { className: "secondary-button", onClick: resetFilters, children: "Reset filters" })] }), _jsxs("div", { className: "table-footer", children: [_jsxs("span", { children: ["Showing ", _jsx("strong", { children: filteredStaff.length }), " of ", _jsx("strong", { children: staff.filter((member) => statusFilter === 'All statuses' ? true : statusFilter === 'Current staff' ? member.status !== 'Removed' : member.status === statusFilter).length }), " profiles"] }), _jsx("span", { className: "static-caption", children: "Sample data \u00B7 local preview only" })] })] }), _jsxs("footer", { className: "page-footer", children: [_jsx("span", { children: "Careflow Hospital Administration" }), _jsxs("span", { children: ["Staff Management ", _jsx("i", { children: "\u00B7" }), " Static prototype"] })] }), notice && _jsxs("div", { className: "toast-message", role: "status", children: [_jsx("span", { className: "toast-check", children: "\u2713" }), notice, _jsx("button", { onClick: () => setNotice(''), "aria-label": "Dismiss notification", children: _jsx(X, { size: 15 }) })] }), selectedMember && _jsx(StaffProfilePanel, { member: selectedMember, onClose: () => setSelectedId(null), onEdit: () => setFormRecord(selectedMember), onStatus: () => setWorkflow({ action: 'status', member: selectedMember }), onRemove: () => setWorkflow({ action: 'remove', member: selectedMember }) }), formRecord !== undefined && _jsx(StaffFormDialog, { existing: formRecord ?? undefined, onCancel: () => setFormRecord(undefined), onSave: saveStaff }, formRecord?.id ?? 'new-staff'), workflow && _jsx(StaffWorkflowDialog, { action: workflow.action, member: workflow.member, onCancel: () => setWorkflow(null), onConfirm: applyWorkflow })] });
}
function SummaryCard({ icon, label, value, supporting, tint }) {
    return _jsxs("article", { className: "summary-card", children: [_jsx("div", { className: `summary-icon tint-${tint}`, children: icon }), _jsxs("div", { className: "summary-copy", children: [_jsx("span", { children: label }), _jsx("strong", { children: value }), _jsx("small", { children: supporting })] }), _jsxs("div", { className: "summary-spark", "aria-hidden": "true", children: [_jsx("span", {}), _jsx("span", {}), _jsx("span", {}), _jsx("span", {}), _jsx("span", {})] })] });
}
function StatusPill({ status }) {
    return _jsxs("span", { className: `status-pill status-${status.toLowerCase()}`, children: [_jsx("span", { className: "status-dot" }), status] });
}
