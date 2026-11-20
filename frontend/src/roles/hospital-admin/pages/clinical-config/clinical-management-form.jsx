'use client';

import { useState } from 'react';
import { ArrowLeft, Check, ChevronDown, Info, X } from 'lucide-react';
import { recordFields } from '../../services/clinical-config-data';
const labels = {
  'lab-tests': 'Laboratory test',
  'lab-categories': 'Test category',
  'lab-samples': 'Sample type',
  'lab-equipment': 'Laboratory equipment',
  'radiology-services': 'Radiology service',
  'radiology-categories': 'Service category',
  'radiology-modalities': 'Modality',
  'radiology-equipment': 'Radiology equipment',
  'ipd-packages': 'IPD package',
  'ipd-categories': 'Package category',
};
export function ClinicalManagementForm({ type, existing, existingRecords, onCancel, onSave }) {
  const fields = recordFields[type];
  const label = labels[type];
  const isEdit = Boolean(existing);
  const [step, setStep] = useState('form');
  const [error, setError] = useState('');
  const [draft, setDraft] = useState(() => {
    const defaults = {
      id: existing?.id ?? '',
      code: existing?.code ?? '',
      name: existing?.name ?? '',
      status: existing?.status ?? 'Active',
    };
    for (const field of fields) {
      if (existing && existing[field.key] !== undefined) defaults[field.key] = existing[field.key];
      else if (field.type === 'multiselect') defaults[field.key] = [];
      else if (field.type === 'select') defaults[field.key] = field.options?.[0] ?? '';
      else defaults[field.key] = '';
    }
    return defaults;
  });
  const update = (key, value) => {
    setDraft((current) => ({
      ...current,
      [key]: value,
    }));
    setError('');
  };
  const validate = () => {
    if (!draft.name.trim()) return `${label} name is required.`;
    if (
      existingRecords.some(
        (record) =>
          record.id !== draft.id &&
          record.name.trim().toLowerCase() === draft.name.trim().toLowerCase()
      )
    )
      return `A ${label.toLowerCase()} with this name already exists.`;
    for (const field of fields) {
      if (field.showWhen && draft[field.showWhen.key] !== field.showWhen.value) continue;
      const value = draft[field.key];
      if (
        field.required &&
        (value === undefined || value === '' || (Array.isArray(value) && value.length === 0))
      )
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
  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCancel();
      }}
    >
      {
        <section
          className="form-dialog clinical-form-dialog"
          role="dialog"
          aria-modal="true"
          aria-labelledby="clinical-form-title"
        >
          {
            <div className="dialog-header">
              {<div className="dialog-heading-icon">{<Info size={18} />}</div>}
              {
                <div>
                  {
                    <span className="eyebrow">
                      {isEdit ? 'UPDATE CONFIGURATION' : 'NEW CONFIGURATION'}
                    </span>
                  }
                  {
                    <h2 id="clinical-form-title">
                      {step === 'review'
                        ? `Review ${label.toLowerCase()}`
                        : `${isEdit ? 'Edit' : 'Add'} ${label}`}
                    </h2>
                  }
                </div>
              }
              {
                <button className="dialog-close icon-button" onClick={onCancel} aria-label="Close">
                  {<X size={18} />}
                </button>
              }
            </div>
          }
          {
            <div className="dialog-progress">
              {<span className="progress-step is-complete">{<span>1</span>}Details</span>}
              {<i className={step === 'review' ? 'progress-line is-complete' : 'progress-line'} />}
              {
                <span className={`progress-step ${step === 'review' ? 'is-current' : ''}`}>
                  {<span>2</span>}Review
                </span>
              }
            </div>
          }
          {step === 'form' ? (
            <form onSubmit={continueToReview} className="dialog-body form-body clinical-form-body">
              {
                <div className="readonly-code">
                  {
                    <div>
                      {<span>{label} code</span>}
                      {<strong>{existing?.code ?? 'Auto-generated on save'}</strong>}
                    </div>
                  }
                  {<span className="code-tag">STATIC</span>}
                </div>
              }
              {
                <Field label={`${label} name`} required>
                  {
                    <input
                      autoFocus
                      value={draft.name}
                      onChange={(event) => update('name', event.target.value)}
                      placeholder={`Enter ${label.toLowerCase()} name`}
                    />
                  }
                </Field>
              }
              {fields
                .filter(
                  (field) => !field.showWhen || draft[field.showWhen.key] === field.showWhen.value
                )
                .map((field) => (
                  <Field label={field.label} required={field.required} helper={field.helper}>
                    {field.type === 'select' ? (
                      <SelectField
                        value={stringValue(draft[field.key])}
                        onChange={(value) => update(field.key, value)}
                        options={field.options ?? []}
                      />
                    ) : field.type === 'textarea' ? (
                      <textarea
                        value={stringValue(draft[field.key])}
                        onChange={(event) => update(field.key, event.target.value)}
                        placeholder={field.placeholder}
                        rows={3}
                      />
                    ) : field.type === 'multiselect' ? (
                      <MultiSelectField
                        value={arrayValue(draft[field.key])}
                        options={field.options ?? []}
                        onChange={(value) => update(field.key, value)}
                      />
                    ) : (
                      <input
                        type={field.type === 'number' ? 'number' : 'text'}
                        min={field.type === 'number' ? 1 : undefined}
                        step={field.type === 'number' ? 1 : undefined}
                        value={stringValue(draft[field.key])}
                        onChange={(event) =>
                          update(
                            field.key,
                            field.type === 'number' && event.target.value !== ''
                              ? Number(event.target.value)
                              : event.target.value
                          )
                        }
                        placeholder={field.placeholder}
                      />
                    )}
                  </Field>
                ))}
              {
                <Field label="Configuration status" required>
                  {
                    <SelectField
                      value={draft.status}
                      onChange={(value) => update('status', value)}
                      options={['Active', 'Inactive']}
                    />
                  }
                </Field>
              }
              {error && (
                <div className="form-error" role="alert">
                  {error}
                </div>
              )}
              {
                <div className="dialog-actions">
                  {
                    <button type="button" className="secondary-button" onClick={onCancel}>
                      Cancel
                    </button>
                  }
                  {
                    <button type="submit" className="primary-button">
                      Review {label}
                      {<ChevronDown size={15} className="rotate-left" />}
                    </button>
                  }
                </div>
              }
            </form>
          ) : (
            <div className="dialog-body review-body">
              {
                <div className="review-callout">
                  {<Check size={16} />}
                  {<span>Review the information before saving this {label.toLowerCase()}.</span>}
                </div>
              }
              {
                <div className="review-grid">
                  {
                    <ReviewItem
                      label={`${label} code`}
                      value={existing?.code ?? 'Auto-generated on save'}
                    />
                  }
                  {<ReviewItem label={`${label} name`} value={draft.name} />}
                  {fields
                    .filter(
                      (field) =>
                        !field.showWhen || draft[field.showWhen.key] === field.showWhen.value
                    )
                    .map((field) => (
                      <ReviewItem label={field.label} value={displayValue(draft[field.key])} />
                    ))}
                  {<ReviewItem label="Configuration status" value={draft.status} />}
                </div>
              }
              {
                <div className="preserve-notice">
                  {<Info size={15} />}
                  {
                    <span>
                      Saving changes only the in-memory static preview. No backend or live records
                      are connected.
                    </span>
                  }
                </div>
              }
              {
                <div className="dialog-actions">
                  {
                    <button className="secondary-button" onClick={() => setStep('form')}>
                      {<ArrowLeft size={15} />} Back to edit
                    </button>
                  }
                  {
                    <button className="primary-button" onClick={() => onSave(draft, isEdit)}>
                      {<Check size={15} />}
                      {isEdit ? `Save ${label}` : 'Confirm & Save'}
                    </button>
                  }
                </div>
              }
            </div>
          )}
        </section>
      }
    </div>
  );
}
function Field({ label, required, helper, children }) {
  return (
    <label className="form-field">
      {
        <span>
          {label}
          {required && <i>Required</i>}
        </span>
      }
      {children}
      {helper && <small className="form-helper">{helper}</small>}
    </label>
  );
}
function SelectField({ value, onChange, options }) {
  return (
    <div className="select-wrap">
      {
        <select value={value} onChange={(event) => onChange(event.target.value)}>
          {options.map((option) => (
            <option>{option}</option>
          ))}
        </select>
      }
      {<ChevronDown size={14} />}
    </div>
  );
}
function MultiSelectField({ value, options, onChange }) {
  return (
    <div className="clinical-multiselect">
      {options.map((option) => (
        <label>
          {
            <input
              type="checkbox"
              checked={value.includes(option)}
              onChange={(event) =>
                onChange(
                  event.target.checked
                    ? [...value, option]
                    : value.filter((item) => item !== option)
                )
              }
            />
          }
          {<span>{option}</span>}
        </label>
      ))}
    </div>
  );
}
function ReviewItem({ label, value }) {
  return (
    <div className="review-item">
      {<span>{label}</span>}
      {<strong>{value || '—'}</strong>}
    </div>
  );
}
function stringValue(value) {
  return value === undefined || value === null || Array.isArray(value) ? '' : String(value);
}
function arrayValue(value) {
  return Array.isArray(value) ? value : [];
}
function displayValue(value) {
  return Array.isArray(value)
    ? value.length
      ? value.join(', ')
      : 'Not configured'
    : value === undefined || value === ''
      ? '—'
      : String(value);
}
