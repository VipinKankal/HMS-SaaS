'use client';
import { jsx as _jsx, jsxs as _jsxs, Fragment as _Fragment } from "react/jsx-runtime";
import { useMemo, useState } from 'react';
import { Activity, BedDouble, Bell, Building2, ChevronDown, ChevronRight, CircleHelp, ClipboardList, FilePlus2, Filter, FlaskConical, LayoutDashboard, LifeBuoy, Menu, MoreHorizontal, Package, ScanLine, Search, Settings2, ShieldCheck, SlidersHorizontal, Sparkles, Stethoscope, UserRound, UserRoundCog, X, } from 'lucide-react';
import { bedTypeOptions, initialBeds, initialRooms, initialWards, occupancyOptions, roomTypeOptions, wardTypeOptions } from '../../services/ward-room-bed-data';
import { RecordFormDialog } from './record-form-dialog';
import { RecordDetailsPanel } from './record-details-panel';
import { WorkflowDialog } from './workflow-dialog';
import { ClinicalConfigManagement } from '../clinical-config/clinical-config-management';
import { StaffManagement } from '../staff-management/staff-management';
const tabs = [
    { id: 'ward', label: 'Wards', icon: Building2 },
    { id: 'room', label: 'Rooms', icon: ClipboardList },
    { id: 'bed', label: 'Beds', icon: BedDouble },
];
const HospitalAdminDashboard = () => null;
const HospitalAdminProfile = () => null;
const HospitalAdminNotifications = () => null;
const HospitalAdminAuxiliaryScreen = () => null;
const getInitialRecord = (kind, code) => {
    if (kind === 'ward')
        return { id: crypto.randomUUID(), code, name: '', type: wardTypeOptions[0], customType: '', description: '', status: 'Active' };
    if (kind === 'room')
        return { id: crypto.randomUUID(), code, name: '', wardId: '', type: roomTypeOptions[0], customType: '', capacity: 1, description: '', status: 'Active' };
    return { id: crypto.randomUUID(), code, name: '', wardId: '', roomId: '', type: bedTypeOptions[0], customType: '', status: 'Active', occupancy: 'Available' };
};
export function WardRoomBedManagement() {
    const [wards, setWards] = useState(initialWards);
    const [rooms, setRooms] = useState(initialRooms);
    const [beds, setBeds] = useState(initialBeds);
    const [activeTab, setActiveTab] = useState('ward');
    const [search, setSearch] = useState('');
    const [statusFilter, setStatusFilter] = useState('All statuses');
    const [occupancyFilter, setOccupancyFilter] = useState('All occupancy');
    const [selected, setSelected] = useState(null);
    const [formState, setFormState] = useState(null);
    const [workflow, setWorkflow] = useState(null);
    const [notice, setNotice] = useState('');
    const [sidebarOpen, setSidebarOpen] = useState(false);
    const [activeModule, setActiveModule] = useState('facilities');
    const [clinicalOpen, setClinicalOpen] = useState(true);
    const [facilitiesOpen, setFacilitiesOpen] = useState(true);
    const selectedRecord = useMemo(() => {
        if (!selected)
            return null;
        const rows = selected.kind === 'ward' ? wards : selected.kind === 'room' ? rooms : beds;
        return rows.find((row) => row.id === selected.id) ?? null;
    }, [selected, wards, rooms, beds]);
    const occupancyCounts = useMemo(() => occupancyOptions.reduce((counts, status) => {
        counts[status] = beds.filter((bed) => bed.occupancy === status).length;
        return counts;
    }, {}), [beds]);
    const totalBeds = beds.length;
    const percentages = occupancyOptions.reduce((counts, status) => {
        counts[status] = totalBeds ? Number(((occupancyCounts[status] / totalBeds) * 100).toFixed(1)) : 0;
        return counts;
    }, {});
    const currentRows = useMemo(() => {
        if (activeTab === 'ward')
            return wards;
        if (activeTab === 'room')
            return rooms;
        return beds;
    }, [activeTab, wards, rooms, beds]);
    const filteredRows = currentRows.filter((record) => {
        const term = search.trim().toLowerCase();
        const configMatches = statusFilter === 'All statuses' || record.status === statusFilter;
        const occupancyMatches = activeTab !== 'bed' || occupancyFilter === 'All occupancy' || record.occupancy === occupancyFilter;
        let contentMatches = true;
        if (term) {
            const common = [record.code, record.name, record.type, record.customType];
            if (activeTab === 'ward')
                contentMatches = common.join(' ').toLowerCase().includes(term);
            if (activeTab === 'room') {
                const room = record;
                const wardName = wards.find((ward) => ward.id === room.wardId)?.name ?? '';
                contentMatches = [...common, wardName].join(' ').toLowerCase().includes(term);
            }
            if (activeTab === 'bed') {
                const bed = record;
                const wardName = wards.find((ward) => ward.id === bed.wardId)?.name ?? '';
                const roomName = rooms.find((room) => room.id === bed.roomId)?.name ?? '';
                contentMatches = [...common, wardName, roomName, bed.occupancy].join(' ').toLowerCase().includes(term);
            }
        }
        return contentMatches && configMatches && occupancyMatches;
    });
    const openCreate = () => setFormState({ kind: activeTab });
    const openEdit = (kind, record) => setFormState({ kind, record });
    const selectModule = (module) => {
        setActiveModule(module);
        setSidebarOpen(false);
        setSelected(null);
        setFormState(null);
        setWorkflow(null);
    };
    const saveRecord = (kind, record, isEdit) => {
        const prefix = kind === 'ward' ? 'WRD' : kind === 'room' ? 'ROM' : 'BED';
        const allCodes = [...wards, ...rooms, ...beds].map((item) => item.code);
        const sequence = Math.max(0, ...allCodes.filter((code) => code.startsWith(`${prefix}-`)).map((code) => Number(code.split('-')[1]) || 0)) + 1;
        const savedRecord = { ...record, code: isEdit ? record.code : `${prefix}-${String(sequence).padStart(3, '0')}` };
        if (kind === 'ward') {
            const ward = savedRecord;
            setWards((current) => isEdit ? current.map((item) => item.id === ward.id ? ward : item) : [...current, ward]);
        }
        else if (kind === 'room') {
            const room = savedRecord;
            setRooms((current) => isEdit ? current.map((item) => item.id === room.id ? room : item) : [...current, room]);
        }
        else {
            const bed = savedRecord;
            setBeds((current) => isEdit ? current.map((item) => item.id === bed.id ? bed : item) : [...current, bed]);
        }
        setFormState(null);
        setNotice(`${kind[0].toUpperCase()}${kind.slice(1)} ${isEdit ? 'updated' : 'added'} in this preview.`);
        window.setTimeout(() => setNotice(''), 3200);
    };
    const createRecord = (kind) => getInitialRecord(kind, '');
    const getDependencyMessage = (kind, record, operation) => {
        if (kind === 'ward') {
            const ward = record;
            const wardRooms = rooms.filter((room) => room.wardId === ward.id);
            const wardBeds = beds.filter((bed) => bed.wardId === ward.id);
            if (operation === 'remove' && wardRooms.length)
                return `This ward contains ${wardRooms.length} room${wardRooms.length === 1 ? '' : 's'}. Remove or reassign those rooms first.`;
            if (operation === 'status' && wardRooms.some((room) => room.status === 'Active'))
                return 'This ward has active rooms. Deactivate its rooms before changing the ward status.';
            if (operation === 'remove' && wardBeds.length)
                return 'Beds are still linked to this ward. Historical links are preserved; this record cannot be removed.';
        }
        if (kind === 'room') {
            const room = record;
            const roomBeds = beds.filter((bed) => bed.roomId === room.id);
            if (operation === 'remove' && roomBeds.length)
                return `This room has ${roomBeds.length} configured bed${roomBeds.length === 1 ? '' : 's'}. Reassign or remove them first.`;
            if (operation === 'status' && roomBeds.some((bed) => bed.status === 'Active'))
                return 'This room has active beds. Deactivate its beds before changing the room status.';
        }
        if (kind === 'bed') {
            const bed = record;
            if (operation === 'remove' && bed.occupancy !== 'Available')
                return `Bed is ${bed.occupancy.toLowerCase()}; operationally linked beds cannot be removed.`;
            if (operation === 'status' && bed.occupancy !== 'Available')
                return `Bed is ${bed.occupancy.toLowerCase()}; resolve the operational status before deactivation.`;
        }
        return '';
    };
    const applyWorkflow = (action, kind, record) => {
        if (action === 'status') {
            const updated = { ...record, status: record.status === 'Active' ? 'Inactive' : 'Active' };
            if (kind === 'ward')
                setWards((current) => current.map((item) => item.id === record.id ? updated : item));
            if (kind === 'room')
                setRooms((current) => current.map((item) => item.id === record.id ? updated : item));
            if (kind === 'bed')
                setBeds((current) => current.map((item) => item.id === record.id ? updated : item));
            setNotice(`${record.code} status changed in this preview.`);
            setSelected({ kind, id: record.id });
        }
        else {
            if (kind === 'ward')
                setWards((current) => current.filter((item) => item.id !== record.id));
            if (kind === 'room')
                setRooms((current) => current.filter((item) => item.id !== record.id));
            if (kind === 'bed')
                setBeds((current) => current.filter((item) => item.id !== record.id));
            setSelected(null);
            setNotice(`${record.code} removed from this preview.`);
        }
        window.setTimeout(() => setNotice(''), 3200);
        setWorkflow(null);
    };
    const wardCounts = wards.map((ward) => ({
        ...ward,
        roomCount: rooms.filter((room) => room.wardId === ward.id).length,
        bedCount: beds.filter((bed) => bed.wardId === ward.id).length,
    }));
    return (_jsxs("div", { className: "hms-shell", children: [_jsxs("aside", { className: `hms-sidebar ${sidebarOpen ? 'is-open' : ''}`, children: [_jsxs("div", { className: "brand-lockup", children: [_jsx("div", { className: "brand-symbol", children: _jsx(Activity, { size: 18, strokeWidth: 2.4 }) }), _jsxs("div", { children: [_jsxs("strong", { children: ["care", _jsx("span", { children: "flow" })] }), _jsx("small", { children: "HOSPITAL ADMIN" })] }), _jsx("button", { className: "sidebar-close icon-button", onClick: () => setSidebarOpen(false), "aria-label": "Close navigation", children: _jsx(X, { size: 18 }) })] }), _jsx("div", { className: "sidebar-label", children: "WORKSPACE" }), _jsxs("nav", { className: "side-nav", "aria-label": "Main navigation", children: [_jsxs("button", { className: `nav-item ${activeModule === 'dashboard' ? 'nav-item-active' : ''}`, "aria-current": activeModule === 'dashboard' ? 'page' : undefined, onClick: () => selectModule('dashboard'), children: [_jsx(LayoutDashboard, { size: 17 }), _jsx("span", { children: "Overview" })] }), _jsxs("button", { className: `nav-item ${activeModule === 'laboratory' || activeModule === 'radiology' ? 'nav-item-active' : ''}`, "aria-expanded": clinicalOpen, onClick: () => setClinicalOpen((open) => !open), children: [_jsx(Stethoscope, { size: 17 }), _jsx("span", { children: "Clinical operations" }), _jsx(ChevronDown, { size: 14, className: "nav-chevron" })] }), clinicalOpen && _jsxs("div", { className: "nav-group", children: [_jsxs("button", { className: `nav-subitem ${activeModule === 'laboratory' ? 'nav-subitem-active' : ''}`, "aria-current": activeModule === 'laboratory' ? 'page' : undefined, onClick: () => selectModule('laboratory'), children: [_jsx(FlaskConical, { size: 14 }), "Laboratory Management"] }), _jsxs("button", { className: `nav-subitem ${activeModule === 'radiology' ? 'nav-subitem-active' : ''}`, "aria-current": activeModule === 'radiology' ? 'page' : undefined, onClick: () => selectModule('radiology'), children: [_jsx(ScanLine, { size: 14 }), "Radiology Services"] })] }), _jsxs("button", { className: `nav-item ${activeModule === 'facilities' || activeModule === 'ipd-packages' ? 'nav-item-active' : ''}`, "aria-expanded": facilitiesOpen, onClick: () => setFacilitiesOpen((open) => !open), children: [_jsx(Building2, { size: 17 }), _jsx("span", { children: "Facilities" }), _jsx(ChevronDown, { size: 14, className: "nav-chevron" })] }), facilitiesOpen && _jsxs("div", { className: "nav-group", children: [_jsx("button", { className: `nav-subitem ${activeModule === 'facilities' ? 'nav-subitem-active' : ''}`, "aria-current": activeModule === 'facilities' ? 'page' : undefined, onClick: () => selectModule('facilities'), children: "Ward / Room / Bed" }), _jsxs("button", { className: `nav-subitem ${activeModule === 'ipd-packages' ? 'nav-subitem-active' : ''}`, "aria-current": activeModule === 'ipd-packages' ? 'page' : undefined, onClick: () => selectModule('ipd-packages'), children: [_jsx(Package, { size: 14 }), "IPD Packages"] })] }), _jsxs("button", { className: `nav-item ${activeModule === 'staff' ? 'nav-item-active' : ''}`, "aria-current": activeModule === 'staff' ? 'page' : undefined, onClick: () => selectModule('staff'), children: [_jsx(UserRoundCog, { size: 17 }), _jsx("span", { children: "Staff & teams" })] }), _jsxs("button", { className: "nav-item", children: [_jsx(ShieldCheck, { size: 17 }), _jsx("span", { children: "Access control" })] }), _jsxs("button", { className: "nav-item", children: [_jsx(Settings2, { size: 17 }), _jsx("span", { children: "Configuration" })] }), _jsx("div", { className: "sidebar-label sidebar-label-secondary", children: "ACCOUNT" }), _jsxs("button", { className: `nav-item ${activeModule === 'notifications' ? 'nav-item-active' : ''}`, "aria-current": activeModule === 'notifications' ? 'page' : undefined, onClick: () => selectModule('notifications'), children: [_jsx(Bell, { size: 17 }), _jsx("span", { children: "Notifications" })] }), _jsxs("button", { className: `nav-item ${activeModule === 'profile' ? 'nav-item-active' : ''}`, "aria-current": activeModule === 'profile' ? 'page' : undefined, onClick: () => selectModule('profile'), children: [_jsx(UserRound, { size: 17 }), _jsx("span", { children: "My Profile" })] })] }), _jsx("div", { className: "sidebar-spacer" }), _jsxs("div", { className: "sidebar-help", children: [_jsx("div", { className: "help-icon", children: _jsx(LifeBuoy, { size: 16 }) }), _jsxs("div", { children: [_jsx("strong", { children: "Need a hand?" }), _jsx("span", { children: "Visit the help center" })] }), _jsx(ChevronRight, { size: 15 })] }), _jsxs("div", { className: "profile-row", children: [_jsx("div", { className: "profile-avatar", children: "HA" }), _jsxs("div", { className: "profile-copy", children: [_jsx("strong", { children: "Hospital Admin" }), _jsx("span", { children: "Branch administrator" })] }), _jsx(MoreHorizontal, { size: 18 })] })] }), _jsxs("main", { className: "hms-main", children: [_jsxs("header", { className: "topbar", children: [_jsx("button", { className: "mobile-menu icon-button", onClick: () => setSidebarOpen(true), "aria-label": "Open navigation", children: _jsx(Menu, { size: 19 }) }), _jsxs("div", { className: "topbar-context", children: [_jsx("span", { className: "context-dot" }), " Branch workspace ", _jsx(ChevronDown, { size: 14 })] }), _jsxs("div", { className: "topbar-actions", children: [_jsxs("span", { className: "preview-indicator", children: [_jsx("span", {}), " Preview workspace"] }), _jsx("button", { className: "icon-button help-button", "aria-label": "Help", children: _jsx(CircleHelp, { size: 17 }) }), _jsx("div", { className: "top-avatar", children: "HA" })] })] }), activeModule === 'dashboard' ? _jsx(HospitalAdminDashboard, { onNavigate: selectModule }) : activeModule === 'profile' ? _jsx(HospitalAdminProfile, {}) : activeModule === 'notifications' ? _jsx(HospitalAdminNotifications, { onNavigate: selectModule }) : activeModule === 'branches' || activeModule === 'departments' || activeModule === 'price-management' ? _jsx(HospitalAdminAuxiliaryScreen, { module: activeModule }) : activeModule === 'staff' ? _jsx(StaffManagement, {}) : activeModule === 'facilities' ? _jsxs("div", { className: "page-content", children: [_jsxs("div", { className: "breadcrumbs", children: [_jsx("span", { children: "Hospital Admin" }), _jsx(ChevronRight, { size: 13 }), _jsx("span", { children: "Facilities" }), _jsx(ChevronRight, { size: 13 }), _jsx("strong", { children: "Ward / Room / Bed Management" })] }), _jsxs("section", { className: "page-heading", children: [_jsxs("div", { children: [_jsxs("div", { className: "title-line", children: [_jsx("h1", { children: "Ward / Room / Bed Management" }), _jsxs("span", { className: "management-badge", children: [_jsx(ShieldCheck, { size: 12 }), " Management"] })] }), _jsx("p", { children: "Configure your care spaces and keep bed capacity in view." })] }), _jsxs("button", { className: "primary-button", onClick: openCreate, children: [_jsx(FilePlus2, { size: 16 }), " Add ", activeTab === 'ward' ? 'Ward' : activeTab === 'room' ? 'Room' : 'Bed'] })] }), _jsxs("div", { className: "prototype-note", children: [_jsx(Sparkles, { size: 14 }), _jsxs("span", { children: [_jsx("strong", { children: "Interactive prototype" }), _jsx("span", { className: "note-divider", children: "\u00B7" }), " Sample records only; changes reset when you leave this preview."] })] }), _jsxs("section", { className: "summary-grid", "aria-label": "Facility summary", children: [_jsx(SummaryCard, { icon: _jsx(Building2, { size: 17 }), label: "Total wards", value: wards.length, supporting: `${wards.filter((ward) => ward.status === 'Active').length} active`, tint: "blue" }), _jsx(SummaryCard, { icon: _jsx(ClipboardList, { size: 17 }), label: "Total rooms", value: rooms.length, supporting: `${rooms.filter((room) => room.status === 'Active').length} active`, tint: "violet" }), _jsx(SummaryCard, { icon: _jsx(BedDouble, { size: 17 }), label: "Total beds", value: totalBeds, supporting: `${occupancyCounts.Available} available now`, tint: "teal" })] }), _jsxs("section", { className: "occupancy-panel", children: [_jsxs("div", { className: "occupancy-head", children: [_jsxs("div", { children: [_jsx("span", { className: "eyebrow", children: "CAPACITY SNAPSHOT" }), _jsx("h2", { children: "Bed occupancy overview" })] }), _jsxs("span", { className: "updated-label", children: [_jsx("span", { className: "live-dot" }), " Sample unit status"] })] }), _jsxs("div", { className: "occupancy-content", children: [_jsx("div", { className: "occupancy-track", role: "img", "aria-label": occupancyOptions.map((status) => `${status}: ${occupancyCounts[status]}`).join(', '), children: occupancyOptions.map((status) => _jsx("span", { className: `occupancy-segment segment-${status.toLowerCase()}`, style: { width: `${totalBeds ? (occupancyCounts[status] / totalBeds) * 100 : 0}%` } }, status)) }), _jsx("div", { className: "occupancy-legend", children: occupancyOptions.map((status) => _jsxs("div", { className: "occupancy-stat", children: [_jsx("span", { className: `legend-dot dot-${status.toLowerCase()}` }), _jsx("span", { className: "legend-name", children: status }), _jsx("strong", { children: occupancyCounts[status] }), _jsxs("span", { className: "legend-percent", children: [percentages[status], "%"] })] }, status)) })] })] }), _jsxs("section", { className: "records-panel", children: [_jsxs("div", { className: "records-topline", children: [_jsxs("div", { children: [_jsx("span", { className: "eyebrow", children: "FACILITY DIRECTORY" }), _jsx("h2", { children: "Manage your spaces" })] }), _jsxs("span", { className: "record-total", children: [filteredRows.length, " ", filteredRows.length === 1 ? 'record' : 'records'] })] }), _jsx("div", { className: "tabs-row", role: "tablist", "aria-label": "Facility type", children: tabs.map(({ id, label, icon: Icon }) => _jsxs("button", { role: "tab", "aria-selected": activeTab === id, className: `tab-button ${activeTab === id ? 'tab-active' : ''}`, onClick: () => { setActiveTab(id); setSearch(''); setStatusFilter('All statuses'); setOccupancyFilter('All occupancy'); }, children: [_jsx(Icon, { size: 15 }), label, _jsx("span", { className: "tab-count", children: id === 'ward' ? wards.length : id === 'room' ? rooms.length : beds.length })] }, id)) }), _jsxs("div", { className: "filters-row", children: [_jsxs("label", { className: "search-field", children: [_jsx(Search, { size: 16 }), _jsxs("span", { className: "sr-only", children: ["Search ", activeTab, "s"] }), _jsx("input", { value: search, onChange: (event) => setSearch(event.target.value), placeholder: activeTab === 'ward' ? 'Search by ward name or code...' : activeTab === 'room' ? 'Search rooms, wards or codes...' : 'Search beds, rooms or codes...' })] }), _jsxs("label", { className: "filter-select", children: [_jsx(Filter, { size: 15 }), _jsx("span", { className: "sr-only", children: "Configuration status" }), _jsxs("select", { value: statusFilter, onChange: (event) => setStatusFilter(event.target.value), children: [_jsx("option", { children: "All statuses" }), _jsx("option", { children: "Active" }), _jsx("option", { children: "Inactive" })] })] }), activeTab === 'bed' && _jsxs("label", { className: "filter-select occupancy-filter", children: [_jsx(SlidersHorizontal, { size: 15 }), _jsx("span", { className: "sr-only", children: "Occupancy status" }), _jsxs("select", { value: occupancyFilter, onChange: (event) => setOccupancyFilter(event.target.value), children: [_jsx("option", { children: "All occupancy" }), occupancyOptions.map((status) => _jsx("option", { children: status }, status))] })] }), _jsx("button", { className: "filter-reset", onClick: () => { setSearch(''); setStatusFilter('All statuses'); setOccupancyFilter('All occupancy'); }, children: "Reset" })] }), _jsx(RecordTable, { kind: activeTab, rows: filteredRows, wards: wardCounts, rooms: rooms, beds: beds, onOpen: (record) => setSelected({ kind: activeTab, id: record.id }) }), _jsxs("div", { className: "table-footer", children: [_jsxs("span", { children: ["Showing ", _jsx("strong", { children: filteredRows.length }), " of ", _jsx("strong", { children: currentRows.length }), " ", activeTab, " records"] }), _jsx("span", { className: "static-caption", children: "Sample data \u00B7 not connected to a live system" })] })] }), _jsxs("footer", { className: "page-footer", children: [_jsx("span", { children: "Careflow Hospital Administration" }), _jsxs("span", { children: ["Ward / Room / Bed Management ", _jsx("i", { children: "\u00B7" }), " Prototype"] })] })] }) : _jsx(ClinicalConfigManagement, { module: activeModule })] }), sidebarOpen && _jsx("button", { className: "sidebar-scrim", onClick: () => setSidebarOpen(false), "aria-label": "Close navigation overlay" }), notice && _jsxs("div", { className: "toast-message", role: "status", children: [_jsx("span", { className: "toast-check", children: "\u2713" }), notice, _jsx("button", { onClick: () => setNotice(''), "aria-label": "Dismiss notification", children: _jsx(X, { size: 15 }) })] }), selectedRecord && selected && _jsx(RecordDetailsPanel, { kind: selected.kind, record: selectedRecord, wards: wards, rooms: rooms, beds: beds, onClose: () => setSelected(null), onEdit: () => openEdit(selected.kind, selectedRecord), onStatus: () => setWorkflow({ action: 'status', kind: selected.kind, record: selectedRecord }), onRemove: () => setWorkflow({ action: 'remove', kind: selected.kind, record: selectedRecord }) }), formState && _jsx(RecordFormDialog, { kind: formState.kind, existing: formState.record, wards: wards, rooms: rooms, beds: beds, initialRecord: () => createRecord(formState.kind), onCancel: () => setFormState(null), onSave: (record, isEdit) => saveRecord(formState.kind, record, isEdit) }), workflow && _jsx(WorkflowDialog, { action: workflow.action, kind: workflow.kind, record: workflow.record, blocker: getDependencyMessage(workflow.kind, workflow.record, workflow.action), onCancel: () => setWorkflow(null), onConfirm: () => applyWorkflow(workflow.action, workflow.kind, workflow.record) })] }));
}
function SummaryCard({ icon, label, value, supporting, tint }) {
    return _jsxs("article", { className: "summary-card", children: [_jsx("div", { className: `summary-icon tint-${tint}`, children: icon }), _jsxs("div", { className: "summary-copy", children: [_jsx("span", { children: label }), _jsx("strong", { children: value }), _jsx("small", { children: supporting })] }), _jsxs("div", { className: "summary-spark", "aria-hidden": "true", children: [_jsx("span", {}), _jsx("span", {}), _jsx("span", {}), _jsx("span", {}), _jsx("span", {})] })] });
}
function StatusPill({ status }) {
    return _jsxs("span", { className: `status-pill status-${status.toLowerCase()}`, children: [_jsx("span", { className: "status-dot" }), status] });
}
function RecordTable({ kind, rows, wards, rooms, beds, onOpen }) {
    if (!rows.length)
        return _jsxs("div", { className: "empty-state", children: [_jsx("div", { className: "empty-icon", children: _jsx(Search, { size: 20 }) }), _jsxs("strong", { children: ["No ", kind, " records found"] }), _jsx("span", { children: "Try a different search or clear your filters." })] });
    return (_jsx("div", { className: "table-scroll", children: _jsxs("table", { className: "record-table", children: [_jsx("thead", { children: _jsx("tr", { children: kind === 'ward' ? _jsxs(_Fragment, { children: [_jsx("th", { children: "Ward" }), _jsx("th", { children: "Ward type" }), _jsx("th", { children: "Rooms" }), _jsx("th", { children: "Beds" }), _jsx("th", { children: "Status" }), _jsx("th", { children: _jsx("span", { className: "sr-only", children: "Actions" }) })] }) : kind === 'room' ? _jsxs(_Fragment, { children: [_jsx("th", { children: "Room" }), _jsx("th", { children: "Ward" }), _jsx("th", { children: "Room type" }), _jsx("th", { children: "Capacity" }), _jsx("th", { children: "Bed mix" }), _jsx("th", { children: "Status" }), _jsx("th", { children: _jsx("span", { className: "sr-only", children: "Actions" }) })] }) : _jsxs(_Fragment, { children: [_jsx("th", { children: "Bed" }), _jsx("th", { children: "Ward / room" }), _jsx("th", { children: "Bed type" }), _jsx("th", { children: "Occupancy" }), _jsx("th", { children: "Status" }), _jsx("th", { children: _jsx("span", { className: "sr-only", children: "Actions" }) })] }) }) }), _jsx("tbody", { children: rows.map((record) => {
                        if (kind === 'ward') {
                            const ward = record;
                            const counts = wards.find((item) => item.id === ward.id);
                            return _jsxs("tr", { children: [_jsx("td", { children: _jsxs("div", { className: "record-primary", children: [_jsx("span", { className: "row-icon ward-row-icon", children: _jsx(Building2, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: ward.name }), _jsx("small", { children: ward.code })] })] }) }), _jsx("td", { children: _jsx(TypeLabel, { value: ward.type === 'Other' ? ward.customType : ward.type }) }), _jsx("td", { children: counts?.roomCount ?? 0 }), _jsx("td", { children: _jsx("strong", { className: "numeric-strong", children: counts?.bedCount ?? 0 }) }), _jsx("td", { children: _jsx(StatusPill, { status: ward.status }) }), _jsx("td", { children: _jsxs("button", { className: "view-action", onClick: () => onOpen(ward), children: [_jsx("span", { children: "View details" }), _jsx(ChevronRight, { size: 14 })] }) })] }, ward.id);
                        }
                        if (kind === 'room') {
                            const room = record;
                            const ward = wards.find((item) => item.id === room.wardId);
                            const roomBeds = beds.filter((bed) => bed.roomId === room.id);
                            const stats = roomBeds.reduce((acc, bed) => { acc[bed.occupancy] += 1; return acc; }, { Available: 0, Occupied: 0, Reserved: 0, Maintenance: 0 });
                            return _jsxs("tr", { children: [_jsx("td", { children: _jsxs("div", { className: "record-primary", children: [_jsx("span", { className: "row-icon room-row-icon", children: _jsx(ClipboardList, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: room.name }), _jsx("small", { children: room.code })] })] }) }), _jsx("td", { children: _jsx("span", { className: "muted-cell", children: ward?.name ?? '—' }) }), _jsx("td", { children: _jsx(TypeLabel, { value: room.type === 'Other' ? room.customType : room.type }) }), _jsx("td", { children: _jsxs("strong", { className: "numeric-strong", children: [room.capacity, " beds"] }) }), _jsx("td", { children: _jsxs("div", { className: "mini-bed-mix", children: [_jsxs("span", { className: "mix-available", children: [stats.Available, " avl"] }), _jsxs("span", { className: "mix-occupied", children: [stats.Occupied, " occ"] }), stats.Reserved > 0 && _jsxs("span", { className: "mix-reserved", children: [stats.Reserved, " res"] }), stats.Maintenance > 0 && _jsxs("span", { className: "mix-maintenance", children: [stats.Maintenance, " mnt"] })] }) }), _jsx("td", { children: _jsx(StatusPill, { status: room.status }) }), _jsx("td", { children: _jsxs("button", { className: "view-action", onClick: () => onOpen(room), children: [_jsx("span", { children: "View details" }), _jsx(ChevronRight, { size: 14 })] }) })] }, room.id);
                        }
                        const bed = record;
                        const ward = wards.find((item) => item.id === bed.wardId);
                        const room = rooms.find((item) => item.id === bed.roomId);
                        return _jsxs("tr", { children: [_jsx("td", { children: _jsxs("div", { className: "record-primary", children: [_jsx("span", { className: "row-icon bed-row-icon", children: _jsx(BedDouble, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: bed.name }), _jsx("small", { children: bed.code })] })] }) }), _jsx("td", { children: _jsxs("div", { className: "hierarchy-cell", children: [_jsx("strong", { children: ward?.name ?? '—' }), _jsx("small", { children: room?.name ?? '—' })] }) }), _jsx("td", { children: _jsx(TypeLabel, { value: bed.type === 'Other' ? bed.customType : bed.type }) }), _jsx("td", { children: _jsx(StatusPill, { status: bed.occupancy }) }), _jsx("td", { children: _jsx(StatusPill, { status: bed.status }) }), _jsx("td", { children: _jsxs("button", { className: "view-action", onClick: () => onOpen(bed), children: [_jsx("span", { children: "View details" }), _jsx(ChevronRight, { size: 14 })] }) })] }, bed.id);
                    }) })] }) }));
}
function TypeLabel({ value }) { return _jsx("span", { className: "type-label", children: value }); }
