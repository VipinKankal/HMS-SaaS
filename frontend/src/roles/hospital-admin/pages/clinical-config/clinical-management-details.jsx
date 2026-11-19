'use client';
import { jsx as _jsx, jsxs as _jsxs } from "react/jsx-runtime";
import { ChevronRight, Edit3, FileText, ShieldCheck, Trash2, X } from 'lucide-react';
import { recordFields } from '../../services/clinical-config-data';
const recordLabels = {
    'lab-tests': 'Laboratory test', 'lab-categories': 'Test category', 'lab-samples': 'Sample type', 'lab-equipment': 'Laboratory equipment',
    'radiology-services': 'Radiology service', 'radiology-categories': 'Service category', 'radiology-modalities': 'Modality', 'radiology-equipment': 'Radiology equipment',
    'ipd-packages': 'IPD package', 'ipd-categories': 'Package category',
};
export function ClinicalManagementDetails({ type, record, onClose, onEdit, onStatus, onRemove }) {
    const entries = recordFields[type]
        .filter((field) => !field.showWhen || record[field.showWhen.key] === field.showWhen.value)
        .map((field) => ({ label: field.label, value: formatValue(record[field.key]) }))
        .filter((entry) => entry.value !== '—');
    return _jsx("div", { className: "drawer-backdrop", role: "presentation", onMouseDown: (event) => { if (event.target === event.currentTarget)
            onClose(); }, children: _jsxs("aside", { className: "details-drawer", role: "dialog", "aria-modal": "true", "aria-labelledby": "clinical-details-title", children: [_jsxs("div", { className: "drawer-topline", children: [_jsx("span", { className: "eyebrow", children: "CONFIGURATION RECORD" }), _jsx("button", { className: "icon-button", onClick: onClose, "aria-label": "Close details", children: _jsx(X, { size: 18 }) })] }), _jsxs("div", { className: "drawer-title", children: [_jsx("div", { className: "drawer-title-icon", children: _jsx(FileText, { size: 19 }) }), _jsxs("div", { children: [_jsx("h2", { id: "clinical-details-title", children: record.name }), _jsxs("span", { children: [record.code, _jsx("i", { children: "\u00B7" }), recordLabels[type]] })] })] }), _jsxs("div", { className: "drawer-status-row", children: [_jsx(StatusPill, { status: record.status }), _jsx("span", { className: "last-updated", children: "Static preview record" })] }), _jsxs("div", { className: "drawer-section-title", children: [_jsx("span", { children: "RECORD ACTIONS" }), _jsx("span", { children: "4 available" })] }), _jsxs("div", { className: "drawer-actions", children: [_jsxs("button", { onClick: () => document.querySelector('.clinical-details-list')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), children: [_jsx("span", { className: "drawer-action-icon view-action-icon", children: _jsx(FileText, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: "View" }), _jsx("small", { children: "Review record details" })] }), _jsx(ChevronRight, { size: 15 })] }), _jsxs("button", { onClick: onEdit, children: [_jsx("span", { className: "drawer-action-icon edit-action-icon", children: _jsx(Edit3, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: "Edit" }), _jsx("small", { children: "Update configuration" })] }), _jsx(ChevronRight, { size: 15 })] }), _jsxs("button", { onClick: onStatus, children: [_jsx("span", { className: "drawer-action-icon status-action-icon", children: _jsx(ShieldCheck, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: "Change status" }), _jsx("small", { children: "Activate or deactivate" })] }), _jsx(ChevronRight, { size: 15 })] }), _jsxs("button", { className: "remove-action", onClick: onRemove, children: [_jsx("span", { className: "drawer-action-icon remove-action-icon", children: _jsx(Trash2, { size: 16 }) }), _jsxs("span", { children: [_jsx("strong", { children: "Remove" }), _jsx("small", { children: "Remove this configuration" })] }), _jsx(ChevronRight, { size: 15 })] })] }), _jsx("div", { className: "drawer-divider" }), _jsx("div", { className: "drawer-section-title detail-section-title", children: _jsx("span", { children: "DETAILS" }) }), _jsxs("div", { className: "details-list clinical-details-list", children: [_jsx(DetailRow, { label: "Configuration code", value: record.code }), _jsx(DetailRow, { label: "Name", value: record.name }), entries.map((entry) => _jsx(DetailRow, { label: entry.label, value: entry.value }, entry.label)), _jsx(DetailRow, { label: "Configuration status", value: _jsx(StatusPill, { status: record.status }) })] }), _jsxs("div", { className: "drawer-footnote", children: [_jsx(ShieldCheck, { size: 15 }), _jsx("span", { children: "This is static preview data. Changes are not saved to a live hospital system." })] })] }) });
}
function DetailRow({ label, value }) {
    return _jsxs("div", { className: "detail-row", children: [_jsx("span", { children: label }), _jsx("strong", { children: value })] });
}
function StatusPill({ status }) {
    return _jsxs("span", { className: `status-pill status-${status.toLowerCase()}`, children: [_jsx("span", { className: "status-dot" }), status] });
}
function formatValue(value) {
    if (Array.isArray(value))
        return value.length ? value.join(', ') : '—';
    if (value === undefined || value === null || value === '')
        return '—';
    if (typeof value === 'number')
        return `${value}`;
    return value;
}
