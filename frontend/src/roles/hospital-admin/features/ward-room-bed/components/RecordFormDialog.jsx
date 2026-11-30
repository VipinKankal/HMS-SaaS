'use client';

import { useMemo, useState } from 'react';
<<<<<<< HEAD
import {
  X,
  Info,
  Check,
  ArrowLeft,
  BedDouble,
  Building2,
  ChevronDown,
  ClipboardList,
} from 'lucide-react';

import { bedTypeOptions, roomTypeOptions, wardTypeOptions } from '../../../lib/ward-room-bed-data';

export function RecordFormDialog({
  kind,
  existing,
  wards,
  rooms,
  beds,
  bedInventoryOptions,
  initialRecord,
  onCancel,
  onSave,
}) {
  const [record, setRecord] = useState(() =>
    getInitialFormRecord(kind, existing, initialRecord, bedInventoryOptions)
  );
  const [step, setStep] = useState('form');
  const [error, setError] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const isEdit = Boolean(existing);
  const label = kind[0].toUpperCase() + kind.slice(1);
  const Icon = kind === 'ward' ? Building2 : kind === 'room' ? ClipboardList : BedDouble;
  const bedTypeChoices = bedInventoryOptions?.bedTypes?.length
    ? bedInventoryOptions.bedTypes.map((option) => ({ value: option.code, label: option.label }))
    : bedTypeOptions.map((option) => ({ value: option, label: option }));
  const bedTypeOptionsWithCustom = [...bedTypeChoices, { value: 'Other', label: 'Other' }];
  const availableRooms = useMemo(
    () =>
      rooms.filter(
        (room) =>
          room.wardId === record.wardId && (room.status === 'Active' || room.id === record.roomId)
      ),
    [rooms, record]
  );
  const update = (key, value) => {
    setRecord((current) => {
      const next = { ...current, [key]: value };
      if (key === 'wardId' && kind === 'bed') {
        next.roomId = '';
        next.eligibility = 'ANY';
      }
      if (key === 'roomId' && kind === 'bed') {
        next.eligibility = rooms.find((room) => room.id === value)?.eligibility || 'ANY';
      }
=======
import { X, Info, Check, ArrowLeft, BedDouble, Building2, ChevronDown, ClipboardList } from 'lucide-react';

import { bedTypeOptions, roomTypeOptions, wardTypeOptions, } from '../../../lib/ward-room-bed-data';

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
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
      return next;
    });
    setError('');
  };
  const validate = () => {
    const name = record.name.trim();
<<<<<<< HEAD
    if (!name) return `${label} name is required.`;
    if (kind === 'ward' && name.length > 100) return 'Ward name must be 100 characters or fewer.';
    if (kind === 'room' && name.length > 50) return 'Room number must be 50 characters or fewer.';
    if (kind === 'bed' && name.length > 50) return 'Bed number must be 50 characters or fewer.';
    if (kind === 'ward') {
      if (!record.building.trim()) return 'Building is required.';
      if (String(record.floor).trim() === '' || !Number.isInteger(Number(record.floor))) {
        return 'Floor must be a whole number.';
      }
    }
    if (kind === 'room' || kind === 'bed') {
      if (!record.wardId) return 'Select a ward to continue.';
    }
    if (kind === 'room') {
      const room = record;
      if (!room.location.trim()) return 'Room location is required.';
      if (!Number.isInteger(room.capacity) || room.capacity < 1 || room.capacity > 50)
        return 'Room capacity must be between 1 and 50 beds.';
=======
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
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
      const configuredBeds = beds.filter((bed) => bed.roomId === room.id).length;
      if (isEdit && room.capacity < configuredBeds)
        return `Capacity cannot be lower than the ${configuredBeds} beds already configured.`;
    }
    if (kind === 'bed') {
      const bed = record;
<<<<<<< HEAD
      if (!bed.roomId) return 'Select a room to continue.';
      if (
        !rooms.some(
          (room) => room.id === bed.roomId && room.wardId === bed.wardId && room.status === 'Active'
        )
      )
        return 'Choose an active room within the selected ward.';
      const room = rooms.find((item) => item.id === bed.roomId);
      const configuredCount = beds.filter(
        (item) => item.roomId === bed.roomId && item.id !== bed.id
      ).length;
=======
      if (!bed.roomId)
        return 'Select a room to continue.';
      if (!rooms.some((room) => room.id === bed.roomId && room.wardId === bed.wardId && room.status === 'Active'))
        return 'Choose an active room within the selected ward.';
      const room = rooms.find((item) => item.id === bed.roomId);
      const configuredCount = beds.filter((item) => item.roomId === bed.roomId && item.id !== bed.id).length;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
      if (room && configuredCount >= room.capacity && !isEdit)
        return 'This room has reached its configured bed capacity.';
    }
    if (record.type === 'Other' && !record.customType.trim())
      return `Enter a custom ${label.toLowerCase()} type.`;
<<<<<<< HEAD
    const duplicate =
      kind === 'ward'
        ? wards.some(
            (item) => item.name.trim().toLowerCase() === name.toLowerCase() && item.id !== record.id
          )
        : kind === 'room'
          ? rooms.some(
              (item) =>
                item.wardId === record.wardId &&
                item.name.trim().toLowerCase() === name.toLowerCase() &&
                item.id !== record.id
            )
          : beds.some(
              (item) =>
                item.roomId === record.roomId &&
                item.name.trim().toLowerCase() === name.toLowerCase() &&
                item.id !== record.id
            );
    if (duplicate) return `A ${kind} with this name already exists in the selected location.`;
=======
    const duplicate = kind === 'ward'
      ? wards.some((item) => item.name.trim().toLowerCase() === name.toLowerCase() && item.id !== record.id)
      : kind === 'room'
        ? rooms.some((item) => item.wardId === record.wardId && item.name.trim().toLowerCase() === name.toLowerCase() && item.id !== record.id)
        : beds.some((item) => item.roomId === record.roomId && item.name.trim().toLowerCase() === name.toLowerCase() && item.id !== record.id);
    if (duplicate)
      return `A ${kind} with this name already exists in the selected location.`;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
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
<<<<<<< HEAD
    if (kind === 'room') return wards.find((ward) => ward.id === record.wardId)?.name ?? '—';
=======
    if (kind === 'room')
      return wards.find((ward) => ward.id === record.wardId)?.name ?? '—';
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
    if (kind === 'bed') {
      const bed = record;
      return `${wards.find((ward) => ward.id === bed.wardId)?.name ?? '—'} / ${rooms.find((room) => room.id === bed.roomId)?.name ?? '—'}`;
    }
    return null;
  };
<<<<<<< HEAD
  const selectedBedType = bedInventoryOptions?.bedTypes?.find(
    (option) => option.code === record.type
  );
  const selectedType =
    record.type === 'Other'
      ? record.customType
      : kind === 'bed'
        ? selectedBedType?.label || record.typeLabel || record.type
        : record.type;
  const setStatus = (value) => update('status', value);
  const updateBedType = (value) => {
    const option = bedInventoryOptions?.bedTypes?.find((item) => item.code === value);
    setRecord((current) => ({
      ...current,
      type: value,
      typeLabel: option?.label || value,
      customType: value === 'Other' ? '' : current.customType,
    }));
    setError('');
  };
  const handleSave = async () => {
    setError('');
    setIsSaving(true);
    try {
      await onSave(record, isEdit);
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : `Unable to save this ${label}.`);
    } finally {
      setIsSaving(false);
    }
  };
  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !isSaving) onCancel();
      }}
    >
      <section
        className="form-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="form-dialog-title"
      >
        <div className="dialog-header">
          <div className="dialog-heading-icon">
            <Icon size={18} />
          </div>
          <div>
            <span className="eyebrow">{isEdit ? 'UPDATE CONFIGURATION' : 'NEW CONFIGURATION'}</span>
            <h2 id="form-dialog-title">
              {step === 'review'
                ? `Review ${label.toLowerCase()}`
                : `${isEdit ? 'Edit' : 'Add'} ${label}`}
            </h2>
          </div>
          <button
            className="dialog-close icon-button"
            onClick={onCancel}
            aria-label="Close"
            disabled={isSaving}
          >
            <X size={18} />
          </button>
        </div>
        <div className="dialog-progress">
          <span className="progress-step is-complete">
            <span>1</span>Details
          </span>
          <i className={step === 'review' ? 'progress-line is-complete' : 'progress-line'} />
          <span className={`progress-step ${step === 'review' ? 'is-current' : ''}`}>
            <span>2</span>Review
          </span>
        </div>
        {step === 'form' ? (
          <form onSubmit={handleContinue} className="dialog-body form-body">
            <div className="readonly-code">
              <div>
                <span>Record code</span>
                <strong>{isEdit ? record.code : 'Assigned on save'}</strong>
              </div>
              <span className="code-tag">LIVE</span>
            </div>
            {kind === 'ward' && (
              <>
                <Field label="Ward name" required>
                  <input
                    autoFocus
                    value={record.name}
                    onChange={(event) => update('name', event.target.value)}
                    placeholder="e.g. North General"
                    maxLength={100}
                  />
                </Field>
                <div className="field-grid">
                  <Field label="Ward type" required>
                    <SelectField
                      value={record.type}
                      onChange={(value) => update('type', value)}
                      options={wardTypeOptions}
                    />
                  </Field>
                  <Field label="Configuration status" required>
                    <SelectField
                      value={record.status}
                      onChange={(value) => setStatus(value)}
                      options={['Active', 'Inactive']}
                      disabled={isEdit}
                    />
                  </Field>
                </div>
                {record.type === 'Other' && (
                  <Field label="Custom ward type" required>
                    <input
                      value={record.customType}
                      onChange={(event) => update('customType', event.target.value)}
                      placeholder="Enter ward type"
                    />
                  </Field>
                )}
                <div className="field-grid">
                  <Field label="Building" required>
                    <input
                      value={record.building}
                      onChange={(event) => update('building', event.target.value)}
                      placeholder="e.g. Main Building"
                      maxLength={100}
                    />
                  </Field>
                  <Field label="Floor" required>
                    <input
                      type="number"
                      step={1}
                      value={record.floor}
                      onChange={(event) => update('floor', event.target.value)}
                    />
                  </Field>
                </div>
                <Field label="Gender policy" required>
                  <SelectField
                    value={record.genderPolicy}
                    onChange={(value) => update('genderPolicy', value)}
                    options={['ANY', 'MALE', 'FEMALE', 'SPECIAL']}
                  />
                </Field>
                <Field label="Description">
                  <textarea
                    value={record.description}
                    onChange={(event) => update('description', event.target.value)}
                    placeholder="Add a short description"
                    rows={3}
                    maxLength={500}
                  />
                </Field>
              </>
            )}
            {kind === 'room' && (
              <>
                <Field label="Select ward" required>
                  <SelectField
                    value={record.wardId}
                    onChange={(value) => update('wardId', value)}
                    options={wards
                      .filter((ward) => ward.status === 'Active')
                      .map((ward) => ({ value: ward.id, label: `${ward.name} · ${ward.code}` }))}
                    placeholder="Choose a ward"
                  />
                </Field>
                <Field label="Room number / name" required>
                  <input
                    autoFocus
                    value={record.name}
                    onChange={(event) => update('name', event.target.value)}
                    placeholder="e.g. N-201"
                    maxLength={50}
                  />
                </Field>
                <div className="field-grid">
                  <Field label="Room type" required>
                    <SelectField
                      value={record.type}
                      onChange={(value) => update('type', value)}
                      options={roomTypeOptions}
                    />
                  </Field>
                  <Field label="Maximum beds" required>
                    <input
                      type="number"
                      min={1}
                      max={50}
                      step={1}
                      value={record.capacity}
                      onChange={(event) => update('capacity', Number(event.target.value))}
                    />
                  </Field>
                </div>
                <Field label="Configuration status" required>
                  <SelectField
                    value={record.status}
                    onChange={(value) => setStatus(value)}
                    options={['Active', 'Inactive']}
                    disabled={isEdit}
                  />
                </Field>
                <Field label="Location" required>
                  <input
                    value={record.location}
                    onChange={(event) => update('location', event.target.value)}
                    placeholder="e.g. North Wing · Floor 2"
                    maxLength={150}
                  />
                </Field>
                <Field label="Eligibility">
                  <SelectField
                    value={record.eligibility || 'ANY'}
                    onChange={(value) => update('eligibility', value)}
                    options={['ANY', 'MALE', 'FEMALE', 'PEDIATRIC', 'MATERNITY']}
                  />
                </Field>
                <Field label="Description">
                  <textarea
                    value={record.description}
                    onChange={(event) => update('description', event.target.value)}
                    placeholder="Add a short description"
                    rows={2}
                    maxLength={2000}
                  />
                </Field>
                <Field label="Facilities">
                  <SelectField
                    value={record.facilities || ''}
                    onChange={(value) => update('facilities', value)}
                    options={[
                      'OXYGEN',
                      'AIR_CONDITIONING',
                      'ATTACHED_BATHROOM',
                      'PATIENT_MONITOR',
                      'ISOLATION',
                    ]}
                  />
                </Field>
              </>
            )}
            {kind === 'bed' && (
              <>
                <Field label="Select ward" required>
                  <SelectField
                    value={record.wardId}
                    onChange={(value) => update('wardId', value)}
                    options={wards
                      .filter((ward) => ward.status === 'Active')
                      .map((ward) => ({ value: ward.id, label: `${ward.name} · ${ward.code}` }))}
                    placeholder="Choose a ward"
                  />
                </Field>
                <div className="field-grid">
                  <Field label="Select room" required>
                    <SelectField
                      value={record.roomId}
                      onChange={(value) => update('roomId', value)}
                      options={availableRooms
                        .filter((room) => room.status === 'Active')
                        .map((room) => ({ value: room.id, label: `${room.name} · ${room.code}` }))}
                      placeholder="Choose a room"
                      disabled={!record.wardId}
                    />
                  </Field>
                  <Field label="Bed number / name" required>
                    <input
                      autoFocus
                      value={record.name}
                      onChange={(event) => update('name', event.target.value)}
                      placeholder="e.g. N-201-A"
                      maxLength={50}
                    />
                  </Field>
                </div>
                <div className="field-grid">
                  <Field label="Bed type" required>
                    <SelectField
                      value={record.type}
                      onChange={updateBedType}
                      options={bedTypeOptionsWithCustom}
                    />
                  </Field>
                  <Field label="Configuration status" required>
                    <SelectField
                      value={record.status}
                      onChange={(value) => setStatus(value)}
                      options={['Active', 'Inactive']}
                      disabled={isEdit}
                    />
                  </Field>
                </div>
                <Field label="Bed eligibility" required>
                  <SelectField
                    value={record.eligibility || 'ANY'}
                    onChange={(value) => update('eligibility', value)}
                    options={(bedInventoryOptions?.eligibility ?? []).map((option) => ({
                      value: option.code,
                      label: option.label,
                    }))}
                  />
                </Field>
                {record.type === 'Other' && (
                  <Field label="Custom bed type" required>
                    <input
                      value={record.customType}
                      onChange={(event) => update('customType', event.target.value)}
                      placeholder="Enter bed type"
                    />
                  </Field>
                )}
                <Field label="Equipment">
                  <div className="equipment-options">
                    {(bedInventoryOptions?.equipment ?? []).map((option) => (
                      <label className="acknowledgement" key={option.code}>
                        <input
                          type="checkbox"
                          checked={(record.equipment ?? []).includes(option.code)}
                          onChange={(event) => {
                            const equipment = new Set(record.equipment ?? []);
                            if (event.target.checked) equipment.add(option.code);
                            else equipment.delete(option.code);
                            update('equipment', [...equipment]);
                          }}
                        />
                        <span>{option.label}</span>
                      </label>
                    ))}
                  </div>
                </Field>
                <Field label="Notes">
                  <textarea
                    value={record.notes || ''}
                    onChange={(event) => update('notes', event.target.value)}
                    maxLength={2000}
                    rows={2}
                  />
                </Field>
                <div className="system-info">
                  <div className="system-info-icon">
                    <Info size={16} />
                  </div>
                  <div>
                    <strong>System-controlled occupancy</strong>
                    <span>
                      {isEdit ? 'Occupancy remains ' : 'New beds start as '}
                      <b>{isEdit ? record.occupancy : 'Available'}</b>. Occupancy is managed by
                      operational workflows and cannot be edited here.
                    </span>
                  </div>
                  <span className="status-pill status-available">
                    <span className="status-dot" />
                    {isEdit ? record.occupancy : 'Available'}
                  </span>
                </div>
              </>
            )}
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="dialog-actions">
              <button
                type="button"
                className="secondary-button"
                onClick={onCancel}
                disabled={isSaving}
              >
                Cancel
              </button>
              <button type="submit" className="primary-button" disabled={isSaving}>
                {'Review '}
                {label}
                <ChevronDown size={15} className="rotate-left" />
              </button>
            </div>
          </form>
        ) : (
          <div className="dialog-body review-body">
            <div className="review-callout">
              <Check size={16} />
              <span>
                {'Review the information before saving this '}
                {label.toLowerCase()}
                .
              </span>
            </div>
            <div className="review-grid">
              <ReviewItem label={`${label} code`} value={record.code || 'Assigned on save'} />
              <ReviewItem label={`${label} name`} value={record.name} />
              <ReviewItem label={`${label} type`} value={selectedType} />
              {getLocation() && (
                <ReviewItem
                  label={kind === 'room' ? 'Ward' : 'Ward / room'}
                  value={getLocation()}
                />
              )}
              {kind === 'room' && (
                <ReviewItem label="Maximum beds" value={`${record.capacity} beds`} />
              )}
              <ReviewItem label="Configuration status" value={record.status} />
              <ReviewItem
                label="Description"
                value={
                  kind === 'ward'
                    ? record.description || '—'
                    : kind === 'room'
                      ? record.description || '—'
                      : '—'
                }
              />
            </div>
            {kind === 'bed' && (
              <div className="review-occupancy">
                <span>Occupancy status</span>
                <span className="status-pill status-available">
                  <span className="status-dot" />
                  {`${isEdit ? record.occupancy : 'Available'} \u00B7 system controlled`}
                </span>
              </div>
            )}
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="dialog-actions">
              <button
                className="secondary-button"
                onClick={() => setStep('form')}
                disabled={isSaving}
              >
                <ArrowLeft size={15} />
                {' Back to edit'}
              </button>
              <button className="primary-button" onClick={handleSave} disabled={isSaving}>
                <Check size={15} />
                {isSaving ? 'Saving...' : isEdit ? `Save ${label}` : `Add ${label}`}
              </button>
            </div>
          </div>
        )}
      </section>
    </div>
  );
}
function getInitialFormRecord(kind, existing, initialRecord, bedInventoryOptions) {
  const record = existing ? { ...existing } : initialRecord();
  if (kind !== 'bed' || record.type === 'Other') return record;
  const typeCodes = {
    'General Bed': 'STANDARD',
    'Semi-Private Bed': 'SEMI_PRIVATE',
    'Private Bed': 'PRIVATE',
    'ICU Bed': 'ICU',
    'Electric Bed': 'ELECTRIC',
  };
  const options = bedInventoryOptions?.bedTypes ?? [];
  const option =
    options.find(
      (item) =>
        item.code === record.type ||
        item.label === record.type ||
        item.code === typeCodes[record.type]
    ) ?? options[0];
  return option
    ? { ...record, type: option.code, typeLabel: option.label, customType: '' }
    : record;
}

