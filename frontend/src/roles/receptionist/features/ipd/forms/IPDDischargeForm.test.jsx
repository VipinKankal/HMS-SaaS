import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { IPDDischargeForm } from './IPDDischargeForm';
import {
  fetchBed,
  fetchPatient,
  searchPatients,
  createDischarge,
  fetchAdmissions,
  finalizeDischarge,
  fetchDischargeWorkflow,
  fetchActiveBedAssignment,
} from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  searchPatients: vi.fn(),
  fetchPatient: vi.fn(),
  createDischarge: vi.fn(),
  fetchAdmissions: vi.fn(),
  fetchActiveBedAssignment: vi.fn(),
  fetchBed: vi.fn(),
  finalizeDischarge: vi.fn(),
  fetchDischargeWorkflow: vi.fn(),
}));

const patient = { id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-001' };
const admission = { id: 'admission-1', patientId: patient.id, admissionNumber: 'ADM-001', admittedAt: '2026-12-01T10:00:00Z', status: 'ADMITTED' };
const bed = { id: 'bed-1', wardName: 'North Ward', roomNumber: '101', bedNumber: '101-A' };
const assignment = { id: 'assignment-1', admissionId: admission.id, bedId: bed.id };
const draft = {
  id: 'discharge-1',
  dischargeNumber: 'DIS-001',
  status: 'DRAFT',
  dischargeType: 'NORMAL',
  dischargeReason: 'Routine discharge',
  handoverReceivedBy: 'Asha Verma',
  handoverRelationship: 'SELF',
  handoverContactNumber: '+919876543210',
  effectiveDischargeAt: '2026-12-02T10:00:00Z',
};
const finalized = { ...draft, status: 'FINALIZED' };
const pendingWorkflow = {
  discharge: draft,
  medicalClearance: {
    status: 'PENDING',
    doctorName: 'Dr. Kavita Rao',
    decidedAt: '2026-12-16T10:24:00Z',
    authorizationType: 'TREATING_DOCTOR',
  },
  billingClearance: {
    status: 'BILLING_PENDING',
    totalIpdBill: 1000,
    totalPaid: 400,
    outstandingAmount: 600,
    paymentStatus: 'VERIFIED',
    settlementStatus: 'PENDING',
    reason: 'An outstanding balance remains.',
  },
  settlementStatus: 'PENDING',
  settlementComplete: false,
  finalizationEligible: false,
  blockers: ['IPD_MEDICAL_CLEARANCE_REQUIRED', 'IPD_BILLING_SETTLEMENT_REQUIRED'],
};
const clearedWorkflow = {
  ...pendingWorkflow,
  medicalClearance: { status: 'APPROVED' },
  billingClearance: {
    status: 'BILLING_CLEARED',
    totalIpdBill: 1000,
    totalPaid: 1000,
    outstandingAmount: 0,
    paymentStatus: 'VERIFIED',
    settlementStatus: 'SETTLED',
  },
  settlementStatus: 'SETTLED',
  settlementComplete: true,
  finalizationEligible: true,
  blockers: [],
};

function renderDischarge(props = {}) {
  return render(<IPDDischargeForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} {...props} />);
}

async function selectActiveAdmission() {
  fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Asha' } });
  fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-001/ }));
  await waitFor(() => expect(screen.getByLabelText('Patient Name (Auto-filled)').value).toBe('Asha Verma'));
  expect(screen.getByLabelText('Active admission (Auto-filled)').value).toBe(admission.admissionNumber);
  expect(screen.queryByRole('combobox', { name: 'Active admission' })).toBeNull();
  expect(await screen.findByText('North Ward')).toBeTruthy();
  expect(screen.getByText('101')).toBeTruthy();
  expect(screen.getByText('101-A')).toBeTruthy();
}

function fillRequiredDischargeAndHandoverDetails({ includeReason = true } = {}) {
  fireEvent.change(screen.getByLabelText(/Discharge date/), { target: { value: '2026-12-16' } });
  fireEvent.change(screen.getByLabelText(/Discharge time/), { target: { value: '10:24' } });
  fireEvent.change(screen.getByLabelText(/Discharge type/), { target: { value: 'NORMAL' } });
  if (includeReason) {
    fireEvent.change(screen.getByLabelText(/Discharge reason/), { target: { value: 'Routine discharge' } });
  }
  fireEvent.change(screen.getByLabelText(/Received by/), { target: { value: 'Asha Verma' } });
  fireEvent.change(screen.getByLabelText(/Relationship/), { target: { value: 'SELF' } });
  fireEvent.change(screen.getByLabelText(/Contact number/), { target: { value: '+919876543210' } });
}

afterEach(cleanup);

