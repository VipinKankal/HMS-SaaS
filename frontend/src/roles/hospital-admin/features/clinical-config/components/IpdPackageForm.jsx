import { useMemo, useState, useEffect } from 'react';
import { X, Info, Plus, Check, Trash2, ArrowLeft, ChevronDown } from 'lucide-react';

import { getIpdPackageOptions } from '../services/ipdPackageApi';

const initialDraft = {
  name: '',
  category: '',
  departmentId: '',
  description: '',
  roomCategory: '',
  bedCategory: '',
  includedDays: '',
  coverageStartRule: '',
  accommodationNotes: '',
  clinicalEligibilityNotes: '',
  exclusions: '',
  additionalChargesNotes: '',
  internalNotes: '',
  includedServices: [{ serviceType: '', serviceId: '', quantity: 1, coverageNotes: '' }],
  status: 'DRAFT',
};

export function IpdPackageForm({
  existing,
  categories,
  categoryLoading,
  categoryError,
  onRetryCategories,
  onCancel,
  onSave,
}) {
  const [draft, setDraft] = useState(() => {
    if (!existing) return initialDraft;
    const category = categories.find(
      (item) =>
        item.status === 'Active' &&
        item.name.toLowerCase() === String(existing.category ?? '').toLowerCase()
    );
    return {
      ...initialDraft,
      ...existing,
      category: category?.name ?? existing.category ?? '',
      includedServices:
        existing.includedServices?.map((service) => ({
          serviceType: service.serviceType,
          serviceId: service.serviceId,
          quantity: service.quantity,
          coverageNotes: service.coverageNotes ?? '',
        })) ?? initialDraft.includedServices,
      status: String(existing.status ?? 'DRAFT').toUpperCase(),
    };
  });
  const [options, setOptions] = useState(null);
  const [optionsLoading, setOptionsLoading] = useState(true);
  const [optionsError, setOptionsError] = useState('');
  const [retryToken, setRetryToken] = useState(0);
  const [step, setStep] = useState('form');
  const [error, setError] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const activeCategories = useMemo(
    () => categories.filter((category) => category.status === 'Active'),
    [categories]
  );

  useEffect(() => {
    let active = true;
    setOptionsLoading(true);
    setOptionsError('');
    getIpdPackageOptions()
      .then((result) => {
        if (active) setOptions(result);
      })
      .catch((loadError) => {
        if (active) {
          setOptionsError(
            loadError instanceof Error ? loadError.message : 'Unable to load package options.'
          );
        }
      })
      .finally(() => {
        if (active) setOptionsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [retryToken]);

  const update = (key, value) => {
    setDraft((current) => ({ ...current, [key]: value }));
    setError('');
  };
  const updateService = (index, key, value) => {
    setDraft((current) => ({
      ...current,
      includedServices: current.includedServices.map((service, serviceIndex) =>
        serviceIndex === index
          ? {
              ...service,
              [key]: value,
              ...(key === 'serviceType' ? { serviceId: '' } : {}),
            }
          : service
      ),
    }));
    setError('');
  };
  const validate = () => {
    if (draft.name.trim().length < 3 || draft.name.trim().length > 150) {
      return 'Package name must be between 3 and 150 characters.';
    }
    if (!activeCategories.some((category) => category.name === draft.category)) {
      return 'Select an active package category from this branch.';
    }
    if (!options?.departments.some((department) => department.id === draft.departmentId)) {
      return 'Select a department from this branch.';
    }
    if (!draft.description.trim() || draft.description.length > 2000) {
      return 'Package description is required and must be 2000 characters or fewer.';
    }
    if (!draft.roomCategory.trim() || draft.roomCategory.trim().length > 100) {
      return 'Room category is required and must be 100 characters or fewer.';
    }
    if (!Number.isInteger(Number(draft.includedDays)) || Number(draft.includedDays) <= 0) {
      return 'Included days must be a positive whole number.';
    }
    if (!draft.coverageStartRule.trim() || draft.coverageStartRule.trim().length > 100) {
      return 'Coverage start rule is required and must be 100 characters or fewer.';
    }
    if (!draft.includedServices.length) return 'Add at least one included service.';

    const seenServices = new Set();
    for (const service of draft.includedServices) {
      const availableServices =
        service.serviceType === 'LAB'
          ? options.laboratoryTests
          : service.serviceType === 'RADIOLOGY'
            ? options.radiologyServices
            : [];
      if (!availableServices.some((item) => item.id === service.serviceId)) {
        return 'Select a valid included service.';
      }
      if (!Number.isInteger(Number(service.quantity)) || Number(service.quantity) <= 0) {
        return 'Each included service needs a positive whole-number quantity.';
      }
      const uniqueKey = `${service.serviceType}:${service.serviceId}`;
      if (seenServices.has(uniqueKey)) return 'The same service cannot be added more than once.';
      seenServices.add(uniqueKey);
    }
    return '';
  };
  const continueToReview = (event) => {
    event.preventDefault();
    if (categoryLoading || optionsLoading) return;
    if (categoryError || optionsError) {
      setError(categoryError || optionsError);
      return;
    }
    const validationMessage = validate();
    if (validationMessage) {
      setError(validationMessage);
      return;
    }
    setError('');
    setStep('review');
  };
  const confirmSave = async () => {
    setError('');
    setIsSaving(true);
    try {
      await onSave(draft, Boolean(existing));
    } catch (saveError) {
      setError(
        saveError instanceof Error ? saveError.message : 'Unable to create the IPD package.'
      );
    } finally {
      setIsSaving(false);
    }
  };
  const loadError = categoryError || optionsError;

  return (
    <div
      className="modal-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !isSaving) onCancel();
      }}
    >
      <section
        className="form-dialog clinical-form-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="ipd-package-form-title"
      >
        <div className="dialog-header">
          <div className="dialog-heading-icon">
            <Info size={18} />
          </div>
          <div>
            <span className="eyebrow">NEW PACKAGE CONFIGURATION</span>
            <h2 id="ipd-package-form-title">
              {step === 'review'
                ? existing
                  ? 'Review package changes'
                  : 'Review IPD package'
                : existing
                  ? 'Edit IPD package'
                  : 'Add IPD package'}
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
            <span>1</span>
            Details
          </span>
          <i className={step === 'review' ? 'progress-line is-complete' : 'progress-line'} />
          <span className={`progress-step ${step === 'review' ? 'is-current' : ''}`}>
            <span>2</span>
            Review
          </span>
        </div>
        {step === 'form' ? (
          <form onSubmit={continueToReview} className="dialog-body form-body clinical-form-body">
            <div className="readonly-code">
              <div>
                <span>IPD package code</span>
                <strong>
                  {existing ? `${existing.code} · new version on save` : 'Auto-generated on save'}
                </strong>
              </div>
              <span className="code-tag">LIVE</span>
            </div>
            {(optionsLoading || categoryLoading) && (
              <div className="workflow-info" role="status">
                <Info size={15} />
                <span>Loading branch categories, departments, and services...</span>
              </div>
            )}
            {loadError && (
              <div className="form-error" role="alert">
                <span>{loadError}</span>
                {categoryError && (
                  <button type="button" className="filter-reset" onClick={onRetryCategories}>
                    Retry categories
                  </button>
                )}
                {optionsError && (
                  <button
                    type="button"
                    className="filter-reset"
                    onClick={() => setRetryToken((current) => current + 1)}
                  >
                    Retry options
                  </button>
                )}
              </div>
            )}
            <Field label="Package name" required>
              <input
                autoFocus
                maxLength={150}
                value={draft.name}
                onChange={(event) => update('name', event.target.value)}
                placeholder="Enter package name"
              />
            </Field>
            <Field label="Package category" required>
              <SelectField
                value={draft.category}
                onChange={(value) => update('category', value)}
                disabled={categoryLoading || activeCategories.length === 0}
                options={activeCategories.map((category) => ({
                  value: category.name,
                  label: category.name,
                }))}
                placeholder={
                  activeCategories.length ? 'Select category' : 'No active categories available'
                }
              />
            </Field>
            <Field label="Department" required>
              <SelectField
                value={draft.departmentId}
                onChange={(value) => update('departmentId', value)}
                disabled={optionsLoading || !options?.departments.length}
                options={(options?.departments ?? []).map((department) => ({
                  value: department.id,
                  label: `${department.name}${department.code ? ` (${department.code})` : ''}`,
                }))}
                placeholder="Select department"
              />
            </Field>
            <Field label="Description" required>
              <textarea
                maxLength={2000}
                value={draft.description}
                onChange={(event) => update('description', event.target.value)}
                placeholder="Describe what this package covers"
                rows={3}
              />
            </Field>
            <div className="review-grid">
              <Field label="Room category" required>
                <input
                  maxLength={100}
                  value={draft.roomCategory}
                  onChange={(event) => update('roomCategory', event.target.value)}
                  placeholder="e.g. General"
                />
              </Field>
              <Field label="Bed category">
                <input
                  maxLength={100}
                  value={draft.bedCategory}
                  onChange={(event) => update('bedCategory', event.target.value)}
                  placeholder="Optional"
                />
              </Field>
              <Field label="Included days" required>
                <input
                  type="number"
                  min={1}
                  step={1}
                  value={draft.includedDays}
                  onChange={(event) => update('includedDays', event.target.value)}
                  placeholder="e.g. 3"
                />
              </Field>
              <Field label="Coverage start rule" required>
                <input
                  maxLength={100}
                  value={draft.coverageStartRule}
                  onChange={(event) => update('coverageStartRule', event.target.value)}
                  placeholder="e.g. From admission date"
                />
              </Field>
            </div>
            <div className="form-field">
              <span>
                Included services <i>Required</i>
              </span>
              <div className="ipd-included-services">
                {draft.includedServices.map((service, index) => {
                  const serviceOptions =
                    service.serviceType === 'LAB'
                      ? (options?.laboratoryTests ?? [])
                      : service.serviceType === 'RADIOLOGY'
                        ? (options?.radiologyServices ?? [])
                        : [];
                  return (
                    <div className="ipd-included-service" key={`service-${index}`}>
                      <SelectField
                        value={service.serviceType}
                        onChange={(value) => updateService(index, 'serviceType', value)}
                        disabled={optionsLoading}
                        options={[
                          { value: 'LAB', label: 'Laboratory' },
                          { value: 'RADIOLOGY', label: 'Radiology' },
                        ]}
                        placeholder="Service type"
                      />
                      <SelectField
                        value={service.serviceId}
                        onChange={(value) => updateService(index, 'serviceId', value)}
                        disabled={optionsLoading || !service.serviceType}
                        options={serviceOptions.map((option) => ({
                          value: option.id,
                          label: `${option.name}${option.code ? ` (${option.code})` : ''}`,
                        }))}
                        placeholder="Select service"
                      />
                      <input
                        type="number"
                        min={1}
                        step={1}
                        aria-label={`Quantity for service ${index + 1}`}
                        value={service.quantity}
                        onChange={(event) => updateService(index, 'quantity', event.target.value)}
                      />
                      <textarea
                        className="ipd-service-coverage"
                        maxLength={1000}
                        aria-label={`Coverage notes for service ${index + 1}`}
                        value={service.coverageNotes}
                        onChange={(event) =>
                          updateService(index, 'coverageNotes', event.target.value)
                        }
                        placeholder="Optional coverage notes"
                        rows={2}
                      />
                      <button
                        type="button"
                        className="icon-button"
                        aria-label={`Remove service ${index + 1}`}
                        disabled={draft.includedServices.length === 1}
                        onClick={() =>
                          setDraft((current) => ({
                            ...current,
                            includedServices: current.includedServices.filter(
                              (_, serviceIndex) => serviceIndex !== index
                            ),
                          }))
                        }
                      >
                        <Trash2 size={16} />
                      </button>
                    </div>
                  );
                })}
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() =>
                    setDraft((current) => ({
                      ...current,
                      includedServices: [
                        ...current.includedServices,
                        { serviceType: '', serviceId: '', quantity: 1, coverageNotes: '' },
                      ],
                    }))
                  }
                >
                  <Plus size={15} />
                  Add service
                </button>
              </div>
            </div>
            <Field label="Accommodation notes">
              <textarea
                maxLength={2000}
                value={draft.accommodationNotes}
                onChange={(event) => update('accommodationNotes', event.target.value)}
                rows={2}
              />
            </Field>
            <Field label="Clinical eligibility notes">
              <textarea
                maxLength={2000}
                value={draft.clinicalEligibilityNotes}
                onChange={(event) => update('clinicalEligibilityNotes', event.target.value)}
                rows={2}
              />
            </Field>
            <Field label="Exclusions">
              <textarea
                maxLength={4000}
                value={draft.exclusions}
                onChange={(event) => update('exclusions', event.target.value)}
                rows={2}
              />
            </Field>
            <Field label="Additional charges notes">
              <textarea
                maxLength={2000}
                value={draft.additionalChargesNotes}
                onChange={(event) => update('additionalChargesNotes', event.target.value)}
                rows={2}
              />
            </Field>
            <Field label="Internal notes">
              <textarea
                maxLength={2000}
                value={draft.internalNotes}
                onChange={(event) => update('internalNotes', event.target.value)}
                rows={2}
              />
            </Field>
            <Field label="Package status" required>
              <SelectField
                value={draft.status}
                onChange={(value) => update('status', value)}
                options={[
                  { value: 'DRAFT', label: 'Draft' },
                  { value: 'ACTIVE', label: 'Active' },
                  { value: 'INACTIVE', label: 'Inactive' },
                ]}
              />
            </Field>
            {error && (
              <div className="form-error" role="alert">
                {error}
              </div>
            )}
            <div className="dialog-actions">
              <button type="button" className="secondary-button" onClick={onCancel}>
                Cancel
              </button>
              <button
                type="submit"
                className="primary-button"
                disabled={categoryLoading || optionsLoading || Boolean(loadError)}
              >
                Review package
                <ChevronDown size={15} className="rotate-left" />
              </button>
            </div>
          </form>
        ) : (
          <div className="dialog-body review-body">
            <div className="review-callout">
              <Check size={16} />
              <span>Review the package definition before saving it to this branch.</span>
            </div>
            <div className="review-grid">
              <ReviewItem label="Package code" value="Auto-generated on save" />
              <ReviewItem label="Package name" value={draft.name} />
              <ReviewItem label="Category" value={draft.category} />
              <ReviewItem
                label="Department"
                value={
                  options?.departments.find((department) => department.id === draft.departmentId)
                    ?.name
                }
              />
              <ReviewItem label="Description" value={draft.description} />
              <ReviewItem label="Room category" value={draft.roomCategory} />
              <ReviewItem label="Bed category" value={draft.bedCategory} />
              <ReviewItem label="Included days" value={draft.includedDays} />
              <ReviewItem label="Coverage start rule" value={draft.coverageStartRule} />
              <ReviewItem
                label="Included services"
                value={draft.includedServices
                  .map((service) => {
                    const serviceOptions =
                      service.serviceType === 'LAB'
                        ? options?.laboratoryTests
                        : options?.radiologyServices;
                    const selectedService = serviceOptions?.find(
                      (option) => option.id === service.serviceId
                    );
                    return selectedService ? `${selectedService.name} × ${service.quantity}` : '';
                  })
                  .filter(Boolean)
                  .join(', ')}
              />
              <ReviewItem label="Package status" value={draft.status} />
              <ReviewItem label="Accommodation notes" value={draft.accommodationNotes} />
              <ReviewItem label="Clinical eligibility" value={draft.clinicalEligibilityNotes} />
              <ReviewItem label="Exclusions" value={draft.exclusions} />
              <ReviewItem label="Additional charges" value={draft.additionalChargesNotes} />
              <ReviewItem label="Internal notes" value={draft.internalNotes} />
            </div>
            <div className="preserve-notice">
              <Info size={15} />
              <span>Pricing is configured separately after the package definition is created.</span>
            </div>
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
                Back to edit
              </button>
              <button className="primary-button" onClick={confirmSave} disabled={isSaving}>
                <Check size={15} />
                {isSaving ? 'Saving...' : 'Confirm & Save'}
              </button>
            </div>
          </div>
        )}
      </section>
    </div>
  );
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

function SelectField({ value, onChange, options, placeholder, disabled = false }) {
  return (
    <div className="select-wrap">
      <select value={value} onChange={(event) => onChange(event.target.value)} disabled={disabled}>
        <option value="">{placeholder ?? 'Select an option'}</option>
        {options.map((option) => (
          <option value={option.value} key={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <ChevronDown size={14} />
    </div>
  );
}

function ReviewItem({ label, value }) {
  return (
    <div className="review-item">
      <span>{label}</span>
      <strong>{value || '—'}</strong>
    </div>
  );
}
