'use strict';

import { AlertCircle, ShieldCheck } from 'lucide-react';

import { ReviewPairs, SummaryBlock } from './review-blocks';
import { formatDateValue, formatIndianMobileInput } from '../../lib/format';
import { Field, TextInput, PhoneInput, SelectInput, DocumentUpload } from './fields';
import { todayIso, INDIAN_STATES, ID_PROOF_HINTS, GENDER_OPTIONS, BLOOD_GROUP_OPTIONS } from './definitions';
import {
  COUNTRIES,
  RELATIONSHIPS,
  ID_PROOF_TYPES,
  MARITAL_STATUSES,
  calculateAgeFromDob,
} from '../../lib/patients/mappers';

const toOptions = (values) => values.map((value) => ({ value, label: value }));
const MARITAL_OPTIONS = toOptions(MARITAL_STATUSES);
const RELATIONSHIP_OPTIONS = toOptions(RELATIONSHIPS);
const COUNTRY_OPTIONS = toOptions(COUNTRIES);
const STATE_OPTIONS = toOptions(INDIAN_STATES);
const ID_TYPE_OPTIONS = toOptions(ID_PROOF_TYPES);
export function StandardStepPanel({ stepId, ctx }) {
  const { form, errors, setField, documents } = ctx;
  const ageNumber = form.dob ? calculateAgeFromDob(form.dob, new Date(), ctx.timeZone) : '\u2014';
  const ageLabel = ageNumber === '\u2014' ? '\u2014' : `${ageNumber} yrs`;
  if (stepId === 'identity') {
    return (
      <div className="grid grid-cols-2 gap-x-5 gap-y-5">
        <Field id="field-firstName" label="First name" required error={errors.firstName}>
          <TextInput
            id="field-firstName"
            error={errors.firstName}
            value={form.firstName}
            onChange={(event) => setField('firstName', event.target.value)}
            placeholder="Asha"
            autoComplete="given-name"
          />
        </Field>
        <Field id="field-middleName" label="Middle name" error={errors.middleName}>
          <TextInput
            id="field-middleName"
            error={errors.middleName}
            value={form.middleName}
            onChange={(event) => setField('middleName', event.target.value)}
            placeholder="Optional"
            autoComplete="additional-name"
          />
        </Field>
        <Field
          id="field-lastName"
          label="Last name"
          hint="Leave blank when the patient has a single legal name."
          error={errors.lastName}
        >
          <TextInput
            id="field-lastName"
            error={errors.lastName}
            value={form.lastName}
            onChange={(event) => setField('lastName', event.target.value)}
            placeholder="Verma"
            autoComplete="family-name"
          />
        </Field>
        <Field id="field-gender" label="Gender" required error={errors.gender}>
          <SelectInput
            id="field-gender"
            error={errors.gender}
            placeholder="Select gender"
            options={GENDER_OPTIONS}
            value={form.gender}
            onChange={(event) => setField('gender', event.target.value)}
          />
        </Field>
        <Field id="field-dob" label="Date of birth" required error={errors.dob}>
          <TextInput
            id="field-dob"
            error={errors.dob}
            type="date"
            max={todayIso(ctx.timeZone)}
            value={form.dob}
            onChange={(event) => setField('dob', event.target.value)}
          />
        </Field>
        <Field id="field-age" label="Age">
          <TextInput
            id="field-age"
            readOnly
            value={ageLabel}
            aria-label="Age, calculated from date of birth"
            aria-describedby="field-age-hint"
          />
          <span id="field-age-hint" className="text-[12px] leading-snug text-ink-soft">
            Calculated from date of birth
          </span>
        </Field>
        <Field id="field-bloodGroup" label="Blood group" error={errors.bloodGroup}>
          <SelectInput
            id="field-bloodGroup"
            error={errors.bloodGroup}
            placeholder="Select blood group"
            options={BLOOD_GROUP_OPTIONS}
            value={form.bloodGroup}
            onChange={(event) => setField('bloodGroup', event.target.value)}
          />
        </Field>
        <Field id="field-maritalStatus" label="Marital status" error={errors.maritalStatus}>
          <SelectInput
            id="field-maritalStatus"
            error={errors.maritalStatus}
            placeholder="Select marital status"
            options={MARITAL_OPTIONS}
            value={form.maritalStatus}
            onChange={(event) => setField('maritalStatus', event.target.value)}
          />
        </Field>
        {(ctx.identityCheck.pending || ctx.identityCheck.error || ctx.identityCheck.matches.length > 0) && (
          <div className="col-span-2" aria-live="polite">
            {ctx.identityCheck.pending && (
              <p role="status" className="text-[12.5px] text-ink-soft">
                Checking for an existing patient with this name and date of birth…
              </p>
            )}
            {ctx.identityCheck.error && (
              <p role="status" className="text-[12.5px] text-signal-strong">
                {ctx.identityCheck.error}
              </p>
            )}
            {ctx.identityCheck.matches.length > 0 && (
              <div className="rounded-lg border border-signal-line bg-signal-tint px-3 py-2.5">
                <p className="text-[12.5px] font-semibold text-signal-strong">
                  Possible existing patient match — review before continuing.
                </p>
                <ul className="mt-1 grid gap-1 text-[12px] text-signal-strong">
                  {ctx.identityCheck.matches.map((patient) => (
                    <li key={patient.id}>
                      {[patient.firstName, patient.middleName, patient.lastName]
                        .filter(Boolean)
                        .join(' ')}{' '}
                      · {patient.uhid}
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        )}
      </div>
    );
  }
  if (stepId === 'contact') {
    return (
      <div className="grid grid-cols-2 gap-x-5 gap-y-5">
        <Field id="field-mobile" label="Mobile number" required error={errors.mobile}>
          <PhoneInput
            id="field-mobile"
            error={errors.mobile}
            prefix="+91"
            value={form.mobile}
            onChange={(event) => setField('mobile', formatIndianMobileInput(event.target.value))}
            onBlur={ctx.onMobileBlur}
            placeholder="98765 43210"
            maxLength={20}
          />
          {ctx.mobileCheck.pending && (
            <p role="status" className="text-[12px] text-ink-faint">
              Checking existing patient records…
            </p>
          )}
          {!ctx.mobileCheck.pending && ctx.mobileCheck.message && (
            <p
              role="status"
              className={`flex items-start gap-1.5 text-[12px] font-medium leading-snug ${ctx.mobileCheck.warn ? 'text-signal-strong' : 'text-ink-soft'}`}
            >
              {ctx.mobileCheck.warn && (
                <AlertCircle size={13} aria-hidden="true" className="mt-0.5 shrink-0" />
              )}
              {ctx.mobileCheck.message}
            </p>
          )}
        </Field>
        <Field id="field-emergencyName" label="Emergency contact name" error={errors.emergencyName}>
          <TextInput
            id="field-emergencyName"
            error={errors.emergencyName}
            value={form.emergencyName}
            onChange={(event) => setField('emergencyName', event.target.value)}
            placeholder="Contact name"
            autoComplete="off"
          />
        </Field>
        <Field
          id="field-emergencyNumber"
          label="Emergency contact number"
          error={errors.emergencyNumber}
        >
          <PhoneInput
            id="field-emergencyNumber"
            error={errors.emergencyNumber}
            value={form.emergencyNumber}
            onChange={(event) => setField('emergencyNumber', event.target.value)}
            placeholder="Phone number"
            maxLength={16}
          />
        </Field>
        <Field id="field-relationship" label="Relationship" error={errors.relationship}>
          <SelectInput
            id="field-relationship"
            error={errors.relationship}
            placeholder="Select relationship"
            options={RELATIONSHIP_OPTIONS}
            value={form.relationship}
            onChange={(event) => setField('relationship', event.target.value)}
          />
        </Field>
      </div>
    );
  }
  if (stepId === 'address') {
    return (
      <div className="grid grid-cols-2 gap-x-5 gap-y-5">
        <Field id="field-address1" label="Address line 1" className="col-span-2">
          <TextInput
            id="field-address1"
            value={form.address1}
            onChange={(event) => setField('address1', event.target.value)}
            placeholder="House / flat number, street"
            autoComplete="address-line1"
          />
        </Field>
        <Field id="field-address2" label="Address line 2" className="col-span-2">
          <TextInput
            id="field-address2"
            value={form.address2}
            onChange={(event) => setField('address2', event.target.value)}
            placeholder="Landmark, area, apartment (optional)"
            autoComplete="address-line2"
          />
        </Field>
        <Field id="field-city" label="City">
          <TextInput
            id="field-city"
            value={form.city}
            onChange={(event) => setField('city', event.target.value)}
            placeholder="Pune"
            autoComplete="address-level2"
          />
        </Field>
        <Field id="field-state" label="State">
          <SelectInput
            id="field-state"
            placeholder="Select state"
            options={STATE_OPTIONS}
            value={form.state}
            onChange={(event) => setField('state', event.target.value)}
          />
        </Field>
        <Field id="field-pin" label="PIN code" error={errors.pin}>
          <TextInput
            id="field-pin"
            error={errors.pin}
            inputMode="numeric"
            maxLength={6}
            value={form.pin}
            onChange={(event) => setField('pin', event.target.value.replace(/\D/g, '').slice(0, 6))}
            placeholder="411001"
            autoComplete="postal-code"
          />
        </Field>
        <Field id="field-country" label="Country" error={errors.country}>
          <SelectInput
            id="field-country"
            error={errors.country}
            placeholder="Select country"
            options={COUNTRY_OPTIONS}
            value={form.country}
            onChange={(event) => setField('country', event.target.value)}
          />
        </Field>
      </div>
    );
  }
  if (stepId === 'identity-proof') {
    return (
      <div className="grid grid-cols-2 gap-x-5 gap-y-5">
        <Field id="field-idType" label="ID proof type" error={errors.idType}>
          <SelectInput
            id="field-idType"
            error={errors.idType}
            placeholder="Select ID proof type"
            options={ID_TYPE_OPTIONS}
            value={form.idType}
            onChange={(event) => setField('idType', event.target.value)}
          />
        </Field>
        <Field
          id="field-idNumber"
          label="ID number"
          error={errors.idNumber}
          hint={
            form.idType
              ? ID_PROOF_HINTS[form.idType]
              : 'Pick an ID type to see the expected number format.'
          }
        >
          <TextInput
            id="field-idNumber"
            error={errors.idNumber}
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
        <p className="col-span-2 flex items-start gap-2 text-[12px] leading-relaxed text-ink-faint">
          <ShieldCheck size={14} aria-hidden="true" className="mt-0.5 shrink-0 text-brand" />
          Documents are sensitive and should only be accessed by authorised staff. You can skip this
          step and add ID proof during a later visit.
        </p>
      </div>
    );
  }
  const fullName = [form.firstName, form.middleName, form.lastName]
    .map((part) => part.trim())
    .filter(Boolean)
    .join(' ');
  return (
    <div className="grid gap-6">
      <div className="flex items-start gap-3 rounded-xl border border-brand-line bg-brand-wash px-4 py-3.5">
        <ShieldCheck size={17} aria-hidden="true" className="mt-0.5 shrink-0 text-brand" />
        <p className="text-[13px] leading-relaxed text-ink-soft">
          <span className="font-semibold text-ink">Almost done.</span> Check every section below.
          Use Edit to jump back to any step — nothing has been saved yet.
        </p>
      </div>

      <SummaryBlock title="Personal details" onEdit={() => ctx.onEditStep('identity')}>
        <ReviewPairs
          items={[
            ['Full name', fullName],
            ['Date of birth', form.dob ? formatDateValue(form.dob) : '\u2014'],
            ['Age', ageLabel],
            ['Gender', GENDER_OPTIONS.find((option) => option.value === form.gender || option.label === form.gender)?.label || '\u2014'],
            ['Blood group', BLOOD_GROUP_OPTIONS.find((option) => option.value === form.bloodGroup)?.label || '\u2014'],
            ['Marital status', form.maritalStatus],
          ]}
        />
      </SummaryBlock>

      <SummaryBlock title="Contact & emergency" onEdit={() => ctx.onEditStep('contact')}>
        <ReviewPairs
          items={[
            ['Mobile number', form.mobile ? `+91 ${form.mobile}` : '\u2014'],
            ['Emergency contact', form.emergencyName],
            ['Emergency number', form.emergencyNumber],
            ['Relationship', form.relationship],
          ]}
        />
      </SummaryBlock>

      <SummaryBlock title="Address" onEdit={() => ctx.onEditStep('address')}>
        <ReviewPairs
          items={[
            ['Address line 1', form.address1],
            ['Address line 2', form.address2],
            ['City', form.city],
            ['State', form.state],
            ['PIN code', form.pin],
            ['Country', form.country],
          ]}
        />
      </SummaryBlock>

      <SummaryBlock title="ID proof" onEdit={() => ctx.onEditStep('identity-proof')}>
        <ReviewPairs
          items={[
            ['ID proof type', form.idType],
            ['ID number', form.idNumber],
            ['Documents', documents.length > 0 ? `${documents.length} attached` : 'None attached'],
          ]}
        />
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

      <div className="grid gap-2">
        <label
          className={`flex cursor-pointer items-start gap-3 rounded-xl border px-4 py-3.5 transition-colors ${errors.consent ? 'border-signal bg-signal-tint' : 'border-brand-line bg-brand-wash'}`}
        >
          <input
            type="checkbox"
            className="accent-brand mt-0.5 size-[18px] shrink-0 cursor-pointer"
            checked={form.consent === 'on'}
            onChange={(event) => setField('consent', event.target.checked ? 'on' : '')}
          />
          <span className="text-[13.5px] leading-relaxed text-ink">
            I confirm the patient has provided consent to register their information with the
            clinic. <span className="text-signal">*</span>
          </span>
        </label>
        {errors.consent && (
          <p role="alert" className="text-[12px] font-medium text-signal-strong">
            {errors.consent}
          </p>
        )}
      </div>
    </div>
  );
}
