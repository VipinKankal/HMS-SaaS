import toast from 'react-hot-toast';
import { useForm } from 'react-hook-form';
import { useBlocker } from 'react-router-dom';
import { useRef, useState, useEffect } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';

import {
  stepFields,
  defaultValues,
  validateDraft,
  branchRequestSchema,
} from '../schemas/branchRequestSchema';
import { unwrapOwnerResponse } from '../services/ownerPortalClient';

const number = (value) => value === '' ? 0 : Number(value);
const facilities = (values) => Object.entries(values).filter(([key, value]) => value && ['opd', 'ipd', 'emergency', 'laboratory', 'radiology', 'operationTheatre'].includes(key)).map(([key]) => key.toUpperCase());

export function useBranchRequest({ api, context }) {
  const [record, setRecord] = useState(() => ({ id: null, status: 'DRAFT', step: 0, values: { ...defaultValues }, updatedAt: null }));
  const [step, setStep] = useState(0);
  const [completed, setCompleted] = useState(0);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const saving = useRef(false);
  const form = useForm({
    defaultValues: record?.values || defaultValues,
    resolver: zodResolver(branchRequestSchema),
    mode: 'onBlur',
    shouldUnregister: false,
  });
  const dirty = record?.status === 'DRAFT' && (form.formState.isDirty || step !== record.step);
  const blocker = useBlocker(
    ({ currentLocation, nextLocation }) =>
      !!dirty && currentLocation.pathname !== nextLocation.pathname
  );
  useEffect(() => {
    if (!dirty) return undefined;
    const prevent = (event) => {
      event.preventDefault();
      event.returnValue = '';
    };
    window.addEventListener('beforeunload', prevent);
    return () => window.removeEventListener('beforeunload', prevent);
  }, [dirty]);
  const showIssues = (result) => {
    form.clearErrors();
    for (const issue of result.error.issues)
      form.setError(issue.path[0], { type: 'validation', message: issue.message });
  };
  const save = () => {
    const result = validateDraft(form.getValues());
    if (!result.success) {
      showIssues(result);
      setStep(stepFields.findIndex((keys) => keys.includes(result.error.issues[0].path[0])));
      toast.error('Correct the highlighted fields before saving.');
      return false;
    }
    const next = { ...record, step, values: form.getValues(), updatedAt: new Date().toISOString() };
    setRecord(next);
    setError('');
    toast.success('Draft saved for this session. Submit to create the server record.');
    return true;
  };
  const next = async () => {
    if (await form.trigger(stepFields[step], { shouldFocus: true })) {
      setCompleted(Math.max(completed, step + 1));
      setStep(Math.min(step + 1, 2));
    }
  };
  const review = async () => {
    if (await form.trigger()) return true;
    const parsed = branchRequestSchema.safeParse(form.getValues());
    if (!parsed.success)
      setStep(
        Math.max(
          0,
          stepFields.findIndex((keys) => keys.includes(parsed.error.issues[0].path[0]))
        )
      );
    toast.error('Please correct the highlighted fields.');
    return false;
  };
  const submit = async () => {
    if (saving.current || record?.status !== 'DRAFT') return false;
    saving.current = true;
    setBusy(true);
    try {
      const values = branchRequestSchema.parse(form.getValues());
      const response = await api.post('/api/v1/owner/onboarding', {
        organizationId: context.organizationId,
        branchName: values.branchName,
        branchType: values.branchType,
        phone: values.contactNumber,
        email: values.branchEmail || null,
        addressLine1: values.fullAddress,
        city: values.city,
        state: values.state,
        postalCode: values.pinCode,
        setupType: values.branchCategory,
        expectedDoctors: number(values.expectedDoctors),
        expectedStaff: number(values.expectedStaff),
        bedCapacity: 0,
        monthlyVisitsEstimate: number(values.expectedMonthlyVisits),
        systemUsersEstimate: number(values.expectedStaff),
        admitsPatients: values.ipd,
        facilities: facilities(values),
        planId: values.preferredPlan,
      });
      const created = unwrapOwnerResponse(response);
      setRecord({ id: created.id, status: created.status, step: 2, values, updatedAt: created.updatedAt || new Date().toISOString() });
      setStep(2);
      setError('');
      toast.success('Branch request submitted for Super Admin review.');
      return true;
    } catch (failure) {
      setError(failure.message);
      return false;
    } finally {
      saving.current = false;
      setBusy(false);
    }
  };
  const reset = () => {
    const draft = { id: null, status: 'DRAFT', step: 0, values: { ...defaultValues }, updatedAt: null };
    setRecord(draft);
    form.reset(draft.values);
    setStep(0);
    setCompleted(0);
    setError('');
  };
  return {
    form,
    record,
    step,
    setStep,
    completed,
    error,
    busy,
    blocker,
    save,
    next,
    review,
    submit,
    reset,
    context,
  };
}