function Field({ label, required, children }) {
  return (
    <label className="form-field">
      <span>
        {label}
        {required && <i>Required</i>}
      </span>
      {children}
    </label>
  );
}
function SelectField({ value, onChange, options, placeholder, disabled }) {
  return (
    <div className={`select-wrap ${disabled ? 'is-disabled' : ''}`}>
      <select value={value} onChange={(event) => onChange(event.target.value)} disabled={disabled}>
        {placeholder && <option value="">{placeholder}</option>}
        {options.map((option) =>
          typeof option === 'string' ? (
            <option key={option}>{option}</option>
          ) : (
            <option value={option.value} key={option.value}>
              {option.label}
            </option>
          )
        )}
      </select>
      <ChevronDown size={14} />
    </div>
  );
}
function ReviewItem({ label, value }) {
  return (
    <div className="review-item">
      <span>{label}</span>
      <strong>{value}</strong>
    </div>
  );
}
=======
  const selectedType = record.type === 'Other' ? record.customType : record.type;
  const setStatus = (value) => update('status', value);
  return <div className="modal-backdrop" role="presentation" onMouseDown={(event) => {
    if (event.target === event.currentTarget)
      onCancel();
  }}><section className="form-dialog" role="dialog" aria-modal="true" aria-labelledby="form-dialog-title"><div className="dialog-header"><div className="dialog-heading-icon"><Icon size={18} /></div><div><span className="eyebrow">{isEdit ? 'UPDATE CONFIGURATION' : 'NEW CONFIGURATION'}</span><h2 id="form-dialog-title">{step === 'review' ? `Review ${label.toLowerCase()}` : `${isEdit ? 'Edit' : 'Add'} ${label}`}</h2></div><button className="dialog-close icon-button" onClick={onCancel} aria-label="Close"><X size={18} /></button></div><div className="dialog-progress"><span className="progress-step is-complete"><span>1</span>Details</span><i className={step === 'review' ? 'progress-line is-complete' : 'progress-line'} /><span className={`progress-step ${step === 'review' ? 'is-current' : ''}`}><span>2</span>Review</span></div>{step === 'form' ? <form onSubmit={handleContinue} className="dialog-body form-body"><div className="readonly-code"><div><span>Prototype code</span><strong>{isEdit ? record.code : 'Assigned on save'}</strong></div><span className="code-tag">LOCAL</span></div>{kind === 'ward' && <><Field label="Ward name" required><input autoFocus value={record.name} onChange={(event) => update('name', event.target.value)} placeholder="e.g. North General" /></Field><div className="field-grid"><Field label="Ward type" required><SelectField value={record.type} onChange={(value) => update('type', value)} options={wardTypeOptions} /></Field><Field label="Configuration status" required><SelectField value={record.status} onChange={(value) => setStatus(value)} options={['Active', 'Inactive']} /></Field></div>{record.type === 'Other' && <Field label="Custom ward type" required><input value={record.customType} onChange={(event) => update('customType', event.target.value)} placeholder="Enter ward type" /></Field>}<Field label="Description"><textarea value={record.description} onChange={(event) => update('description', event.target.value)} placeholder="Add a short description" rows={3} /></Field></>}{kind === 'room' && <><Field label="Select ward" required><SelectField value={record.wardId} onChange={(value) => update('wardId', value)} options={wards.filter((ward) => ward.status === 'Active').map((ward) => ({ value: ward.id, label: `${ward.name} · ${ward.code}` }))} placeholder="Choose a ward" /></Field><Field label="Room number / name" required><input autoFocus value={record.name} onChange={(event) => update('name', event.target.value)} placeholder="e.g. N-201" /></Field><div className="field-grid"><Field label="Room type" required><SelectField value={record.type} onChange={(value) => update('type', value)} options={roomTypeOptions} /></Field><Field label="Maximum beds" required><input type="number" min={1} step={1} value={record.capacity} onChange={(event) => update('capacity', Number(event.target.value))} /></Field></div>{record.type === 'Other' && <Field label="Custom room type" required><input value={record.customType} onChange={(event) => update('customType', event.target.value)} placeholder="Enter room type" /></Field>}<Field label="Configuration status" required><SelectField value={record.status} onChange={(value) => setStatus(value)} options={['Active', 'Inactive']} /></Field><Field label="Description"><textarea value={record.description} onChange={(event) => update('description', event.target.value)} placeholder="Add a short description" rows={2} /></Field></>}{kind === 'bed' && <><Field label="Select ward" required><SelectField value={record.wardId} onChange={(value) => update('wardId', value)} options={wards.filter((ward) => ward.status === 'Active').map((ward) => ({ value: ward.id, label: `${ward.name} · ${ward.code}` }))} placeholder="Choose a ward" /></Field><div className="field-grid"><Field label="Select room" required><SelectField value={record.roomId} onChange={(value) => update('roomId', value)} options={availableRooms.filter((room) => room.status === 'Active').map((room) => ({ value: room.id, label: `${room.name} · ${room.code}` }))} placeholder="Choose a room" disabled={!(record.wardId)} /></Field><Field label="Bed number / name" required><input autoFocus value={record.name} onChange={(event) => update('name', event.target.value)} placeholder="e.g. N-201-A" /></Field></div><div className="field-grid"><Field label="Bed type" required><SelectField value={record.type} onChange={(value) => update('type', value)} options={bedTypeOptions} /></Field><Field label="Configuration status" required><SelectField value={record.status} onChange={(value) => setStatus(value)} options={['Active', 'Inactive']} /></Field></div>{record.type === 'Other' && <Field label="Custom bed type" required><input value={record.customType} onChange={(event) => update('customType', event.target.value)} placeholder="Enter bed type" /></Field>}<div className="system-info"><div className="system-info-icon"><Info size={16} /></div><div><strong>System-controlled occupancy</strong><span>{"New beds start as "}<b>Available</b>. Occupancy is managed by operational workflows and cannot be edited here.</span></div><span className="status-pill status-available"><span className="status-dot" />Available</span></div></>}{error && <div className="form-error" role="alert">{error}</div>}<div className="dialog-actions"><button type="button" className="secondary-button" onClick={onCancel}>Cancel</button><button type="submit" className="primary-button">{"Review "}{label}<ChevronDown size={15} className="rotate-left" /></button></div></form> : <div className="dialog-body review-body"><div className="review-callout"><Check size={16} /><span>{"Review the information before saving this "}{label.toLowerCase()}{"."}</span></div><div className="review-grid"><ReviewItem label={`${label} code`} value={record.code || 'Assigned on save'} /><ReviewItem label={`${label} name`} value={record.name} /><ReviewItem label={`${label} type`} value={selectedType} />{getLocation() && <ReviewItem label={kind === 'room' ? 'Ward' : 'Ward / room'} value={getLocation()} />}{kind === 'room' && <ReviewItem label="Maximum beds" value={`${record.capacity} beds`} />}<ReviewItem label="Configuration status" value={record.status} /><ReviewItem label="Description" value={kind === 'ward' ? record.description || '—' : kind === 'room' ? record.description || '—' : '—'} /></div>{kind === 'bed' && <div className="review-occupancy"><span>Occupancy status</span><span className="status-pill status-available"><span className="status-dot" />{"Available \u00B7 system controlled"}</span></div>}<div className="dialog-actions"><button className="secondary-button" onClick={() => setStep('form')}><ArrowLeft size={15} />{" Back to edit"}</button><button className="primary-button" onClick={() => onSave(record, isEdit)}><Check size={15} />{isEdit ? `Save ${label}` : `Add ${label}`}</button></div></div>}</section></div>;
}
function Field({ label, required, children }) {
  return <label className="form-field"><span>{label}{required && <i>Required</i>}</span>{children}</label>;
}
function SelectField({ value, onChange, options, placeholder, disabled }) {
  return <div className={`select-wrap ${disabled ? 'is-disabled' : ''}`}><select value={value} onChange={(event) => onChange(event.target.value)} disabled={disabled}>{placeholder && <option value="">{placeholder}</option>}{options.map((option) => typeof option === 'string' ? <option key={option}>{option}</option> : <option value={option.value} key={option.value}>{option.label}</option>)}</select><ChevronDown size={14} /></div>;
}
function ReviewItem({ label, value }) { return <div className="review-item"><span>{label}</span><strong>{value}</strong></div>; }
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
