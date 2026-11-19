'use client';
import { jsx as _jsx, jsxs as _jsxs, Fragment as _Fragment } from "react/jsx-runtime";
import { Children, cloneElement, isValidElement, useRef, useState } from 'react';
import { BriefcaseMedical, ChevronDown, ChevronLeft, ChevronRight, ClipboardList, FlaskConical, ScanLine, ShieldCheck, Stethoscope, X } from 'lucide-react';
import { fullName, roleDescription, staffRoles } from '../../services/staff-management-data';
const emptyDraft = () => ({
    role: 'Doctor', firstName: '', middleName: '', lastName: '', email: '', mobile: '', gender: '', dateOfBirth: '',
    streetAddress: '', city: '', state: '', postalCode: '', country: '', employmentType: 'Full-time', joiningDate: '',
    professionalQualification: '', specialization: '', registrationNumber: '', registrationAuthority: '', registrationJurisdiction: '',
    designation: '', deskAssignment: '', labSection: '', modalityExpertise: '',
});
const clearProfessionalFields = (draft) => ({
    ...draft,
    professionalQualification: '', specialization: '', registrationNumber: '', registrationAuthority: '', registrationJurisdiction: '',
    designation: '', deskAssignment: '', labSection: '', modalityExpertise: '',
});
export function StaffFormDialog({ existing, onCancel, onSave }) {
    const [draft, setDraft] = useState(() => existing ? { ...existing } : emptyDraft());
    const [invitationRequested, setInvitationRequested] = useState(false);
    const [step, setStep] = useState(1);
    const [error, setError] = useState('');
    const formRef = useRef(null);
    const update = (field, value) => {
        setDraft((current) => ({ ...current, [field]: value }));
        setError('');
    };
    const updateRole = (role) => {
        setDraft((current) => ({ ...clearProfessionalFields(current), role }));
        setError('');
    };
    const continueToReview = () => {
        if (!formRef.current?.reportValidity())
            return;
        const mobileDigits = draft.mobile.replace(/\D/g, '').length;
        if (mobileDigits < 7 || mobileDigits > 15) {
            setError('Enter a mobile number with 7 to 15 digits, including the country code.');
            return;
        }
        if (draft.dateOfBirth > draft.joiningDate) {
            setError('Joining date must be after the date of birth.');
            return;
        }
        setError('');
        setStep(2);
    };
    const roleFields = getRoleFields(draft);
    const reviewRows = [
        ['Staff member', fullName(draft) || '—'],
        ['Role', draft.role],
        ['Email', draft.email],
        ['Mobile', draft.mobile],
        ['Gender', draft.gender],
        ['Date of birth', formatDate(draft.dateOfBirth)],
        ['Employment type', draft.employmentType],
        ['Joining date', formatDate(draft.joiningDate)],
        ['Address', [draft.streetAddress, draft.city, draft.state, draft.postalCode, draft.country].filter(Boolean).join(', ')],
        ...roleFields.map(([label, value]) => [label, value]),
    ];
    return _jsx("div", { className: "modal-backdrop", onMouseDown: (event) => { if (event.target === event.currentTarget)
            onCancel(); }, children: _jsxs("section", { className: "form-dialog staff-form-dialog", role: "dialog", "aria-modal": "true", "aria-labelledby": "staff-form-title", children: [_jsxs("div", { className: "dialog-header", children: [_jsx("span", { className: "dialog-heading-icon", children: _jsx(BriefcaseMedical, { size: 17 }) }), _jsxs("div", { children: [_jsx("h2", { id: "staff-form-title", children: existing ? 'Edit staff profile' : 'Add staff profile' }), _jsx("p", { className: "staff-dialog-subtitle", children: existing ? 'Update staff identity and profile details.' : 'Create a staff profile for this branch.' })] }), _jsx("button", { className: "icon-button dialog-close", onClick: onCancel, "aria-label": "Close staff form", children: _jsx(X, { size: 17 }) })] }), _jsxs("div", { className: "dialog-progress", "aria-label": `Step ${step} of 2`, children: [_jsxs("div", { className: `progress-step ${step >= 1 ? 'is-current' : ''}`, children: [_jsx("span", { children: "1" }), "Staff details"] }), _jsx("span", { className: `progress-line ${step === 2 ? 'is-complete' : ''}` }), _jsxs("div", { className: `progress-step ${step === 2 ? 'is-current' : ''}`, children: [_jsx("span", { children: "2" }), "Review"] })] }), step === 1 ? _jsxs("form", { ref: formRef, className: "dialog-body form-body staff-form-body", onSubmit: (event) => event.preventDefault(), children: [_jsxs("div", { className: "staff-form-section", children: [_jsxs("div", { className: "staff-form-section-heading", children: [_jsx(UserSectionIcon, {}), _jsxs("div", { children: [_jsx("strong", { children: "Staff identity" }), _jsx("span", { children: "Personal and contact information" })] })] }), _jsxs("div", { className: "field-grid", children: [_jsx(Field, { label: "Role", required: true, children: _jsxs("div", { className: "select-wrap", children: [_jsx("select", { value: draft.role, disabled: !!existing, onChange: (event) => updateRole(event.target.value), children: staffRoles.map((role) => _jsx("option", { children: role }, role)) }), _jsx(ChevronDown, { size: 14 })] }) }), _jsx(Field, { label: "Employment type", required: true, children: _jsxs("div", { className: "select-wrap", children: [_jsxs("select", { value: draft.employmentType, onChange: (event) => update('employmentType', event.target.value), children: [_jsx("option", { children: "Full-time" }), _jsx("option", { children: "Part-time" }), _jsx("option", { children: "Contract" })] }), _jsx(ChevronDown, { size: 14 })] }) }), _jsx(Field, { label: "First name", required: true, children: _jsx("input", { autoComplete: "given-name", value: draft.firstName, onChange: (event) => update('firstName', event.target.value), maxLength: 80 }) }), _jsx(Field, { label: "Middle name", children: _jsx("input", { autoComplete: "additional-name", value: draft.middleName, onChange: (event) => update('middleName', event.target.value), maxLength: 80 }) }), _jsx(Field, { label: "Last name", required: true, children: _jsx("input", { autoComplete: "family-name", value: draft.lastName, onChange: (event) => update('lastName', event.target.value), maxLength: 80 }) }), _jsx(Field, { label: "Gender", required: true, children: _jsxs("div", { className: "select-wrap", children: [_jsxs("select", { value: draft.gender, onChange: (event) => update('gender', event.target.value), children: [_jsx("option", { value: "", children: "Select gender" }), _jsx("option", { children: "Female" }), _jsx("option", { children: "Male" }), _jsx("option", { children: "Non-binary" }), _jsx("option", { children: "Prefer not to say" })] }), _jsx(ChevronDown, { size: 14 })] }) }), _jsx(Field, { label: "Email", required: true, children: _jsx("input", { type: "email", autoComplete: "email", value: draft.email, onChange: (event) => update('email', event.target.value), maxLength: 254 }) }), _jsx(Field, { label: "Mobile", required: true, hint: "Include the country calling code.", children: _jsx("input", { type: "tel", autoComplete: "tel", inputMode: "tel", value: draft.mobile, onChange: (event) => update('mobile', event.target.value), placeholder: "+1 202 555 0123", maxLength: 24 }) }), _jsx(Field, { label: "Date of birth", required: true, children: _jsx("input", { type: "date", max: new Date().toISOString().slice(0, 10), value: draft.dateOfBirth, onChange: (event) => update('dateOfBirth', event.target.value) }) }), _jsx(Field, { label: "Joining date", required: true, children: _jsx("input", { type: "date", value: draft.joiningDate, onChange: (event) => update('joiningDate', event.target.value) }) })] })] }), _jsxs("div", { className: "staff-form-section", children: [_jsxs("div", { className: "staff-form-section-heading", children: [_jsx(ClipboardList, { size: 15 }), _jsxs("div", { children: [_jsx("strong", { children: "Address" }), _jsx("span", { children: "Current contact address" })] })] }), _jsxs("div", { className: "field-grid", children: [_jsx(Field, { label: "Street address", required: true, children: _jsx("input", { autoComplete: "street-address", value: draft.streetAddress, onChange: (event) => update('streetAddress', event.target.value), maxLength: 160 }) }), _jsx(Field, { label: "City", required: true, children: _jsx("input", { autoComplete: "address-level2", value: draft.city, onChange: (event) => update('city', event.target.value), maxLength: 100 }) }), _jsx(Field, { label: "State / province", required: true, children: _jsx("input", { autoComplete: "address-level1", value: draft.state, onChange: (event) => update('state', event.target.value), maxLength: 100 }) }), _jsx(Field, { label: "Postal code", required: true, children: _jsx("input", { autoComplete: "postal-code", value: draft.postalCode, onChange: (event) => update('postalCode', event.target.value), maxLength: 24 }) }), _jsx(Field, { label: "Country", required: true, children: _jsx("input", { autoComplete: "country-name", value: draft.country, onChange: (event) => update('country', event.target.value), maxLength: 80 }) })] })] }), _jsxs("div", { className: "staff-form-section", children: [_jsxs("div", { className: "staff-form-section-heading", children: [_jsx(RoleIcon, { role: draft.role }), _jsxs("div", { children: [_jsx("strong", { children: roleSectionTitle(draft.role) }), _jsx("span", { children: roleDescription(draft.role) })] })] }), _jsx("div", { className: "field-grid", children: renderRoleFields(draft, update) })] }), !existing && _jsxs("label", { className: "staff-invite-option", children: [_jsx("input", { type: "checkbox", checked: invitationRequested, onChange: (event) => setInvitationRequested(event.target.checked) }), _jsxs("span", { children: [_jsx("strong", { children: "Include an invitation preview" }), _jsx("small", { children: "For this prototype, no email or account invitation will be sent." })] })] }), existing && _jsxs("div", { className: "staff-form-note", children: [_jsx(ShieldCheck, { size: 14 }), _jsx("span", { children: "Staff ID and role are fixed after profile creation in this prototype." })] }), error && _jsx("div", { className: "form-error", role: "alert", children: error }), _jsxs("div", { className: "dialog-actions", children: [_jsx("button", { type: "button", className: "secondary-button", onClick: onCancel, children: "Cancel" }), _jsxs("button", { type: "button", className: "primary-button", onClick: continueToReview, children: ["Review profile ", _jsx(ChevronRight, { size: 14 })] })] })] }) : _jsxs("div", { className: "dialog-body review-body staff-review-body", children: [_jsxs("div", { className: "review-callout", children: [_jsx(ShieldCheck, { size: 15 }), _jsx("span", { children: "Review the profile details before saving. No external system or invitation will be updated." })] }), _jsxs("div", { className: "staff-review-header", children: [_jsx("span", { className: "staff-review-avatar", children: _jsx(RoleIcon, { role: draft.role }) }), _jsxs("div", { children: [_jsx("strong", { children: fullName(draft) }), _jsxs("span", { children: [draft.role, " \u00B7 ", roleDescription(draft.role)] })] })] }), _jsx("div", { className: "review-grid staff-review-grid", children: reviewRows.map(([label, value]) => _jsxs("div", { className: "review-item", children: [_jsx("span", { children: label }), _jsx("strong", { children: value || '—' })] }, label)) }), !existing && _jsxs("div", { className: "staff-invitation-review", children: [_jsx("span", { children: "Invitation preview" }), _jsx("strong", { children: invitationRequested ? 'Requested — not sent' : 'Not requested' })] }), _jsxs("div", { className: "dialog-actions", children: [_jsxs("button", { className: "secondary-button", onClick: () => setStep(1), children: [_jsx(ChevronLeft, { size: 14 }), " Back"] }), _jsx("button", { className: "primary-button", onClick: () => onSave(draft, invitationRequested), children: existing ? 'Save changes' : 'Create staff profile' })] })] })] }) });
}
function Field({ label, required = false, hint, children }) {
    return _jsxs("label", { className: "form-field staff-form-field", children: [_jsxs("span", { children: [label, required && _jsx("i", { children: "Required" })] }), required ? markRequired(children) : children, hint && _jsx("small", { className: "form-helper", children: hint })] });
}
function markRequired(children) {
    return Children.map(children, (child) => {
        if (!isValidElement(child))
            return child;
        if (typeof child.type === 'string' && ['input', 'select', 'textarea'].includes(child.type)) {
            return cloneElement(child, { required: true });
        }
        const props = child.props;
        return props.children
            ? cloneElement(child, { children: markRequired(props.children) })
            : child;
    });
}
function UserSectionIcon() { return _jsx(BriefcaseMedical, { size: 15 }); }
function RoleIcon({ role }) {
    const icons = { Doctor: Stethoscope, Receptionist: ClipboardList, 'Lab staff': FlaskAndMicroscope, 'Radiology staff': ScanLine };
    const Icon = icons[role];
    return _jsx(Icon, { size: 16 });
}
function FlaskAndMicroscope() { return _jsx(FlaskConical, { size: 16 }); }
function roleSectionTitle(role) {
    if (role === 'Doctor')
        return 'Medical credentials';
    if (role === 'Receptionist')
        return 'Front desk assignment';
    if (role === 'Lab staff')
        return 'Laboratory information';
    return 'Radiology information';
}
function renderRoleFields(draft, update) {
    if (draft.role === 'Doctor')
        return _jsxs(_Fragment, { children: [_jsx(Field, { label: "Professional qualification", required: true, children: _jsx("input", { value: draft.professionalQualification, onChange: (event) => update('professionalQualification', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Specialization", required: true, children: _jsx("input", { value: draft.specialization, onChange: (event) => update('specialization', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Medical registration number", required: true, children: _jsx("input", { value: draft.registrationNumber, onChange: (event) => update('registrationNumber', event.target.value), maxLength: 80 }) }), _jsx(Field, { label: "Medical council / authority", required: true, children: _jsx("input", { value: draft.registrationAuthority, onChange: (event) => update('registrationAuthority', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Jurisdiction", required: true, children: _jsx("input", { value: draft.registrationJurisdiction, onChange: (event) => update('registrationJurisdiction', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Designation", required: true, children: _jsx("input", { value: draft.designation, onChange: (event) => update('designation', event.target.value), maxLength: 120 }) })] });
    if (draft.role === 'Receptionist')
        return _jsxs(_Fragment, { children: [_jsx(Field, { label: "Designation", required: true, children: _jsx("input", { value: draft.designation, onChange: (event) => update('designation', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Desk assignment", required: true, children: _jsx("input", { value: draft.deskAssignment, onChange: (event) => update('deskAssignment', event.target.value), maxLength: 120 }) })] });
    if (draft.role === 'Lab staff')
        return _jsxs(_Fragment, { children: [_jsx(Field, { label: "Professional qualification", required: true, children: _jsx("input", { value: draft.professionalQualification, onChange: (event) => update('professionalQualification', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Laboratory section", required: true, children: _jsx("input", { value: draft.labSection, onChange: (event) => update('labSection', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Specialization", children: _jsx("input", { value: draft.specialization, onChange: (event) => update('specialization', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Designation", children: _jsx("input", { value: draft.designation, onChange: (event) => update('designation', event.target.value), maxLength: 120 }) })] });
    return _jsxs(_Fragment, { children: [_jsx(Field, { label: "Professional qualification", required: true, children: _jsx("input", { value: draft.professionalQualification, onChange: (event) => update('professionalQualification', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Modality expertise", required: true, children: _jsx("input", { value: draft.modalityExpertise, onChange: (event) => update('modalityExpertise', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Specialization", children: _jsx("input", { value: draft.specialization, onChange: (event) => update('specialization', event.target.value), maxLength: 120 }) }), _jsx(Field, { label: "Designation", children: _jsx("input", { value: draft.designation, onChange: (event) => update('designation', event.target.value), maxLength: 120 }) })] });
}
function getRoleFields(draft) {
    if (draft.role === 'Doctor')
        return [
            ['Professional qualification', draft.professionalQualification], ['Specialization', draft.specialization],
            ['Medical registration number', draft.registrationNumber], ['Medical council / authority', draft.registrationAuthority],
            ['Jurisdiction', draft.registrationJurisdiction], ['Designation', draft.designation],
        ];
    if (draft.role === 'Receptionist')
        return [['Designation', draft.designation], ['Desk assignment', draft.deskAssignment]];
    if (draft.role === 'Lab staff')
        return [
            ['Professional qualification', draft.professionalQualification], ['Laboratory section', draft.labSection],
            ['Specialization', draft.specialization], ['Designation', draft.designation],
        ];
    return [
        ['Professional qualification', draft.professionalQualification], ['Modality expertise', draft.modalityExpertise],
        ['Specialization', draft.specialization], ['Designation', draft.designation],
    ];
}
function formatDate(value) {
    if (!value)
        return '—';
    const [year, month, day] = value.split('-').map(Number);
    return new Intl.DateTimeFormat('en', { dateStyle: 'medium', timeZone: 'UTC' }).format(new Date(Date.UTC(year, month - 1, day)));
}
