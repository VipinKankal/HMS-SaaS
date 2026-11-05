import { toast } from 'react-hot-toast';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { useRef, useState, useEffect } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQueryClient } from '@tanstack/react-query';

import { Box, Card, Step, Alert, Stack, Button, Stepper, StepLabel } from '@mui/material';

import { demoUuid } from 'src/utils/demo-uuid';

import { requestError } from 'src/roles/hospital-admin/services/demoResponse';

import { useAdmin } from './AdminContext';
import { StaffFields } from './StaffFields';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { read, write, readAll } from '../services/adminService';
import { AdminPage, QueryState, DetailsSection } from './AdminPage';
import {
  roleFields,
  staffSchema,
  basicStaffSchema,
  commonStaffFields,
  buildStaffPayload,
} from '../schemas/staffSchema';

export function AddStaffWizard() {
  const { api, branch } = useAdmin();
  const navigate = useNavigate();
  const client = useQueryClient();
  const [step, setStep] = useState(0);
  const [error, setError] = useState('');
  const requestKey = useRef(demoUuid());
  const form = useForm({
    resolver: zodResolver(staffSchema),
    defaultValues: {
      roleCode: 'DOCTOR',
      fullName: '',
      email: '',
      phone: '',
      branchId: branch?.id || '',
      departmentId: '',
      gender: '',
      dateOfBirth: '',
      joiningDate: '',
      employmentType: 'FULL_TIME',
      qualification: '',
      designation: '',
      registrationNumber: '',
      medicalCouncil: '',
      registrationJurisdiction: '',
      specialization: '',
      experienceYears: '',
      assignedDesk: '',
      laboratorySection: '',
      imagingExpertise: '',
      consultationModes: '',
      shiftDefinitionId: '',
    },
  });
  useEffect(() => {
    form.setValue('branchId', branch?.id || '');
  }, [branch?.id, form]);
  const selectedRole = form.watch('roleCode');
  const previousRole = useRef(selectedRole);
  useEffect(() => {
    if (previousRole.current !== selectedRole) {
      for (const name of [
        'registrationNumber',
        'medicalCouncil',
        'registrationJurisdiction',
        'specialization',
        'experienceYears',
        'assignedDesk',
        'laboratorySection',
        'imagingExpertise',
        'consultationModes',
        'shiftDefinitionId',
        'certificate',
        'licenseExpiry',
        'deskDate',
        'financeWorkUnit',
        'appointmentDeskAssignment',
        'billingAssignment',
      ])
        form.setValue(name, '');
      previousRole.current = selectedRole;
    }
  }, [selectedRole, form]);
  const optionsQuery = useAdminQuery(
    ['onboard-options'],
    async (ctx) => {
      const [roles, departments, shifts] = await Promise.all([
        read(ctx.api, '/api/v1/staff/roles/options'),
        readAll(ctx.api, '/api/v1/departments', { branchId: ctx.branch.id, status: 'ACTIVE' }),
        read(ctx.api, '/api/v1/staff/shifts/definitions', { branchId: ctx.branch.id }),
      ]);
      return {
        role: roles
          .filter((row) => Object.keys(roleFields).includes(row.code))
          .map((row) => ({ value: row.code, label: row.name || row.code })),
        department: departments.map((row) => ({ value: row.id, label: row.name })),
        shift: shifts.map((row) => ({ value: row.id, label: row.name })),
        gender: ['FEMALE', 'MALE', 'OTHER', 'UNDISCLOSED'],
        employment: ['FULL_TIME', 'PART_TIME', 'CONTRACT', 'VISITING'],
        branchName: ctx.branch.name,
        deskAssignment: ['OPD Appointment Desk', 'Registration Desk', 'Emergency Reception'],
        billingAssignment: [
          'Outpatient Billing',
          'Inpatient Billing',
          'Accounts Receivable',
          'General Accounts',
        ],
        manager: [{ value: ctx.session.user.id, label: 'Priya Deshmukh - Hospital Administrator' }],
        workUnit: [
          'Main Building',
          'Outpatient Wing',
          'Diagnostics Block',
          'Front Office',
          'Finance Office',
        ],
      };
    },
    'USER_VIEW'
  );
  const next = async () => {
    form.clearErrors();
    if (step === 0) {
      const parsed = basicStaffSchema.safeParse(form.getValues());
      if (!parsed.success) {
        for (const issue of parsed.error.issues)
          form.setError(issue.path[0], { message: issue.message });
        return;
      }
    } else if (!(await form.trigger())) return;
    setStep((value) => value + 1);
  };
  const submit = async (values) => {
    try {
      setError('');
      const payload = buildStaffPayload(values, requestKey.current);
      const encode = (file) =>
        new Promise((resolve, reject) => {
          const reader = new FileReader();
          reader.onload = () => resolve(String(reader.result));
          reader.onerror = () => reject(new Error('Unable to read demo file.'));
          reader.readAsDataURL(file);
        });
      if (values.photo) payload.demoDetails.photo = await encode(values.photo);
      if (values.certificate)
        payload.demoDetails.certificate = {
          fileName: values.certificate.name,
          mimeType: values.certificate.type,
          contentBase64: (await encode(values.certificate)).split(',')[1],
        };
      const result = await write(api, 'post', '/api/v1/staff/onboarding', payload);
      if (!result?.staffId) throw new Error('The demo store did not return the new staff record.');
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
      await client.invalidateQueries({ queryKey: ['owner-doctor-pricing'] });
      toast.success('Demo staff and invitation created.');
      navigate(`/hospital-admin/staff/${result.staffId}`);
    } catch (failure) {
      setError(requestError(failure));
    }
  };
  return (
    <AdminPage
      title="Add Staff"
      permission="USER_CREATE"
      description="Create linked demo staff and invitation records."
    >
      <QueryState query={optionsQuery}>
        <Card className="admin-section">
          <Stepper activeStep={step}>
            {['Basic Information', 'Role-specific Details', 'Review & Invite'].map((label) => (
              <Step key={label}>
                <StepLabel>{label}</StepLabel>
              </Step>
            ))}
          </Stepper>
          {error && <Alert severity="error">{error}</Alert>}
          <Box
            component="form"
            onSubmit={(event) => {
              event.preventDefault();
              if (step < 2) next();
              else form.handleSubmit(submit)();
            }}
            noValidate
          >
            {step < 2 ? (
              <Box className="admin-form-grid">
                <StaffFields
                  fields={step === 0 ? commonStaffFields : roleFields[selectedRole]}
                  form={form}
                  options={optionsQuery.data || {}}
                />
              </Box>
            ) : (
              <>
                <DetailsSection
                  title="Review Staff Identity"
                  value={buildStaffPayload(form.getValues(), requestKey.current)}
                />
                <Alert severity="info">
                  An invitation does not activate the account, publish prices or bypass professional
                  verification. Selected files remain in the local demo store. No real email or
                  account is created.
                </Alert>
              </>
            )}
            <Stack direction="row" spacing={2} justifyContent="flex-end" sx={{ mt: 3 }}>
              <Button
                disabled={form.formState.isSubmitting}
                onClick={() => navigate('/hospital-admin/staff')}
              >
                Cancel
              </Button>
              {step > 0 && (
                <Button
                  disabled={form.formState.isSubmitting}
                  onClick={() => setStep((value) => value - 1)}
                >
                  Back
                </Button>
              )}
              <Button type="submit" variant="contained" disabled={form.formState.isSubmitting}>
                {form.formState.isSubmitting
                  ? 'Creating invitation...'
                  : step === 2
                    ? 'Create / Invite Staff'
                    : 'Continue'}
              </Button>
            </Stack>
          </Box>
        </Card>
      </QueryState>
    </AdminPage>
  );
}
