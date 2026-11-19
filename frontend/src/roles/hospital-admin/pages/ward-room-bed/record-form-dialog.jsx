'use client';
import { jsx as _jsx, jsxs as _jsxs, Fragment as _Fragment } from "react/jsx-runtime";
import { useMemo, useState } from 'react';
import { ArrowLeft, BedDouble, Building2, Check, ChevronDown, ClipboardList, Info, X } from 'lucide-react';
import { bedTypeOptions, roomTypeOptions, wardTypeOptions } from '../../services/ward-room-bed-data';
export function RecordFormDialog({ kind, existing, wards, rooms, beds, initialRecord, onCancel, onSave }) {
    const [record, setRecord] = useState(() => existing ? { ...existing } : initialRecord());
    const [step, setStep] = useState('form');
    const [error, setError] = useState('');
    const isEdit = Boolean(existing);
    const label = kind[0].toUpperCase() + kind.slice(1);
    const Icon = kind === 'ward' ? Building2 : kind === 'room' ? ClipboardList : BedDouble;
    const availableRooms = useMemo(() => rooms.filter((room) => room.wardId === record.wardId && (room.status === 'Active' || room.id === record.roomId)), [rooms, record]);
    const update = (key, value) => {
        setRecord((current) => {
            const next = { ...current, [key]: value };
            if (key === 'wardId' && kind === 'bed')
                next.roomId = '';
            return next;
        });
        setError('');
    };
    const validate = () => {
        const name = record.name.trim();
        if (!name)
            return `${label} name is required.`;
        if (kind === 'room' || kind === 'bed') {
            if (!record.wardId)
                return 'Select a ward to continue.';
        }
        if (kind === 'room') {
            const room = record;
            if (!Number.isInteger(room.capacity) || room.capacity < 1)
                return 'Room capacity must be at least one bed.';
            const configuredBeds = beds.filter((bed) => bed.roomId === room.id).length;
            if (isEdit && room.capacity < configuredBeds)
                return `Capacity cannot be lower than the ${configuredBeds} beds already configured.`;
        }
        if (kind === 'bed') {
            const bed = record;
            if (!bed.roomId)
                return 'Select a room to continue.';
            if (!rooms.some((room) => room.id === bed.roomId && room.wardId === bed.wardId && room.status === 'Active'))
                return 'Choose an active room within the selected ward.';
            const room = rooms.find((item) => item.id === bed.roomId);
            const configuredCount = beds.filter((item) => item.roomId === bed.roomId && item.id !== bed.id).length;
            if (room && configuredCount >= room.capacity && !isEdit)
                return 'This room has reached its configured bed capacity.';
        }
        if (record.type === 'Other' && !record.customType.trim())
            return `Enter a custom ${label.toLowerCase()} type.`;
        const duplicate = kind === 'ward'
            ? wards.some((item) => item.name.trim().toLowerCase() === name.toLowerCase() && item.id !== record.id)
            : kind === 'room'
                ? rooms.some((item) => item.wardId === record.wardId && item.name.trim().toLowerCase() === name.toLowerCase() && item.id !== record.id)
                : beds.some((item) => item.roomId === record.roomId && item.name.trim().toLowerCase() === name.toLowerCase() && item.id !== record.id);
        if (duplicate)
            return `A ${kind} with this name already exists in the selected location.`;
        return '';
    };
    const handleContinue = (event) => {
        event.preventDefault();
        const validationMessage = validate();
        if (validationMessage) {
            setError(validationMessage);
            return;
        }
        setStep('review');
    };
    const getLocation = () => {
        if (kind === 'room')
            return wards.find((ward) => ward.id === record.wardId)?.name ?? '—';
        if (kind === 'bed') {
            const bed = record;
            return `${wards.find((ward) => ward.id === bed.wardId)?.name ?? '—'} / ${rooms.find((room) => room.id === bed.roomId)?.name ?? '—'}`;
        }
        return null;
    };
    const selectedType = record.type === 'Other' ? record.customType : record.type;
    const setStatus = (value) => update('status', value);
    return _jsx("div", { className: "modal-backdrop", role: "presentation", onMouseDown: (event) => { if (event.target === event.currentTarget)
            onCancel(); }, children: _jsxs("section", { className: "form-dialog", role: "dialog", "aria-modal": "true", "aria-labelledby": "form-dialog-title", children: [_jsxs("div", { className: "dialog-header", children: [_jsx("div", { className: "dialog-heading-icon", children: _jsx(Icon, { size: 18 }) }), _jsxs("div", { children: [_jsx("span", { className: "eyebrow", children: isEdit ? 'UPDATE CONFIGURATION' : 'NEW CONFIGURATION' }), _jsx("h2", { id: "form-dialog-title", children: step === 'review' ? `Review ${label.toLowerCase()}` : `${isEdit ? 'Edit' : 'Add'} ${label}` })] }), _jsx("button", { className: "dialog-close icon-button", onClick: onCancel, "aria-label": "Close", children: _jsx(X, { size: 18 }) })] }), _jsxs("div", { className: "dialog-progress", children: [_jsxs("span", { className: "progress-step is-complete", children: [_jsx("span", { children: "1" }), "Details"] }), _jsx("i", { className: step === 'review' ? 'progress-line is-complete' : 'progress-line' }), _jsxs("span", { className: `progress-step ${step === 'review' ? 'is-current' : ''}`, children: [_jsx("span", { children: "2" }), "Review"] })] }), step === 'form' ? _jsxs("form", { onSubmit: handleContinue, className: "dialog-body form-body", children: [_jsxs("div", { className: "readonly-code", children: [_jsxs("div", { children: [_jsx("span", { children: "Prototype code" }), _jsx("strong", { children: isEdit ? record.code : 'Assigned on save' })] }), _jsx("span", { className: "code-tag", children: "LOCAL" })] }), kind === 'ward' && _jsxs(_Fragment, { children: [_jsx(Field, { label: "Ward name", required: true, children: _jsx("input", { autoFocus: true, value: record.name, onChange: (event) => update('name', event.target.value), placeholder: "e.g. North General" }) }), _jsxs("div", { className: "field-grid", children: [_jsx(Field, { label: "Ward type", required: true, children: _jsx(SelectField, { value: record.type, onChange: (value) => update('type', value), options: wardTypeOptions }) }), _jsx(Field, { label: "Configuration status", required: true, children: _jsx(SelectField, { value: record.status, onChange: (value) => setStatus(value), options: ['Active', 'Inactive'] }) })] }), record.type === 'Other' && _jsx(Field, { label: "Custom ward type", required: true, children: _jsx("input", { value: record.customType, onChange: (event) => update('customType', event.target.value), placeholder: "Enter ward type" }) }), _jsx(Field, { label: "Description", children: _jsx("textarea", { value: record.description, onChange: (event) => update('description', event.target.value), placeholder: "Add a short description", rows: 3 }) })] }), kind === 'room' && _jsxs(_Fragment, { children: [_jsx(Field, { label: "Select ward", required: true, children: _jsx(SelectField, { value: record.wardId, onChange: (value) => update('wardId', value), options: wards.filter((ward) => ward.status === 'Active').map((ward) => ({ value: ward.id, label: `${ward.name} · ${ward.code}` })), placeholder: "Choose a ward" }) }), _jsx(Field, { label: "Room number / name", required: true, children: _jsx("input", { autoFocus: true, value: record.name, onChange: (event) => update('name', event.target.value), placeholder: "e.g. N-201" }) }), _jsxs("div", { className: "field-grid", children: [_jsx(Field, { label: "Room type", required: true, children: _jsx(SelectField, { value: record.type, onChange: (value) => update('type', value), options: roomTypeOptions }) }), _jsx(Field, { label: "Maximum beds", required: true, children: _jsx("input", { type: "number", min: 1, step: 1, value: record.capacity, onChange: (event) => update('capacity', Number(event.target.value)) }) })] }), record.type === 'Other' && _jsx(Field, { label: "Custom room type", required: true, children: _jsx("input", { value: record.customType, onChange: (event) => update('customType', event.target.value), placeholder: "Enter room type" }) }), _jsx(Field, { label: "Configuration status", required: true, children: _jsx(SelectField, { value: record.status, onChange: (value) => setStatus(value), options: ['Active', 'Inactive'] }) }), _jsx(Field, { label: "Description", children: _jsx("textarea", { value: record.description, onChange: (event) => update('description', event.target.value), placeholder: "Add a short description", rows: 2 }) })] }), kind === 'bed' && _jsxs(_Fragment, { children: [_jsx(Field, { label: "Select ward", required: true, children: _jsx(SelectField, { value: record.wardId, onChange: (value) => update('wardId', value), options: wards.filter((ward) => ward.status === 'Active').map((ward) => ({ value: ward.id, label: `${ward.name} · ${ward.code}` })), placeholder: "Choose a ward" }) }), _jsxs("div", { className: "field-grid", children: [_jsx(Field, { label: "Select room", required: true, children: _jsx(SelectField, { value: record.roomId, onChange: (value) => update('roomId', value), options: availableRooms.filter((room) => room.status === 'Active').map((room) => ({ value: room.id, label: `${room.name} · ${room.code}` })), placeholder: "Choose a room", disabled: !(record.wardId) }) }), _jsx(Field, { label: "Bed number / name", required: true, children: _jsx("input", { autoFocus: true, value: record.name, onChange: (event) => update('name', event.target.value), placeholder: "e.g. N-201-A" }) })] }), _jsxs("div", { className: "field-grid", children: [_jsx(Field, { label: "Bed type", required: true, children: _jsx(SelectField, { value: record.type, onChange: (value) => update('type', value), options: bedTypeOptions }) }), _jsx(Field, { label: "Configuration status", required: true, children: _jsx(SelectField, { value: record.status, onChange: (value) => setStatus(value), options: ['Active', 'Inactive'] }) })] }), record.type === 'Other' && _jsx(Field, { label: "Custom bed type", required: true, children: _jsx("input", { value: record.customType, onChange: (event) => update('customType', event.target.value), placeholder: "Enter bed type" }) }), _jsxs("div", { className: "system-info", children: [_jsx("div", { className: "system-info-icon", children: _jsx(Info, { size: 16 }) }), _jsxs("div", { children: [_jsx("strong", { children: "System-controlled occupancy" }), _jsxs("span", { children: ["New beds start as ", _jsx("b", { children: "Available" }), ". Occupancy is managed by operational workflows and cannot be edited here."] })] }), _jsxs("span", { className: "status-pill status-available", children: [_jsx("span", { className: "status-dot" }), "Available"] })] })] }), error && _jsx("div", { className: "form-error", role: "alert", children: error }), _jsxs("div", { className: "dialog-actions", children: [_jsx("button", { type: "button", className: "secondary-button", onClick: onCancel, children: "Cancel" }), _jsxs("button", { type: "submit", className: "primary-button", children: ["Review ", label, _jsx(ChevronDown, { size: 15, className: "rotate-left" })] })] })] }) : _jsxs("div", { className: "dialog-body review-body", children: [_jsxs("div", { className: "review-callout", children: [_jsx(Check, { size: 16 }), _jsxs("span", { children: ["Review the information before saving this ", label.toLowerCase(), "."] })] }), _jsxs("div", { className: "review-grid", children: [_jsx(ReviewItem, { label: `${label} code`, value: record.code || 'Assigned on save' }), _jsx(ReviewItem, { label: `${label} name`, value: record.name }), _jsx(ReviewItem, { label: `${label} type`, value: selectedType }), getLocation() && _jsx(ReviewItem, { label: kind === 'room' ? 'Ward' : 'Ward / room', value: getLocation() }), kind === 'room' && _jsx(ReviewItem, { label: "Maximum beds", value: `${record.capacity} beds` }), _jsx(ReviewItem, { label: "Configuration status", value: record.status }), _jsx(ReviewItem, { label: "Description", value: kind === 'ward' ? record.description || '—' : kind === 'room' ? record.description || '—' : '—' })] }), kind === 'bed' && _jsxs("div", { className: "review-occupancy", children: [_jsx("span", { children: "Occupancy status" }), _jsxs("span", { className: "status-pill status-available", children: [_jsx("span", { className: "status-dot" }), "Available \u00B7 system controlled"] })] }), _jsxs("div", { className: "dialog-actions", children: [_jsxs("button", { className: "secondary-button", onClick: () => setStep('form'), children: [_jsx(ArrowLeft, { size: 15 }), " Back to edit"] }), _jsxs("button", { className: "primary-button", onClick: () => onSave(record, isEdit), children: [_jsx(Check, { size: 15 }), isEdit ? `Save ${label}` : `Add ${label}`] })] })] })] }) });
}
function Field({ label, required, children }) {
    return _jsxs("label", { className: "form-field", children: [_jsxs("span", { children: [label, required && _jsx("i", { children: "Required" })] }), children] });
}
function SelectField({ value, onChange, options, placeholder, disabled }) {
    return _jsxs("div", { className: `select-wrap ${disabled ? 'is-disabled' : ''}`, children: [_jsxs("select", { value: value, onChange: (event) => onChange(event.target.value), disabled: disabled, children: [placeholder && _jsx("option", { value: "", children: placeholder }), options.map((option) => typeof option === 'string' ? _jsx("option", { children: option }, option) : _jsx("option", { value: option.value, children: option.label }, option.value))] }), _jsx(ChevronDown, { size: 14 })] });
}
function ReviewItem({ label, value }) { return _jsxs("div", { className: "review-item", children: [_jsx("span", { children: label }), _jsx("strong", { children: value })] }); }
