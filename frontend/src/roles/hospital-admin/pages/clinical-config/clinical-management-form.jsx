'use client';
import { jsx as _jsx, jsxs as _jsxs } from "react/jsx-runtime";
import { useState } from 'react';
import { ArrowLeft, Check, ChevronDown, Info, X } from 'lucide-react';
import { recordFields } from '../../services/clinical-config-data';
const labels = {
    'lab-tests': 'Laboratory test', 'lab-categories': 'Test category', 'lab-samples': 'Sample type', 'lab-equipment': 'Laboratory equipment',
    'radiology-services': 'Radiology service', 'radiology-categories': 'Service category', 'radiology-modalities': 'Modality', 'radiology-equipment': 'Radiology equipment',
    'ipd-packages': 'IPD package', 'ipd-categories': 'Package category',
};
export function ClinicalManagementForm({ type, existing, existingRecords, onCancel, onSave }) {
    const fields = recordFields[type];
    const label = labels[type];
    const isEdit = Boolean(existing);
    const [step, setStep] = useState('form');
    const [error, setError] = useState('');
    const [draft, setDraft] = useState(() => {
        const defaults = { id: existing?.id ?? '', code: existing?.code ?? '', name: existing?.name ?? '', status: existing?.status ?? 'Active' };
        for (const field of fields) {
            if (existing && existing[field.key] !== undefined)
                defaults[field.key] = existing[field.key];
            else if (field.type === 'multiselect')
                defaults[field.key] = [];
            else if (field.type === 'select')
                defaults[field.key] = field.options?.[0] ?? '';
            else
                defaults[field.key] = '';
        }
        return defaults;
    });
    const update = (key, value) => {
        setDraft((current) => ({ ...current, [key]: value }));
        setError('');
    };
    const validate = () => {
        if (!draft.name.trim())
            return `${label} name is required.`;
        if (existingRecords.some((record) => record.id !== draft.id && record.name.trim().toLowerCase() === draft.name.trim().toLowerCase()))
            return `A ${label.toLowerCase()} with this name already exists.`;
        for (const field of fields) {
            if (field.showWhen && draft[field.showWhen.key] !== field.showWhen.value)
                continue;
            const value = draft[field.key];
            if (field.required && (value === undefined || value === '' || (Array.isArray(value) && value.length === 0)))
                return `${field.label} is required.`;
            if (field.type === 'number' && value !== '' && value !== undefined) {
                const number = Number(value);
                if (!Number.isFinite(number) || number <= 0)
                    return `${field.label} must be greater than zero.`;
            }
        }
        return '';
    };
    const continueToReview = (event) => {
        event.preventDefault();
        const validationMessage = validate();
        if (validationMessage) {
            setError(validationMessage);
            return;
        }
        setStep('review');
    };
    return _jsx("div", { className: "modal-backdrop", role: "presentation", onMouseDown: (event) => { if (event.target === event.currentTarget)
            onCancel(); }, children: _jsxs("section", { className: "form-dialog clinical-form-dialog", role: "dialog", "aria-modal": "true", "aria-labelledby": "clinical-form-title", children: [_jsxs("div", { className: "dialog-header", children: [_jsx("div", { className: "dialog-heading-icon", children: _jsx(Info, { size: 18 }) }), _jsxs("div", { children: [_jsx("span", { className: "eyebrow", children: isEdit ? 'UPDATE CONFIGURATION' : 'NEW CONFIGURATION' }), _jsx("h2", { id: "clinical-form-title", children: step === 'review' ? `Review ${label.toLowerCase()}` : `${isEdit ? 'Edit' : 'Add'} ${label}` })] }), _jsx("button", { className: "dialog-close icon-button", onClick: onCancel, "aria-label": "Close", children: _jsx(X, { size: 18 }) })] }), _jsxs("div", { className: "dialog-progress", children: [_jsxs("span", { className: "progress-step is-complete", children: [_jsx("span", { children: "1" }), "Details"] }), _jsx("i", { className: step === 'review' ? 'progress-line is-complete' : 'progress-line' }), _jsxs("span", { className: `progress-step ${step === 'review' ? 'is-current' : ''}`, children: [_jsx("span", { children: "2" }), "Review"] })] }), step === 'form' ? _jsxs("form", { onSubmit: continueToReview, className: "dialog-body form-body clinical-form-body", children: [_jsxs("div", { className: "readonly-code", children: [_jsxs("div", { children: [_jsxs("span", { children: [label, " code"] }), _jsx("strong", { children: existing?.code ?? 'Auto-generated on save' })] }), _jsx("span", { className: "code-tag", children: "STATIC" })] }), _jsx(Field, { label: `${label} name`, required: true, children: _jsx("input", { autoFocus: true, value: draft.name, onChange: (event) => update('name', event.target.value), placeholder: `Enter ${label.toLowerCase()} name` }) }), fields.filter((field) => !field.showWhen || draft[field.showWhen.key] === field.showWhen.value).map((field) => _jsx(Field, { label: field.label, required: field.required, helper: field.helper, children: field.type === 'select' ? _jsx(SelectField, { value: stringValue(draft[field.key]), onChange: (value) => update(field.key, value), options: field.options ?? [] })
                                : field.type === 'textarea' ? _jsx("textarea", { value: stringValue(draft[field.key]), onChange: (event) => update(field.key, event.target.value), placeholder: field.placeholder, rows: 3 })
                                    : field.type === 'multiselect' ? _jsx(MultiSelectField, { value: arrayValue(draft[field.key]), options: field.options ?? [], onChange: (value) => update(field.key, value) })
                                        : _jsx("input", { type: field.type === 'number' ? 'number' : 'text', min: field.type === 'number' ? 1 : undefined, step: field.type === 'number' ? 1 : undefined, value: stringValue(draft[field.key]), onChange: (event) => update(field.key, field.type === 'number' && event.target.value !== '' ? Number(event.target.value) : event.target.value), placeholder: field.placeholder }) }, field.key)), _jsx(Field, { label: "Configuration status", required: true, children: _jsx(SelectField, { value: draft.status, onChange: (value) => update('status', value), options: ['Active', 'Inactive'] }) }), error && _jsx("div", { className: "form-error", role: "alert", children: error }), _jsxs("div", { className: "dialog-actions", children: [_jsx("button", { type: "button", className: "secondary-button", onClick: onCancel, children: "Cancel" }), _jsxs("button", { type: "submit", className: "primary-button", children: ["Review ", label, _jsx(ChevronDown, { size: 15, className: "rotate-left" })] })] })] }) : _jsxs("div", { className: "dialog-body review-body", children: [_jsxs("div", { className: "review-callout", children: [_jsx(Check, { size: 16 }), _jsxs("span", { children: ["Review the information before saving this ", label.toLowerCase(), "."] })] }), _jsxs("div", { className: "review-grid", children: [_jsx(ReviewItem, { label: `${label} code`, value: existing?.code ?? 'Auto-generated on save' }), _jsx(ReviewItem, { label: `${label} name`, value: draft.name }), fields.filter((field) => !field.showWhen || draft[field.showWhen.key] === field.showWhen.value).map((field) => _jsx(ReviewItem, { label: field.label, value: displayValue(draft[field.key]) }, field.key)), _jsx(ReviewItem, { label: "Configuration status", value: draft.status })] }), _jsxs("div", { className: "preserve-notice", children: [_jsx(Info, { size: 15 }), _jsx("span", { children: "Saving changes only the in-memory static preview. No backend or live records are connected." })] }), _jsxs("div", { className: "dialog-actions", children: [_jsxs("button", { className: "secondary-button", onClick: () => setStep('form'), children: [_jsx(ArrowLeft, { size: 15 }), " Back to edit"] }), _jsxs("button", { className: "primary-button", onClick: () => onSave(draft, isEdit), children: [_jsx(Check, { size: 15 }), isEdit ? `Save ${label}` : 'Confirm & Save'] })] })] })] }) });
}
function Field({ label, required, helper, children }) {
    return _jsxs("label", { className: "form-field", children: [_jsxs("span", { children: [label, required && _jsx("i", { children: "Required" })] }), children, helper && _jsx("small", { className: "form-helper", children: helper })] });
}
function SelectField({ value, onChange, options }) {
    return _jsxs("div", { className: "select-wrap", children: [_jsx("select", { value: value, onChange: (event) => onChange(event.target.value), children: options.map((option) => _jsx("option", { children: option }, option)) }), _jsx(ChevronDown, { size: 14 })] });
}
function MultiSelectField({ value, options, onChange }) {
    return _jsx("div", { className: "clinical-multiselect", children: options.map((option) => _jsxs("label", { children: [_jsx("input", { type: "checkbox", checked: value.includes(option), onChange: (event) => onChange(event.target.checked ? [...value, option] : value.filter((item) => item !== option)) }), _jsx("span", { children: option })] }, option)) });
}
function ReviewItem({ label, value }) { return _jsxs("div", { className: "review-item", children: [_jsx("span", { children: label }), _jsx("strong", { children: value || '—' })] }); }
function stringValue(value) { return value === undefined || value === null || Array.isArray(value) ? '' : String(value); }
function arrayValue(value) { return Array.isArray(value) ? value : []; }
function displayValue(value) { return Array.isArray(value) ? value.length ? value.join(', ') : 'Not configured' : value === undefined || value === '' ? '—' : String(value); }
