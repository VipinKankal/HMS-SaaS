import { Controller, useController, useFormContext } from 'react-hook-form';
import { Users, MapPin, Building2, Stethoscope, CheckCircle2 } from 'lucide-react';

import {
  Box,
  Card,
  Radio,
  Stack,
  MenuItem,
  FormLabel,
  TextField,
  RadioGroup,
  Typography,
  FormControl,
  ToggleButton,
  FormHelperText,
  ToggleButtonGroup,
} from '@mui/material';

import {
  states,
  branchTypes,
  capacityFields,
  facilityFields,
  branchCategories,
} from '../../schemas/branchRequestSchema';

function Field({ name, label, required = false, options, wide = false, ...props }) {
  const { control } = useFormContext();
  const { field, fieldState } = useController({ name, control });
  const { ref, ...inputField } = field;
  return (
    <TextField
      {...inputField}
      inputRef={ref}
      label={label}
      required={required}
      fullWidth
      select={!!options}
      error={!!fieldState.error}
      helperText={fieldState.error?.message}
      className={wide ? 'branch-request-full' : ''}
      slotProps={{ inputLabel: { shrink: true } }}
      {...props}
    >
      {options?.map((option) => (
        <MenuItem key={option} value={option}>
          {option}
        </MenuItem>
      ))}
    </TextField>
  );
}
function Section({ number, title, description, icon: Icon, children }) {
  return (
    <Card component="section" className="branch-request-section">
      <Stack direction="row" alignItems="center" gap={2}>
        <Box
          className="branch-request-section-icon"
          sx={{ bgcolor: 'primary.lighter', color: 'primary.dark' }}
        >
          <Icon size={22} />
        </Box>
        <Box>
          <Typography variant="overline" color="text.secondary">
            Section {number}
          </Typography>
          <Typography variant="h6">{title}</Typography>
        </Box>
      </Stack>
      <Typography variant="body2" color="text.secondary">
        {description}
      </Typography>
      <Box className="branch-request-grid">{children}</Box>
    </Card>
  );
}
export function BranchInformationSections() {
  return (
    <>
      <Section
        number="01"
        title="Branch Information"
        description="Enter the identity and primary contact details for your new branch."
        icon={Building2}
      >
        <Field
          name="branchName"
          label="Branch Name"
          placeholder="Enter branch name"
          required
          wide
          slotProps={{ htmlInput: { maxLength: 200 }, inputLabel: { shrink: true } }}
        />
        <Field name="branchType" label="Branch Type" required options={branchTypes} />
        <Field name="branchCategory" label="Branch Category" required options={branchCategories} />
        <Field
          name="branchEmail"
          label="Branch Email"
          type="email"
          placeholder="branch@example.com"
        />
        <Field
          name="contactNumber"
          label="Contact Number"
          type="tel"
          placeholder="+91 98765 43210"
          required
        />
      </Section>
      <Section
        number="02"
        title="Branch Address"
        description="Provide the complete location of the proposed branch."
        icon={MapPin}
      >
        <Field
          name="fullAddress"
          label="Full Address"
          placeholder="Building, street, area, landmark"
          required
          multiline
          minRows={3}
          wide
        />
        <Field name="city" label="City" placeholder="Enter city" required />
        <Field name="state" label="State" options={states} required />
        <Field
          name="pinCode"
          label="PIN Code"
          placeholder="6-digit PIN"
          required
          slotProps={{
            htmlInput: { inputMode: 'numeric', maxLength: 6 },
            inputLabel: { shrink: true },
          }}
        />
      </Section>
    </>
  );
}
export function CapacityFacilitySections() {
  const { control } = useFormContext();
  return (
    <>
      <Section
        number="03"
        title="Capacity & Workforce"
        description="Optional estimates help the review team understand your branch requirements."
        icon={Users}
      >
        {Object.entries(capacityFields).map(([name, label]) => (
          <Field
            key={name}
            name={name}
            label={label}
            type="number"
            placeholder="Not specified"
            slotProps={{
              htmlInput: { min: 0, step: 1, max: 2147483647 },
              inputLabel: { shrink: true },
            }}
          />
        ))}
      </Section>
      <Section
        number="04"
        title="Clinical Facilities"
        description="Select the facilities planned for this branch."
        icon={Stethoscope}
      >
        {Object.entries(facilityFields).map(([name, label]) => (
          <Controller
            key={name}
            name={name}
            control={control}
            render={({ field }) => (
              <Box className="branch-request-facility">
                <Typography variant="subtitle2" id={`facility-${name}`}>
                  {label}
                </Typography>
                <ToggleButtonGroup
                  exclusive
                  size="small"
                  value={field.value}
                  aria-labelledby={`facility-${name}`}
                  onChange={(_, value) => {
                    if (value !== null) field.onChange(value);
                  }}
                  onBlur={field.onBlur}
                >
                  <ToggleButton value aria-label={`${label} Yes`}>
                    Yes
                  </ToggleButton>
                  <ToggleButton value={false} aria-label={`${label} No`}>
                    No
                  </ToggleButton>
                </ToggleButtonGroup>
              </Box>
            )}
          />
        ))}
      </Section>
    </>
  );
}
export function SubscriptionPlanSection({ plans = [] }) {
  const { control } = useFormContext();
  return (
    <Card component="section" className="branch-request-section">
      <Typography variant="h6">Select Subscription Plan</Typography>
      <Typography color="text.secondary">
        Choose your preferred plan for SUPER_ADMIN review
      </Typography>
      <Controller
        name="preferredPlan"
        control={control}
        render={({ field, fieldState }) => (
          <FormControl error={!!fieldState.error}>
            <FormLabel id="preferred-plan-label" required>
              Preferred Subscription Plan
            </FormLabel>
            <RadioGroup
              {...field}
              aria-labelledby="preferred-plan-label"
              className="branch-request-plans"
            >
              {plans.map((plan) => (
                <Box
                  component="label"
                  className={`branch-request-plan ${field.value === plan.id ? 'is-selected' : ''}`}
                  key={plan.id}
                  sx={{
                    borderColor: field.value === plan.id ? 'primary.main' : 'divider',
                    bgcolor: field.value === plan.id ? 'primary.lighter' : 'background.paper',
                  }}
                >
                  <Stack direction="row" justifyContent="space-between" alignItems="center">
                    <Typography variant="h6">{plan.name}</Typography>
                    <Radio
                      value={plan.id}
                      checkedIcon={<CheckCircle2 size={22} />}
                      slotProps={{ input: { 'aria-label': plan.name } }}
                    />
                  </Stack>
                  <Typography variant="body2" color="text.secondary">
                    {plan.description}
                  </Typography>
                  <Typography variant="subtitle2">{plan.currencyCode || 'INR'} {plan.price ?? 'Pricing on request'} · {plan.billingCycle || 'Subscription'}</Typography>
                  <Typography variant="caption" color="text.secondary">
                    {(plan.modules || []).join(', ') || 'Plan entitlements are managed by the platform.'}
                  </Typography>
                </Box>
              ))}
            </RadioGroup>
            {!plans.length && <FormHelperText>There are no active plans available for this organization.</FormHelperText>}
            {fieldState.error && <FormHelperText>{fieldState.error.message}</FormHelperText>}
          </FormControl>
        )}
      />
      <Typography variant="body2" color="text.secondary">
        This is an initial preference only. Selecting a plan does not approve, create or activate a
        subscription.
      </Typography>
    </Card>
  );
}
