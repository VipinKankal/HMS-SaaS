'use strict';

import { Info } from 'lucide-react';

import { ReviewPairs, SummaryBlock } from './review-blocks';
import { formatDateValue, formatIndianMobileInput } from '../../lib/format';
import { todayIso, ARRIVAL_TYPES, ID_PROOF_HINTS, GENDER_OPTIONS } from './definitions';
import { Field, TextInput, PhoneInput, SelectInput, TextAreaInput, DocumentUpload } from './fields';
import {
  RELATIONSHIPS,
  ID_PROOF_TYPES,
  calculateAgeFromDob,
  EMERGENCY_CONSENT_STATUSES,
} from '../../lib/patients/mappers';

const toOptions = (values) => values.map((value) => ({ value, label: value }));
const IDENTITY_OPTIONS = [
  {
    value: 'known',
    title: 'Known patient',
    detail: 'Register with whatever name and details are available right now.',
  },
  {
    value: 'unknown',
    title: 'Unknown patient',
    detail: 'The patient identity is unverified. Details can be updated later.',
  },
];
const RELATIONSHIP_OPTIONS = toOptions(RELATIONSHIPS);
const ARRIVAL_OPTIONS = toOptions(ARRIVAL_TYPES);
const ID_TYPE_OPTIONS = toOptions(ID_PROOF_TYPES);
const CONSENT_OPTIONS = toOptions(EMERGENCY_CONSENT_STATUSES);
export function EmergencyStepPanel({ stepId, ctx }) {
  const { form, errors, setField, documents } = ctx;
  if (stepId === 'identity') {
    const ageNumber = form.dob ? calculateAgeFromDob(form.dob, new Date(), ctx.timeZone) : '\u2014';
    const ageLabel = ageNumber === '\u2014' ? '\u2014' : `${ageNumber} yrs`;
    return (
      <div className="grid grid-cols-2 gap-x-5 gap-y-5">
        <fieldset className="col-span-2">
          <legend className="text-[12.5px] font-semibold tracking-[0.005em] text-ink-soft">
            Patient identity
          </legend>
          <div className="mt-2 grid grid-cols-2 gap-3">
            {IDENTITY_OPTIONS.map((option) => {
              const selected = form.identity === option.value;
              return (
                <label
                  key={option.value}
                  className={`flex cursor-pointer items-start gap-3 rounded-xl border px-4 py-3.5 transition-colors ${selected ? 'border-brand bg-brand-wash ring-1 ring-brand' : 'border-line bg-surface hover:border-brand-line'}`}
                >
                  <input
                    type="radio"
                    name="identity"
                    value={option.value}
                    checked={selected}
                    onChange={() => setField('identity', option.value)}
                    className="accent-brand mt-0.5 size-4 shrink-0 cursor-pointer"
                  />
                  <span>
                    <span className="block text-[13.5px] font-semibold text-ink">
                      {option.title}
                    </span>
                    <span className="mt-0.5 block text-[12px] leading-snug text-ink-soft">
                      {option.detail}
                    </span>
                  </span>
                </label>
              );
            })}
          </div>
        </fieldset>

        {form.identity === 'unknown' ? (
          <div className="col-span-2 flex items-start gap-3 rounded-xl border border-line bg-mist px-4 py-3.5">
            <Info size={16} aria-hidden="true" className="mt-0.5 shrink-0 text-ink-soft" />
            <p className="text-[12.5px] leading-relaxed text-ink-soft">
              <span className="font-semibold text-ink">Unverified identity.</span> This patient will
              be registered as “Unknown Emergency Patient”. You can update the name once it is
              known.
            </p>
          </div>
        ) : (
          <>
            <Field id="field-firstName" label="Patient first name">
              <TextInput
                id="field-firstName"
                value={form.firstName}
                onChange={(event) => setField('firstName', event.target.value)}
                placeholder="Enter name if known"
                autoComplete="off"
              />
            </Field>
            <Field id="field-middleName" label="Patient middle name">
              <TextInput
                id="field-middleName"
                value={form.middleName}
                onChange={(event) => setField('middleName', event.target.value)}
                placeholder="Optional"
                autoComplete="off"
              />
            </Field>
            <Field id="field-lastName" label="Patient last name">
              <TextInput
                id="field-lastName"
                value={form.lastName}
                onChange={(event) => setField('lastName', event.target.value)}
                placeholder="Enter last name if known"
                autoComplete="off"
              />
            </Field>
          </>
        )}

        <Field id="field-gender" label="Gender">
          <SelectInput
            id="field-gender"
            placeholder="Select gender"
            options={GENDER_OPTIONS}
            value={form.gender}
            onChange={(event) => setField('gender', event.target.value)}
          />
        </Field>
        <Field id="field-dob" label="Date of birth">
          <TextInput
            id="field-dob"
            type="date"
            max={todayIso(ctx.timeZone)}
            value={form.dob}
            onChange={(event) => setField('dob', event.target.value)}
          />
        </Field>
        <Field
          id="field-age"
          label="Age"
          hint="Calculated from date of birth."
        >
          <TextInput
            id="field-age"
            readOnly
            value={ageLabel}
            aria-label="Age, calculated from date of birth"
          />
        </Field>
        <Field
          id="field-mobile"
          label="Mobile number"
          hint="Optional — helps match the patient on a return visit."
        >
          <PhoneInput
            id="field-mobile"
            prefix="+91"
            value={form.mobile}
            onChange={(event) => setField('mobile', formatIndianMobileInput(event.target.value))}
            placeholder="98765 43210"
            maxLength={20}
          />
        </Field>
      </div>
    );
  }
  if (stepId === 'attendant') {
    return (
      <div className="grid grid-cols-2 gap-x-5 gap-y-5">
        <Field id="field-attendantName" label="Attendant name">
          <TextInput
            id="field-attendantName"
            value={form.attendantName}
            onChange={(event) => setField('attendantName', event.target.value)}
            placeholder="Who brought the patient in"
            autoComplete="off"
          />
        </Field>
        <Field id="field-attendantMobile" label="Attendant mobile">
          <PhoneInput
            id="field-attendantMobile"
            prefix="+91"
            value={form.attendantMobile}
            onChange={(event) => setField('attendantMobile', event.target.value)}
            placeholder="Phone number"
            maxLength={16}
          />
        </Field>
        <Field id="field-relationship" label="Relationship with patient">
          <SelectInput
            id="field-relationship"
            placeholder="Select relationship"
            options={RELATIONSHIP_OPTIONS}
            value={form.relationship}
            onChange={(event) => setField('relationship', event.target.value)}
          />
        </Field>
        <Field id="field-arrivalType" label="Arrival type">
          <SelectInput
            id="field-arrivalType"
            placeholder="Select arrival type"
            options={ARRIVAL_OPTIONS}
            value={form.arrivalType}
            onChange={(event) => setField('arrivalType', event.target.value)}
          />
        </Field>
        <Field id="field-arrivalTime" label="Arrival date & time" className="col-span-2">
          <TextInput
            id="field-arrivalTime"
            readOnly
            tabIndex={-1}
            value="Recorded automatically at registration"
            aria-label="Arrival date and time, recorded automatically"
          />
        </Field>
        <Field id="field-remarks" label="Administrative remarks" className="col-span-2">
          <TextAreaInput
            id="field-remarks"
            value={form.remarks}
            onChange={(event) => setField('remarks', event.target.value)}
            placeholder="Optional notes for the reception or clinical team"
          />
        </Field>
      </div>
    );
  }
  if (stepId === 'consent') {
    return (
      <div className="grid grid-cols-2 gap-x-5 gap-y-5">
        <Field id="field-idType" label="ID proof type">
          <SelectInput
            id="field-idType"
            placeholder="Select ID proof type"
            options={ID_TYPE_OPTIONS}
            value={form.idType}
            onChange={(event) => setField('idType', event.target.value)}
          />
        </Field>
        <Field
          id="field-idNumber"
          label="ID number"
          hint={
            form.idType
              ? ID_PROOF_HINTS[form.idType]
              : 'Optional in an emergency. Pick an ID type to see the expected format.'
          }
        >
          <TextInput
            id="field-idNumber"
            value={form.idNumber}
            onChange={(event) => setField('idNumber', event.target.value)}
            placeholder="Enter ID number"
            autoComplete="off"
          />
        </Field>
        <div className="col-span-2">
          <DocumentUpload
            documents={documents}
            documentType={form.idType}
            errors={ctx.documentErrors}
            onAdd={ctx.addDocuments}
            onRemove={ctx.removeDocument}
            onView={ctx.viewDocument}
          />
        </div>

        <div className="col-span-2 mt-1 grid gap-4 border-t border-line-soft pt-5">
          <div>
            <h3 className="text-[13.5px] font-semibold text-ink">Consent information</h3>
            <p className="mt-1 text-[12.5px] leading-relaxed text-ink-soft">
              Emergency registration can proceed when consent is unavailable — document the reason
              so the clinical team can follow up.
            </p>
          </div>
          <div className="grid grid-cols-2 gap-x-5 gap-y-5">
            <Field
              id="field-consentStatus"
              label="Consent status"
              required
              error={errors.consentStatus}
              className={form.consentStatus === 'Unavailable' ? '' : 'col-span-2'}
            >
              <SelectInput
                id="field-consentStatus"
                error={errors.consentStatus}
                placeholder="Select consent status"
                options={CONSENT_OPTIONS}
                value={form.consentStatus}
                onChange={(event) => setField('consentStatus', event.target.value)}
              />
            </Field>
            {form.consentStatus === 'Unavailable' && (
              <Field
                id="field-consentReason"
                label="Reason consent is unavailable"
                required
                error={errors.consentReason}
                className="consent-reason-field col-span-2"
              >
                <TextAreaInput
                  id="field-consentReason"
                  error={errors.consentReason}
                  value={form.consentReason}
                  onChange={(event) => setField('consentReason', event.target.value)}
                  placeholder="Document why consent could not be obtained"
                  autoFocus
                />
              </Field>
            )}
          </div>
        </div>
      </div>
    );
  }
  const knownName = [form.firstName, form.middleName, form.lastName]
    .map((part) => part.trim())
    .filter(Boolean)
    .join(' ');
  const patientName =
    form.identity === 'unknown'
      ? 'Unknown Emergency Patient'
      : knownName || 'Unknown Emergency Patient';
  const ageNumber = form.dob ? calculateAgeFromDob(form.dob, new Date(), ctx.timeZone) : '\u2014';
  const birthLabel = form.dob
    ? `${formatDateValue(form.dob)}${ageNumber === '\u2014' ? '' : ` (${ageNumber} yrs)`}`
    : '\u2014';
  const consentItems = [
    ['ID proof type', form.idType],
    ['ID number', form.idNumber],
    ['Documents', documents.length > 0 ? `${documents.length} attached` : 'None attached'],
    ['Consent status', form.consentStatus],
  ];
  if (form.consentStatus === 'Unavailable') {
    consentItems.push(['Consent exception', form.consentReason]);
  }
  return (
    <div className="grid gap-6">
      <SummaryBlock title="Patient identity" onEdit={() => ctx.onEditStep('identity')}>
        <ReviewPairs
          items={[
            ['Patient name', patientName],
            [
              'Identity',
              form.identity === 'unknown'
                ? 'Unknown patient \u2014 unverified identity'
                : 'Known patient',
            ],
            ['Gender', GENDER_OPTIONS.find((option) => option.value === form.gender || option.label === form.gender)?.label || 'Unknown'],
            ['Date of birth / age', birthLabel],
            ['Mobile number', form.mobile ? `+91 ${formatIndianMobileInput(form.mobile)}` : '\u2014'],
          ]}
        />
      </SummaryBlock>

      <SummaryBlock title="Attendant & arrival" onEdit={() => ctx.onEditStep('attendant')}>
        <ReviewPairs
          items={[
            ['Attendant name', form.attendantName],
            [
              'Attendant mobile',
              form.attendantMobile ? `+91 ${formatIndianMobileInput(form.attendantMobile)}` : '\u2014',
            ],
            ['Relationship', form.relationship],
            ['Arrival type', form.arrivalType],
            ['Remarks', form.remarks],
          ]}
        />
      </SummaryBlock>

      <SummaryBlock title="ID proof & consent" onEdit={() => ctx.onEditStep('consent')}>
        <ReviewPairs items={consentItems} />
        {documents.length > 0 && (
          <ul className="mt-4 grid gap-1.5">
            {documents.map((document) => (
              <li
                key={document.id}
                className="flex items-center justify-between gap-3 rounded-lg border border-line bg-mist px-3 py-2 text-[12.5px]"
              >
                <span className="truncate text-ink-soft">{document.file.name}</span>
                <button
                  type="button"
                  onClick={() => ctx.viewDocument(document)}
                  className="shrink-0 cursor-pointer font-semibold text-brand transition-colors hover:text-brand-strong"
                >
                  View
                </button>
              </li>
            ))}
          </ul>
        )}
      </SummaryBlock>
    </div>
  );
}
