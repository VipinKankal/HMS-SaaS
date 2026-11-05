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
import {
  saveBranchDraft,
  demoOwnerContext,
  resetBranchDraft,
  readBranchRequests,
  submitBranchRequest,
} from '../services/branchRequestService';

export function useBranchRequest(context = demoOwnerContext) {
  const [initial] = useState(() => {
    try {
      return { data: readBranchRequests(context) };
    } catch (error) {
      return { error: error.message };
    }
  });
  const [record, setRecord] = useState(initial.data?.draft);
  const [step, setStep] = useState(initial.data?.draft.step || 0);
  const [completed, setCompleted] = useState(initial.data?.draft.step || 0);
  const [error, setError] = useState(initial.error || '');
  const [busy, setBusy] = useState(false);
  const saving = useRef(false);
  const form = useForm({
    defaultValues: record?.values || defaultValues,
    resolver: zodResolver(branchRequestSchema),
    mode: 'onBlur',
    shouldUnregister: false,
  });
  const dirty = record?.status === 'Draft' && (form.formState.isDirty || step !== record.step);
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
    try {
      const data = saveBranchDraft(context, { ...record, step, values: form.getValues() });
      setRecord(data.draft);
      form.reset(data.draft.values);
      setError('');
      toast.success('Branch request draft saved successfully');
      return true;
    } catch (failure) {
      setError(failure.message);
      return false;
    }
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
    if (saving.current || record?.status === 'Submitted') return false;
    saving.current = true;
    setBusy(true);
    try {
      const data = submitBranchRequest(context, { ...record, values: form.getValues() });
      setRecord(data.draft);
      form.reset(data.draft.values);
      setStep(2);
      setError('');
      toast.success('Demo branch request submitted locally.');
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
    try {
      const data = resetBranchDraft(context);
      setRecord(data.draft);
      form.reset(data.draft.values);
      setStep(0);
      setCompleted(0);
      setError('');
    } catch (failure) {
      setError(failure.message);
    }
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
