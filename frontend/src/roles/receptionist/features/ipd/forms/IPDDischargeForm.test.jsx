import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { IPDDischargeForm } from './IPDDischargeForm';
import {
  fetchBed,
  searchPatients,
  createDischarge,
  fetchAdmissions,
  finalizeDischarge,
  fetchDischargeWorkflow,
  fetchActiveBedAssignment,
} from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  searchPatients: vi.fn(),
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
const draft = { id: 'discharge-1', dischargeNumber: 'DIS-001', status: 'DRAFT', effectiveDischargeAt: '2026-12-02T10:00:00Z' };
const finalized = { ...draft, status: 'FINALIZED' };
const pendingWorkflow = {
  discharge: draft,
  medicalClearance: { status: 'PENDING' },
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
  fireEvent.change(screen.getByLabelText('Patient name, UHID, or mobile'), { target: { value: 'Asha' } });
  fireEvent.click(screen.getByRole('button', { name: 'Search' }));
  fireEvent.click(await screen.findByRole('button', { name: 'Select' }));
  fireEvent.change(await screen.findByLabelText('Active admission'), { target: { value: admission.id } });
  await screen.findByText(/North Ward · Room 101 · Bed 101-A/);
}

afterEach(cleanup);

describe('IPDDischargeForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    searchPatients.mockResolvedValue([patient]);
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
    await selectActiveAdmission();
    fireEvent.click(screen.getByRole('button', { name: 'Review discharge' }));
    expect(await screen.findByRole('region', { name: 'Discharge review' })).toBeTruthy();
    const effectiveAt = new Date(screen.getByLabelText('Effective discharge time').value).toISOString();
    fireEvent.click(screen.getByRole('button', { name: 'Create discharge draft' }));

    await waitFor(() => expect(createDischarge).toHaveBeenCalledWith(admission.id, expect.objectContaining({
      dischargeType: null,
      diagnosisSummary: null,
      treatmentSummary: null,
      dischargeCondition: null,
      instructions: null,
      followUpInstructions: null,
      effectiveDischargeAt: effectiveAt,
    })));
    expect(await screen.findByText('Medical Clearance Status: PENDING')).toBeTruthy();
    expect(finalizeDischarge).not.toHaveBeenCalled();
    expect(onRefresh).not.toHaveBeenCalled();
    expect(onSubmit).not.toHaveBeenCalled();
    expect(onToast).toHaveBeenCalledWith(expect.stringContaining('draft'));
    expect(await screen.findByText('Billing Clearance Status: BILLING_PENDING · An outstanding balance remains.')).toBeTruthy();
    expect(await screen.findByText('Total IPD Bill: 1,000.00')).toBeTruthy();
    expect(await screen.findByText('Total Paid: 400.00')).toBeTruthy();
    expect(await screen.findByText('Outstanding Amount: 600.00')).toBeTruthy();
    expect(await screen.findByText('Payment Status: VERIFIED')).toBeTruthy();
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
    fireEvent.click(screen.getByRole('button', { name: 'Review discharge' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Create discharge draft' }));

    expect((await screen.findByRole('alert')).textContent).toMatch(/no longer active/i);
    expect(createDischarge).not.toHaveBeenCalled();
  });

  it('prevents duplicate draft submissions', async () => {
    let finishDraft;
    createDischarge.mockImplementation(() => new Promise((resolve) => { finishDraft = resolve; }));
    fetchDischargeWorkflow
      .mockRejectedValueOnce(new Error('Discharge not found.'))
      .mockResolvedValueOnce(pendingWorkflow);
    renderDischarge();
    await selectActiveAdmission();
    fireEvent.click(screen.getByRole('button', { name: 'Review discharge' }));
    const createButton = await screen.findByRole('button', { name: 'Create discharge draft' });
    fireEvent.click(createButton);
    fireEvent.click(createButton);
    await waitFor(() => expect(createDischarge).toHaveBeenCalledTimes(1));
    finishDraft(draft);
    expect(await screen.findByText('Medical Clearance Status: PENDING')).toBeTruthy();
    expect(finalizeDischarge).not.toHaveBeenCalled();
  });

  it('shows rejected clearance reasons and keeps finalization disabled', async () => {
    fetchDischargeWorkflow.mockResolvedValue({
      ...pendingWorkflow,
      medicalClearance: { status: 'REJECTED', reason: 'Clinical review required' },
    });
    renderDischarge();
    await selectActiveAdmission();

    expect(await screen.findByText('Medical Clearance Status: REJECTED · Clinical review required')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Complete Discharge' })).toBeNull();
    expect(screen.queryByRole('button', { name: /approve.*clearance/i })).toBeNull();
  });

  it('shows backend errors and preserves the active draft for retry', async () => {
    createDischarge.mockRejectedValueOnce(new Error('Discharge draft validation failed.'));
    renderDischarge();
    await selectActiveAdmission();
    fireEvent.click(screen.getByRole('button', { name: 'Review discharge' }));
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

    expect(await screen.findByText('Billing Clearance Status: BILLING_CLEARED')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Complete Discharge' })).toBeNull();
    expect(finalizeDischarge).not.toHaveBeenCalled();
  });
});
