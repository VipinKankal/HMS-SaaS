'use client';
import { jsx as _jsx, jsxs as _jsxs } from "react/jsx-runtime";
import { useMemo, useState } from 'react';
import { Beaker, Check, ChevronRight, FilePlus2, Filter, FlaskConical, Layers3, Microscope, Package, ScanLine, Search, ShieldCheck, Tags, X, } from 'lucide-react';
import { initialClinicalRecords, initialTabs, moduleDefinitions, recordPrefixes } from '../../services/clinical-config-data';
import { ClinicalManagementForm } from './clinical-management-form';
import { ClinicalManagementDetails } from './clinical-management-details';
import { ClinicalWorkflowDialog } from './clinical-workflow-dialog';
const moduleIcon = { laboratory: FlaskConical, radiology: ScanLine, 'ipd-packages': Package };
const typeIcon = {
    'lab-tests': Beaker, 'lab-categories': Tags, 'lab-samples': FlaskConical, 'lab-equipment': Microscope,
    'radiology-services': ScanLine, 'radiology-categories': Tags, 'radiology-modalities': Layers3, 'radiology-equipment': Microscope,
    'ipd-packages': Package, 'ipd-categories': Tags,
};
export function ClinicalConfigManagement({ module }) {
    const definition = moduleDefinitions[module];
    const [records, setRecords] = useState(initialClinicalRecords);
    const [activeTabs, setActiveTabs] = useState(initialTabs);
    const [search, setSearch] = useState('');
    const [statusFilter, setStatusFilter] = useState('All statuses');
    const [selected, setSelected] = useState(null);
    const [formState, setFormState] = useState(null);
    const [workflow, setWorkflow] = useState(null);
    const [notice, setNotice] = useState('');
    const activeType = activeTabs[module];
    const currentRows = records[activeType];
    const currentTab = definition.tabs.find((tab) => tab.id === activeType) ?? definition.tabs[0];
    const filteredRows = useMemo(() => currentRows.filter((record) => {
        const matchesStatus = statusFilter === 'All statuses' || record.status === statusFilter;
        const matchesQuery = !search.trim() || Object.entries(record)
            .filter(([key]) => key !== 'id')
            .map(([, value]) => Array.isArray(value) ? value.join(' ') : String(value ?? ''))
            .join(' ')
            .toLowerCase()
            .includes(search.trim().toLowerCase());
        return matchesStatus && matchesQuery;
    }), [currentRows, search, statusFilter]);
    const primaryRows = records[definition.primaryType];
    const activeCount = primaryRows.filter((record) => record.status === 'Active').length;
    const inactiveCount = primaryRows.length - activeCount;
    const categoryType = definition.tabs.find((tab) => tab.id.includes('categories'))?.id;
    const totalCategories = categoryType ? records[categoryType].length : 0;
    const selectedRecord = selected && definition.tabs.some((tab) => tab.id === selected.type)
        ? records[selected.type].find((record) => record.id === selected.id) ?? null
        : null;
    const Icon = moduleIcon[module];
    const showNotice = (message) => {
        setNotice(message);
        window.setTimeout(() => setNotice(''), 3200);
    };
    const setTab = (type) => {
        setActiveTabs((current) => ({ ...current, [module]: type }));
        setSearch('');
        setStatusFilter('All statuses');
        setSelected(null);
    };
    const getDependencyMessage = (type, record, action) => {
        const dependencyMap = {
            'lab-categories': { type: 'lab-tests', key: 'category', label: 'laboratory test' },
            'lab-samples': { type: 'lab-tests', key: 'sampleType', label: 'laboratory test' },
            'radiology-categories': { type: 'radiology-services', key: 'category', label: 'radiology service' },
            'radiology-modalities': { type: 'radiology-services', key: 'modality', label: 'radiology service' },
            'ipd-categories': { type: 'ipd-packages', key: 'category', label: 'IPD package' },
        };
        const dependency = dependencyMap[type];
        if (!dependency || (action === 'status' && record.status === 'Inactive'))
            return '';
        const references = records[dependency.type].filter((item) => item[dependency.key] === record.name && (action === 'remove' || item.status === 'Active'));
        if (!references.length)
            return '';
        return action === 'remove'
            ? `${references.length} ${dependency.label}${references.length === 1 ? '' : 's'} reference this configuration. Reassign those references before removing it.`
            : `This configuration is used by ${references.length} active ${dependency.label}${references.length === 1 ? '' : 's'}. Deactivate or reassign them first.`;
    };
    const saveRecord = (record, isEdit) => {
        const type = formState.type;
        const prefix = recordPrefixes[type];
        const maxNumber = Math.max(0, ...records[type].map((item) => Number(item.code.split('-').at(-1)) || 0));
        const saved = {
            ...record,
            id: isEdit ? record.id : crypto.randomUUID(),
            code: isEdit ? record.code : `${prefix}-${String(maxNumber + 1).padStart(3, '0')}`,
        };
        setRecords((current) => ({
            ...current,
            [type]: isEdit
                ? current[type].map((item) => item.id === saved.id ? saved : item)
                : [...current[type], saved],
        }));
        setFormState(null);
        showNotice(`${saved.code} ${isEdit ? 'updated' : 'added'} in this preview.`);
    };
    const applyWorkflow = () => {
        if (!workflow)
            return;
        const { action, selected: target } = workflow;
        if (action === 'status') {
            setRecords((current) => ({
                ...current,
                [target.type]: current[target.type].map((record) => record.id === target.id
                    ? { ...record, status: record.status === 'Active' ? 'Inactive' : 'Active' }
                    : record),
            }));
            showNotice(`${workflow.record.code} status changed in this preview.`);
            setSelected(target);
        }
        else {
            setRecords((current) => ({ ...current, [target.type]: current[target.type].filter((record) => record.id !== target.id) }));
            setSelected(null);
            showNotice(`${workflow.record.code} removed from this preview.`);
        }
        setWorkflow(null);
    };
    const openWorkflow = (action, target, record) => {
        setWorkflow({ action, selected: target, record, blocker: getDependencyMessage(target.type, record, action) });
    };
    return _jsxs("div", { className: "page-content clinical-page", children: [_jsxs("div", { className: "breadcrumbs", children: [_jsx("span", { children: "Hospital Admin" }), _jsx(ChevronRight, { size: 13 }), _jsx("span", { children: definition.breadcrumb }), _jsx(ChevronRight, { size: 13 }), _jsx("strong", { children: definition.title })] }), _jsxs("section", { className: "page-heading", children: [_jsxs("div", { children: [_jsxs("div", { className: "title-line", children: [_jsx("h1", { children: definition.title }), _jsxs("span", { className: "management-badge", children: [_jsx(ShieldCheck, { size: 12 }), " Management"] })] }), _jsx("p", { children: definition.description })] }), _jsxs("button", { className: "primary-button", onClick: () => setFormState({ type: activeType }), children: [_jsx(FilePlus2, { size: 16 }), " Add ", singularLabel(currentTab.label)] })] }), _jsxs("div", { className: "prototype-note", children: [_jsx(Icon, { size: 14 }), _jsxs("span", { children: [_jsx("strong", { children: "Static-data prototype" }), _jsx("span", { className: "note-divider", children: "\u00B7" }), " Sample records only; edits stay in this preview and reset when you leave."] })] }), _jsxs("section", { className: "summary-grid", "aria-label": `${definition.title} summary`, children: [_jsx(SummaryCard, { icon: _jsx(Icon, { size: 17 }), label: definition.summaryLabels[0], value: primaryRows.length, supporting: "Configured records", tint: "blue" }), _jsx(SummaryCard, { icon: _jsx(Tags, { size: 17 }), label: definition.summaryLabels[1], value: totalCategories, supporting: "Configuration options", tint: "violet" }), _jsx(SummaryCard, { icon: _jsx(Check, { size: 17 }), label: definition.summaryLabels[2], value: activeCount, supporting: `${inactiveCount} inactive`, tint: "teal" })] }), _jsxs("section", { className: "occupancy-panel clinical-overview", children: [_jsxs("div", { className: "occupancy-head", children: [_jsxs("div", { children: [_jsx("span", { className: "eyebrow", children: "CONFIGURATION SNAPSHOT" }), _jsx("h2", { children: definition.overviewTitle })] }), _jsxs("span", { className: "updated-label", children: [_jsx("span", { className: "live-dot" }), " Static preview data"] })] }), _jsxs("div", { className: "occupancy-content", children: [_jsxs("div", { className: "clinical-status-bar", role: "img", "aria-label": `${activeCount} active and ${inactiveCount} inactive ${module === 'laboratory' ? 'tests' : module === 'radiology' ? 'services' : 'packages'}`, children: [_jsx("span", { className: "clinical-status-active", style: { width: `${primaryRows.length ? activeCount / primaryRows.length * 100 : 0}%` } }), _jsx("span", { className: "clinical-status-inactive", style: { width: `${primaryRows.length ? inactiveCount / primaryRows.length * 100 : 0}%` } })] }), _jsxs("div", { className: "clinical-status-legend", children: [_jsxs("span", { children: [_jsx("i", { className: "clinical-legend-active" }), "Active ", _jsx("strong", { children: activeCount })] }), _jsxs("span", { children: [_jsx("i", { className: "clinical-legend-inactive" }), "Inactive ", _jsx("strong", { children: inactiveCount })] })] })] })] }), _jsxs("section", { className: "records-panel", children: [_jsxs("div", { className: "records-topline", children: [_jsxs("div", { children: [_jsx("span", { className: "eyebrow", children: "CONFIGURATION DIRECTORY" }), _jsxs("h2", { children: ["Manage ", module === 'laboratory' ? 'laboratory settings' : module === 'radiology' ? 'radiology settings' : 'IPD packages'] })] }), _jsxs("span", { className: "record-total", children: [filteredRows.length, " ", filteredRows.length === 1 ? 'record' : 'records'] })] }), _jsx("div", { className: "tabs-row clinical-tabs", role: "tablist", "aria-label": `${definition.title} configuration type`, children: definition.tabs.map((tab) => {
                            const TabIcon = typeIcon[tab.id];
                            return _jsxs("button", { id: `${tab.id}-tab`, role: "tab", "aria-selected": activeType === tab.id, "aria-controls": `${tab.id}-panel`, className: `tab-button ${activeType === tab.id ? 'tab-active' : ''}`, onClick: () => setTab(tab.id), children: [_jsx(TabIcon, { size: 15 }), tab.label, _jsx("span", { className: "tab-count", children: records[tab.id].length })] }, tab.id);
                        }) }), _jsxs("div", { className: "filters-row", children: [_jsxs("label", { className: "search-field", children: [_jsx(Search, { size: 16 }), _jsxs("span", { className: "sr-only", children: ["Search ", currentTab.label.toLowerCase()] }), _jsx("input", { value: search, onChange: (event) => setSearch(event.target.value), placeholder: `Search ${currentTab.label.toLowerCase()} by name or code...` })] }), _jsxs("label", { className: "filter-select", children: [_jsx(Filter, { size: 15 }), _jsx("span", { className: "sr-only", children: "Configuration status" }), _jsxs("select", { value: statusFilter, onChange: (event) => setStatusFilter(event.target.value), children: [_jsx("option", { children: "All statuses" }), _jsx("option", { children: "Active" }), _jsx("option", { children: "Inactive" })] })] }), _jsx("button", { className: "filter-reset", onClick: () => { setSearch(''); setStatusFilter('All statuses'); }, children: "Reset" })] }), _jsx("div", { role: "tabpanel", id: `${activeType}-panel`, "aria-labelledby": `${activeType}-tab`, children: filteredRows.length ? _jsx("div", { className: "table-scroll", children: _jsxs("table", { className: "record-table clinical-table", children: [_jsx("thead", { children: _jsxs("tr", { children: [_jsx("th", { children: singularLabel(currentTab.label) }), currentTab.columns.map((column) => _jsx("th", { children: column.label }, column.key)), _jsx("th", { children: "Status" }), _jsx("th", { children: _jsx("span", { className: "sr-only", children: "Actions" }) })] }) }), _jsx("tbody", { children: filteredRows.map((record) => {
                                            const RowIcon = typeIcon[activeType];
                                            return _jsxs("tr", { children: [_jsx("td", { children: _jsxs("div", { className: "record-primary", children: [_jsx("span", { className: "row-icon clinical-row-icon", children: _jsx(RowIcon, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: record.name }), _jsx("small", { children: record.code })] })] }) }), currentTab.columns.map((column) => _jsx("td", { children: _jsx("span", { className: "clinical-cell", title: displayValue(record[column.key]), children: formatColumn(record, column.key) }) }, column.key)), _jsx("td", { children: _jsx(StatusPill, { status: record.status }) }), _jsx("td", { children: _jsxs("button", { className: "view-action", onClick: () => setSelected({ type: activeType, id: record.id }), children: [_jsx("span", { children: "View details" }), _jsx(ChevronRight, { size: 14 })] }) })] }, record.id);
                                        }) })] }) }) : _jsxs("div", { className: "empty-state", children: [_jsx("div", { className: "empty-icon", children: _jsx(Search, { size: 20 }) }), _jsxs("strong", { children: ["No ", currentTab.label.toLowerCase(), " found"] }), _jsx("span", { children: search || statusFilter !== 'All statuses' ? 'Try a different search or clear your filters.' : `Add a ${singularLabel(currentTab.label).toLowerCase()} to get started.` })] }) }), _jsxs("div", { className: "table-footer", children: [_jsxs("span", { children: ["Showing ", _jsx("strong", { children: filteredRows.length }), " of ", _jsx("strong", { children: currentRows.length }), " ", currentTab.label.toLowerCase()] }), _jsx("span", { className: "static-caption", children: "Static data \u00B7 not connected to a live system" })] })] }), _jsxs("footer", { className: "page-footer", children: [_jsx("span", { children: "Careflow Hospital Administration" }), _jsxs("span", { children: [definition.title, " ", _jsx("i", { children: "\u00B7" }), " Static prototype"] })] }), notice && _jsxs("div", { className: "toast-message", role: "status", children: [_jsx("span", { className: "toast-check", children: "\u2713" }), notice, _jsx("button", { onClick: () => setNotice(''), "aria-label": "Dismiss notification", children: _jsx(X, { size: 15 }) })] }), selectedRecord && selected && _jsx(ClinicalManagementDetails, { type: selected.type, record: selectedRecord, onClose: () => setSelected(null), onEdit: () => setFormState({ type: selected.type, record: selectedRecord }), onStatus: () => openWorkflow('status', selected, selectedRecord), onRemove: () => openWorkflow('remove', selected, selectedRecord) }), formState && _jsx(ClinicalManagementForm, { type: formState.type, existing: formState.record, existingRecords: records[formState.type], onCancel: () => setFormState(null), onSave: saveRecord }, `${formState.type}-${formState.record?.id ?? 'new'}`), workflow && _jsx(ClinicalWorkflowDialog, { action: workflow.action, record: workflow.record, blocker: workflow.blocker, onCancel: () => setWorkflow(null), onConfirm: applyWorkflow })] });
}
function SummaryCard({ icon, label, value, supporting, tint }) {
    return _jsxs("article", { className: "summary-card", children: [_jsx("div", { className: `summary-icon tint-${tint}`, children: icon }), _jsxs("div", { className: "summary-copy", children: [_jsx("span", { children: label }), _jsx("strong", { children: value }), _jsx("small", { children: supporting })] }), _jsxs("div", { className: "summary-spark", "aria-hidden": "true", children: [_jsx("span", {}), _jsx("span", {}), _jsx("span", {}), _jsx("span", {}), _jsx("span", {})] })] });
}
function StatusPill({ status }) {
    return _jsxs("span", { className: `status-pill status-${status.toLowerCase()}`, children: [_jsx("span", { className: "status-dot" }), status] });
}
function singularLabel(label) {
    if (label === 'Categories')
        return 'Category';
    if (label === 'Sample Types')
        return 'Sample type';
    if (label === 'Equipment')
        return 'Equipment';
    return label.endsWith('s') ? label.slice(0, -1) : label;
}
function formatColumn(record, key) {
    const customValueKeys = {
        category: 'customCategory',
        sampleType: 'customSampleType',
        modality: 'customModality',
        region: 'customRegion',
    };
    const customKey = customValueKeys[key];
    const value = record[key] === 'Other' && customKey && record[customKey] ? record[customKey] : record[key];
    if (key === 'turnaround' && typeof value === 'number')
        return `${value} h`;
    if (key === 'duration' && typeof value === 'number')
        return `${value} days`;
    return displayValue(value);
}
function displayValue(value) {
    if (Array.isArray(value))
        return value.length ? value.join(', ') : '—';
    if (value === undefined || value === null || value === '')
        return '—';
    return String(value);
}
