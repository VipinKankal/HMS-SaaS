import { BadgeCheck, ChevronDown } from 'lucide-react';

export function ProfileField({
  label,
  value,
  editing = false,
  onChange,
  type = 'text',
  optional = false,
  placeholder = '',
  badge = '',
}) {
  return (
    <label className="profile-field">
      <span className="profile-field-label">
        {label}
        {optional && <i>Optional</i>}
        {badge && <b><BadgeCheck size={11} aria-hidden="true" />{badge}</b>}
      </span>
      {editing ? (
        <input
          type={type}
          value={value ?? ''}
          onChange={(event) => onChange?.(event.target.value)}
          placeholder={placeholder}
        />
      ) : (
        <span className={`profile-field-value ${value ? '' : 'is-empty'}`}>
          {value || 'Not provided'}
        </span>
      )}
    </label>
  );
}

export function ProfileSelect({ label, value, editing, onChange, options }) {
  return (
    <label className="profile-field">
      <span className="profile-field-label">{label}</span>
      {editing ? (
        <span className="profile-select-wrap">
          <select value={value ?? ''} onChange={(event) => onChange(event.target.value)}>
            <option value="">Select</option>
            {options.map((option) => (
              <option key={option} value={option}>{option}</option>
            ))}
          </select>
          <ChevronDown size={14} aria-hidden="true" />
        </span>
      ) : (
        <span className="profile-field-value">{value || 'Not provided'}</span>
      )}
    </label>
  );
}
