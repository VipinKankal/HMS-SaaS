import { Field, inputClass } from '../../../shared/components/ui';
import { PROFESSIONAL_FIELDS } from './staffForm';

export function StaffInput({ item, value, onChange, error }) {
  const props = { value: value ?? '', onChange: (event) => onChange(event.target.value),
    required: item.required, 'aria-invalid': Boolean(error), className: inputClass, maxLength: item.key === 'residentialAddress' ? 1000 : 300 };
  return <Field label={item.label} required={item.required} error={error}>
    {item.type === 'multi' ? <select {...props} multiple value={value ? value.split(', ') : []}
      onChange={(event) => onChange(Array.from(event.target.selectedOptions, (option) => option.value).join(', '))}>
      {item.options.map((option) => <option key={option}>{option}</option>)}
    </select> : item.options ? <select {...props}><option value="">Select an option</option>
      {item.options.map((option) => <option key={option}>{option}</option>)}
    </select> : item.type === 'textarea' ? <textarea {...props} rows={3} /> :
      <input {...props} type={item.type || 'text'} min={item.type === 'number' ? 0 : undefined}
        max={item.type === 'number' ? 80 : undefined} step={item.type === 'number' ? '0.01' : undefined} />}
  </Field>;
}

export function ProfessionalDetailsForm({ roleCode, details, setDetails, errors }) {
  return <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
    {(PROFESSIONAL_FIELDS[roleCode] || []).map((item) => <StaffInput key={item.key} item={item}
      value={details[item.key]} onChange={(value) => setDetails(item.key, value)} error={errors[item.key]} />)}
  </div>;
}

export function StaffReview({ payload, branchName, departmentName, shiftName, files }) {
  return <section aria-label="Review staff account" className="space-y-4">
    <h2 className="text-lg font-semibold">Review before creating account</h2>
    <dl className="grid gap-4 sm:grid-cols-2">
      {Object.entries({ Name: `${payload.firstName} ${payload.lastName}`, Email: payload.email, Mobile: payload.phone,
        Role: payload.roleCode.replaceAll('_', ' '), Branch: branchName, Department: departmentName || 'Unassigned',
        Shift: shiftName || 'Unassigned', ...payload.professionalDetails }).map(([key, value]) =>
        <div key={key}><dt className="text-xs text-slate-500">{key.replace(/([A-Z])/g, ' $1')}</dt>
          <dd className="break-words text-sm">{String(value)}</dd></div>)}
    </dl>
    <p className="text-sm">Documents: {files.map(({ file }) => file.name).join(', ') || 'None selected'}</p>
    <p className="text-sm text-slate-600">Clinical credentials start unverified. Accepting an invitation does not authorize clinical sign-off.</p>
  </section>;
}