describe('IPDDischargeForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    searchPatients.mockResolvedValue([patient]);
    fetchPatient.mockResolvedValue(patient);
    fetchAdmissions.mockResolvedValue([admission]);
    fetchActiveBedAssignment.mockResolvedValue(assignment);
    fetchBed.mockResolvedValue(bed);
    createDischarge.mockResolvedValue(draft);
    finalizeDischarge.mockResolvedValue(finalized);
    fetchDischargeWorkflow.mockRejectedValue(new Error('Discharge not found.'));
  });

  it('creates a draft without finalizing or refreshing the active admission and bed', async () => {
    fetchDischargeWorkflow
      .mockRejectedValueOnce(new Error('Discharge not found.'))
      .mockResolvedValueOnce(pendingWorkflow);
    const onSubmit = vi.fn();
    const onRefresh = vi.fn();
    const onToast = vi.fn();
    renderDischarge({ onRefresh, onSubmit, onToast });
    expect(screen.getByLabelText(/Discharge date/).required).toBe(true);
    expect(screen.getByLabelText(/Discharge time/).required).toBe(true);
    expect(screen.getByLabelText(/Discharge type/).required).toBe(true);
    expect(screen.getByLabelText(/Discharge reason/).required).toBe(true);
    expect(screen.getByLabelText(/Received by/).required).toBe(true);
    expect(screen.getByLabelText(/Relationship/).required).toBe(true);
    expect(screen.getByLabelText(/Contact number/).required).toBe(true);
    const handoverCard = screen.getByRole('region', { name: 'Handover information' });
    expect(within(handoverCard).getByText('IDENTITY UNAVAILABLE')).toBeTruthy();
    expect(screen.getByText('Medical clearance not loaded')).toBeTruthy();
    const financialCard = screen.getByRole('region', { name: 'Financial verification' });
    expect(within(financialCard).getByText('OUTSTANDING AMOUNT').parentElement.textContent).toContain('—');
    expect(within(financialCard).getByText('Discount').parentElement.textContent).toContain('—');
    for (const label of [
      'Diagnosis summary',
      'Treatment summary',
      'Discharge condition',
      'Instructions',
      'Follow-up instructions',
    ]) {
      expect(screen.queryByLabelText(label)).toBeNull();
    }
    await selectActiveAdmission();
    fillRequiredDischargeAndHandoverDetails();
    const effectiveAt = new Date('2026-12-16T10:24').toISOString();
    fireEvent.click(screen.getByRole('button', { name: 'Create discharge draft' }));

    await waitFor(() => expect(createDischarge).toHaveBeenCalledWith(admission.id, expect.objectContaining({
      dischargeType: 'NORMAL',
      dischargeReason: 'Routine discharge',
      handoverReceivedBy: 'Asha Verma',
      handoverRelationship: 'SELF',
      handoverContactNumber: '+919876543210',
      effectiveDischargeAt: effectiveAt,
    })));
    expect(await screen.findByText('Medical clearance pending')).toBeTruthy();
    expect(screen.getAllByText('Dr. Kavita Rao')).toHaveLength(2);
    expect(screen.getByText('ATTENDING DOCTOR')).toBeTruthy();
    expect(screen.getByText('CLEARANCE BY')).toBeTruthy();
    const recordedAt = new Date(pendingWorkflow.medicalClearance.decidedAt);
    const recordedDate = recordedAt.toLocaleDateString('en-GB', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });
    const recordedTime = recordedAt.toLocaleTimeString('en-US', {
      hour: '2-digit',
      minute: '2-digit',
      hour12: true,
    });
    expect(screen.getByText(`${recordedDate} · ${recordedTime}`)).toBeTruthy();
    expect(finalizeDischarge).not.toHaveBeenCalled();
    expect(onRefresh).not.toHaveBeenCalled();
    expect(onSubmit).not.toHaveBeenCalled();
    expect(onToast).toHaveBeenCalledWith(expect.stringContaining('draft'));
    expect(within(financialCard).getByText('Partially paid')).toBeTruthy();
    expect(within(financialCard).getByText('Total charges').parentElement.textContent).toContain('₹1,000');
    expect(within(financialCard).getByText('Payments received').parentElement.textContent).toContain('₹400');
    expect(within(financialCard).getByText('OUTSTANDING AMOUNT').parentElement.textContent).toContain('₹600');
    expect(screen.queryByRole('button', { name: 'Complete Discharge' })).toBeNull();
  });

  it('rejects a draft if the admission stopped being active before confirmation', async () => {
    let admittedQueries = 0;
    fetchAdmissions.mockImplementation(({ status }) => {
      if (status === 'ADMITTED') {
        admittedQueries += 1;
        return Promise.resolve(admittedQueries === 1 ? [admission] : []);
      }
      return Promise.resolve([]);
    });

    renderDischarge();
    await selectActiveAdmission();
    fillRequiredDischargeAndHandoverDetails();
    fireEvent.click(await screen.findByRole('button', { name: 'Create discharge draft' }));

    expect((await screen.findByRole('alert')).textContent).toMatch(/no longer active/i);
    expect(createDischarge).not.toHaveBeenCalled();
  });

  it('requires discharge reason before creating a draft', async () => {
    renderDischarge();
    await selectActiveAdmission();
    fillRequiredDischargeAndHandoverDetails({ includeReason: false });
    fireEvent.submit(screen.getByRole('region', { name: 'Discharge details' }).closest('form'));

    expect((await screen.findByRole('alert')).textContent).toContain(
      'Complete all required discharge and handover details before creating a draft.',
    );
    expect(createDischarge).not.toHaveBeenCalled();
  });

  it('asks which admission to discharge when a patient has multiple active admissions', async () => {
    const secondAdmission = { ...admission, id: 'admission-2', admissionNumber: 'ADM-002' };
    fetchAdmissions.mockResolvedValue([admission, secondAdmission]);
    renderDischarge();

    fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-001/ }));

    const admissionSelect = await screen.findByRole('combobox', { name: 'Active admission' });
    expect(admissionSelect.value).toBe('');
    fireEvent.change(admissionSelect, { target: { value: secondAdmission.id } });
    expect(admissionSelect.value).toBe(secondAdmission.id);
  });

  it('prevents duplicate draft submissions', async () => {
    let finishDraft;
    createDischarge.mockImplementation(() => new Promise((resolve) => { finishDraft = resolve; }));
    fetchDischargeWorkflow
      .mockRejectedValueOnce(new Error('Discharge not found.'))
      .mockResolvedValueOnce(pendingWorkflow);
    renderDischarge();
    await selectActiveAdmission();
    fillRequiredDischargeAndHandoverDetails();
    const createButton = await screen.findByRole('button', { name: 'Create discharge draft' });
    fireEvent.click(createButton);
    fireEvent.click(createButton);
    await waitFor(() => expect(createDischarge).toHaveBeenCalledTimes(1));
    finishDraft(draft);
    expect(await screen.findByText('Medical clearance pending')).toBeTruthy();
    expect(finalizeDischarge).not.toHaveBeenCalled();
  });

  it('shows rejected clearance reasons and keeps finalization disabled', async () => {
    fetchDischargeWorkflow.mockResolvedValue({
      ...pendingWorkflow,
      medicalClearance: { status: 'REJECTED', reason: 'Clinical review required' },
    });
    renderDischarge();
    await selectActiveAdmission();

    expect(await screen.findByText('Medical clearance requires review')).toBeTruthy();
    expect(screen.getByText('Clinical review required')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Complete Discharge' })).toBeNull();
    expect(screen.queryByRole('button', { name: /approve.*clearance/i })).toBeNull();
  });

  it('shows backend errors and preserves the active draft for retry', async () => {
    createDischarge.mockRejectedValueOnce(new Error('Discharge draft validation failed.'));
    renderDischarge();
    await selectActiveAdmission();
    fillRequiredDischargeAndHandoverDetails();
    fireEvent.click(await screen.findByRole('button', { name: 'Create discharge draft' }));

    expect((await screen.findByRole('alert')).textContent).toMatch(/draft validation failed/i);
    expect(finalizeDischarge).not.toHaveBeenCalled();
  });

  it('finalizes only when the backend marks the workflow eligible and refreshes on success', async () => {
    fetchDischargeWorkflow.mockResolvedValue(clearedWorkflow);
    const onSubmit = vi.fn();
    const onRefresh = vi.fn();
    renderDischarge({ onRefresh, onSubmit });
    await selectActiveAdmission();
    expect(await screen.findByText('Cleared')).toBeTruthy();
    expect(screen.getByText('Medical clearance recorded')).toBeTruthy();
    const finalizeButton = await screen.findByRole('button', { name: 'Complete Discharge' });
    fireEvent.click(finalizeButton);

    await waitFor(() => expect(finalizeDischarge).toHaveBeenCalledWith(draft.id));
    expect(onRefresh).toHaveBeenCalledTimes(1);
    expect(onSubmit).toHaveBeenCalledWith(finalized);
  });

  it('does not trust a cleared billing status when backend eligibility is false', async () => {
    fetchDischargeWorkflow.mockResolvedValue({
      ...clearedWorkflow,
      finalizationEligible: false,
      blockers: ['IPD_MEDICAL_CLEARANCE_REQUIRED'],
    });
    renderDischarge();
    await selectActiveAdmission();

    expect(await screen.findByText('Paid')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Complete Discharge' })).toBeNull();
    expect(finalizeDischarge).not.toHaveBeenCalled();
  });

  it('opens the billing workspace from either financial verification link', () => {
    const onOpenBilling = vi.fn();
    renderDischarge({ onOpenBilling });
    fireEvent.click(screen.getByRole('button', { name: 'View full bill' }));
    fireEvent.click(screen.getByRole('button', { name: 'Payment history' }));
    expect(onOpenBilling).toHaveBeenCalledTimes(2);
  });
});
