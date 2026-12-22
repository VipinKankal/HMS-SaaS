import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, within, cleanup, waitFor, fireEvent } from '@testing-library/react';

import { IPDDischargeForm } from './IPDDischargeForm';
import {
  fetchPatientBills,
  fetchPatientPayments,
  fetchPatientFinancialSummary,
  fetchPaymentMethods,
  recordPatientPayment,
} from '../../billing/services/billingApi';
import {
  fetchBed,
  fetchPatient,
  searchPatients,
  createDischarge,
  fetchAdmissions,
  finalizeDischarge,
  fetchDischargeWorkflow,
  fetchActiveBedAssignment,
  fetchAdmissionBillingLedger,
} from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  searchPatients: vi.fn(),
  fetchPatient: vi.fn(),
  createDischarge: vi.fn(),
  fetchAdmissions: vi.fn(),
  fetchAdmissionBillingLedger: vi.fn(),
  fetchActiveBedAssignment: vi.fn(),
  fetchBed: vi.fn(),
  finalizeDischarge: vi.fn(),
  fetchDischargeWorkflow: vi.fn(),
}));

vi.mock('../../billing/services/billingApi', () => ({
  fetchPatientBills: vi.fn(),
  fetchPatientPayments: vi.fn(),
  fetchPatientFinancialSummary: vi.fn(),
  fetchPaymentMethods: vi.fn(),
  recordPatientPayment: vi.fn(),
}));

const patient = { id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-001' };
const admission = {
  id: 'admission-1',
  patientId: patient.id,
  admissionNumber: 'ADM-001',
  admittedAt: '2026-12-01T10:00:00Z',
  status: 'ADMITTED',
  totalCharges: 1000,
  paidAmount: 400,
  outstandingAmount: 600,
};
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
    totalPatientBill: 1000,
    totalRefund: 0,
    advanceReceived: 5000,
    unappliedAdvance: 0,
    departmentBalances: [
      {
        department: 'OPD_CONSULTATION',
        billedAmount: 200,
        paidAmount: 200,
        outstandingAmount: 0,
        refundAmount: 0,
      },
      {
        department: 'IPD',
        billedAmount: 600,
        paidAmount: 200,
        outstandingAmount: 400,
        refundAmount: 0,
      },
      {
        department: 'LABORATORY',
        billedAmount: 100,
        paidAmount: 0,
        outstandingAmount: 100,
        refundAmount: 0,
      },
      {
        department: 'RADIOLOGY',
        billedAmount: 100,
        paidAmount: 0,
        outstandingAmount: 100,
        refundAmount: 0,
      },
    ],
    outstandingInvoices: [],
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
    totalPatientBill: 1000,
    totalRefund: 0,
    advanceReceived: 5000,
    unappliedAdvance: 0,
    departmentBalances: [],
    outstandingInvoices: [],
  },
  settlementStatus: 'SETTLED',
  settlementComplete: true,
  finalizationEligible: true,
  blockers: [],
};

function renderDischarge(props = {}) {
  return render(
    <IPDDischargeForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} {...props} />
  );
}

async function selectActiveAdmission() {
  fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Asha' } });
  fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-001/ }));
  await waitFor(() =>
    expect(screen.getByLabelText('Patient Name (Auto-filled)').value).toBe('Asha Verma')
  );
  expect(screen.getByLabelText('Active admission (Auto-filled)').value).toBe(
    admission.admissionNumber
  );
  expect(screen.queryByRole('combobox', { name: 'Active admission' })).toBeNull();
  const dischargeLocation = screen.getByRole('region', { name: 'Discharge patient from' });
  const medicalClearance = screen.getByRole('region', { name: /Medical clearance/ });
  expect(dischargeLocation.parentElement.classList.contains('ipd-discharge-clearance-grid')).toBe(
    true
  );
  expect(medicalClearance.parentElement).toBe(dischargeLocation.parentElement);
  expect(await screen.findByText('Ward - North Ward')).toBeTruthy();
  expect(screen.getByText('Room - 101')).toBeTruthy();
  expect(screen.getByText('Bed - 101-A')).toBeTruthy();
}

function fillRequiredDischargeAndHandoverDetails({ includeReason = true } = {}) {
  fireEvent.change(screen.getByLabelText(/Discharge date/), { target: { value: '2026-12-16' } });
  fireEvent.change(screen.getByLabelText(/Discharge time/), { target: { value: '10:24' } });
  fireEvent.change(screen.getByLabelText(/Discharge type/), { target: { value: 'NORMAL' } });
  if (includeReason) {
    fireEvent.change(screen.getByLabelText(/Discharge reason/), {
      target: { value: 'Routine discharge' },
    });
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
    fetchAdmissionBillingLedger.mockResolvedValue({
      items: [
        { entry_type: 'DEPOSIT', amount: 5000 },
        { entry_type: 'DEPOSIT_APPLIED', amount: 5000 },
      ],
      payments: [{ amount: 400, status: 'VERIFIED' }],
    });
    fetchPatientBills.mockResolvedValue([
      {
        id: 'bill-1',
        grandTotal: 1000,
        paidAmount: 400,
        outstandingAmount: 600,
        items: [
          { serviceNameSnapshot: 'OPD Consultation', totalAmount: 200 },
          { serviceNameSnapshot: 'IPD Admission & Bed', totalAmount: 600 },
          { serviceNameSnapshot: 'Laboratory', totalAmount: 100 },
          { serviceNameSnapshot: 'Radiology', totalAmount: 100 },
        ],
      },
    ]);
    fetchPatientPayments.mockResolvedValue([
      {
        id: 'payment-1',
        amount: 400,
        status: 'COMPLETED',
        paidAt: '2026-12-18T10:00:00Z',
      },
    ]);
    fetchPaymentMethods.mockResolvedValue([{ id: 'method-1', name: 'Cash' }]);
    recordPatientPayment.mockResolvedValue({ id: 'payment-new', status: 'SUCCESS' });
    fetchPatientFinancialSummary.mockResolvedValue({
      departments: pendingWorkflow.billingClearance.departmentBalances,
    });
  });

  it('confirms and collects payment across multiple outstanding bills', async () => {
    vi.stubGlobal(
      'confirm',
      vi.fn(() => true)
    );
    fetchPatientBills.mockResolvedValue([
      { id: 'bill-1', billNumber: 'BL-001', outstandingAmount: 600, currencyCode: 'INR' },
      { id: 'bill-2', billNumber: 'BL-002', outstandingAmount: 400, currencyCode: 'INR' },
    ]);
    renderDischarge();
    await selectActiveAdmission();

    fireEvent.click(screen.getByRole('button', { name: 'Collect payment' }));
    const paymentDialog = await screen.findByRole('dialog', { name: 'Collect payment' });
    expect((await within(paymentDialog).findByRole('checkbox', { name: /BL-001/i })).checked).toBe(
      true
    );
    expect(within(paymentDialog).getByRole('checkbox', { name: /BL-002/i }).checked).toBe(true);
    fireEvent.change(within(paymentDialog).getByLabelText('Payment method'), {
      target: { value: 'method-1' },
    });
    fireEvent.click(within(paymentDialog).getByRole('button', { name: 'Collect payment' }));

    await waitFor(() => expect(recordPatientPayment).toHaveBeenCalledTimes(2));
    expect(
      recordPatientPayment.mock.calls.map(([billId, payload]) => [billId, payload.amount])
    ).toEqual([
      ['bill-1', 600],
      ['bill-2', 400],
    ]);
    expect((await screen.findByText(/2 payments collected successfully/i)).textContent).toContain(
      '2 payments collected successfully'
    );
    expect(confirm).toHaveBeenCalled();
  });

  it('does not show patients without an admitted IPD admission', async () => {
    fetchAdmissions.mockResolvedValue([]);
    renderDischarge();

    fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Asha' } });

    expect(await screen.findByText('No admitted matching patient was found.')).toBeTruthy();
    expect(screen.queryByRole('option', { name: /Asha Verma/ })).toBeNull();
  });

  it('shows the admission payment summary immediately after patient selection', async () => {
    fetchDischargeWorkflow.mockResolvedValue(pendingWorkflow);
    renderDischarge();
    await selectActiveAdmission();

    const financialCard = screen.getByRole('region', { name: 'Patient Financial Verification' });
    expect(
      within(financialCard).getByText(
        'Read-only complete financial summary across all hospital services.'
      )
    ).toBeTruthy();
    expect(within(financialCard).getByText('OUTSTANDING DUE').parentElement.textContent).toContain(
      '₹600'
    );
    expect(within(financialCard).getByText('Amount you need to settle')).toBeTruthy();
    expect(
      within(financialCard).getByText('Total Bill Amount').parentElement.textContent
    ).toContain('₹1,000');
    expect(within(financialCard).getByText('Total Paid').parentElement.textContent).toContain(
      '₹400'
    );
    expect(within(financialCard).getByText('Outstanding Due').parentElement.textContent).toContain(
      '₹600'
    );
    const serviceTable = within(financialCard).getByRole('table', {
      name: 'Department-wise billing',
    });
    expect(within(serviceTable).getByText('OPD CONSULTATION').parentElement.textContent).toContain(
      '₹200'
    );
    expect(within(serviceTable).getByText('IPD').parentElement.textContent).toContain('₹600');
    expect(within(serviceTable).getByText('LABORATORY').parentElement.textContent).toContain(
      '₹100'
    );
    expect(within(serviceTable).getByText('RADIOLOGY').parentElement.textContent).toContain('₹100');
    const serviceTotal = within(financialCard).getByRole('group', {
      name: 'Service-wise billing total',
    });
    expect(within(serviceTotal).getByText('Total').parentElement.textContent).toContain('₹1,000');
    expect(within(financialCard).queryByRole('region', { name: /IPD running bill/i })).toBeNull();
    expect(within(financialCard).queryByText(/Estimated unposted occupancy/i)).toBeNull();
  });

  it('shows only services from bills with an outstanding balance', async () => {
    fetchPatientBills.mockResolvedValue([
      {
        id: 'bill-open',
        grandTotal: 1000,
        paidAmount: 400,
        outstandingAmount: 600,
        items: [{ serviceNameSnapshot: 'Unpaid service', totalAmount: 1000 }],
      },
      {
        id: 'bill-settled',
        grandTotal: 500,
        paidAmount: 500,
        outstandingAmount: 0,
        items: [{ serviceNameSnapshot: 'Paid service', totalAmount: 500 }],
      },
    ]);
    fetchPatientPayments.mockResolvedValue([
      { id: 'payment-open', patientBillId: 'bill-open', amount: 400, status: 'SUCCESS' },
      { id: 'payment-settled', patientBillId: 'bill-settled', amount: 500, status: 'SUCCESS' },
    ]);
    fetchDischargeWorkflow.mockResolvedValue({
      ...pendingWorkflow,
      billingClearance: {
        ...pendingWorkflow.billingClearance,
        totalPatientBill: 1500,
        departmentBalances: [
          {
            department: 'LABORATORY',
            billedAmount: 1000,
            paidAmount: 400,
            outstandingAmount: 600,
            refundAmount: 0,
          },
        ],
      },
    });
    renderDischarge();
    await selectActiveAdmission();

    const financialCard = screen.getByRole('region', { name: 'Patient Financial Verification' });
    const serviceTable = within(financialCard).getByRole('table', {
      name: 'Department-wise billing',
    });
    expect(within(serviceTable).getByText('LABORATORY')).toBeTruthy();
    expect(within(serviceTable).queryByText('Paid service')).toBeNull();
    expect(
      within(financialCard).getByText('Total Bill Amount').parentElement.textContent
    ).toContain('₹1,500');
    expect(
      within(financialCard).getByRole('group', { name: 'Service-wise billing total' }).textContent
    ).toContain('₹1,000');
  });

  it('shows an empty state when all service bills are settled', async () => {
    fetchPatientBills.mockResolvedValue([
      {
        id: 'bill-settled',
        grandTotal: 500,
        paidAmount: 500,
        outstandingAmount: 0,
        items: [{ serviceNameSnapshot: 'Paid service', totalAmount: 500 }],
      },
    ]);
    fetchDischargeWorkflow.mockResolvedValue({
      ...clearedWorkflow,
      billingClearance: {
        ...clearedWorkflow.billingClearance,
        totalPatientBill: 500,
        departmentBalances: [],
      },
    });
    fetchPatientFinancialSummary.mockResolvedValue({ departments: [] });
    renderDischarge();
    await selectActiveAdmission();

    const serviceTable = within(
      screen.getByRole('region', { name: 'Patient Financial Verification' })
    ).getByRole('table', { name: 'Department-wise billing' });
    expect(within(serviceTable).queryByText('Paid service')).toBeNull();
    expect(
      within(serviceTable).getByText('No department invoice balances are available.')
    ).toBeTruthy();
  });

  it('keeps the ward, room, and bed loading message visible while placement is loading', async () => {
    fetchActiveBedAssignment.mockReturnValue(new Promise(() => {}));
    renderDischarge();

    fireEvent.change(screen.getByLabelText('Search patient'), { target: { value: 'Asha' } });
    fireEvent.click(await screen.findByRole('option', { name: /Asha Verma.*UH-001/ }));

    expect((await screen.findByRole('status')).textContent).toContain(
      'Loading current ward, room and bed…'
    );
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
    const financialCard = screen.getByRole('region', { name: 'Patient Financial Verification' });
    expect(within(financialCard).getByText('OUTSTANDING DUE').parentElement.textContent).toContain(
      '—'
    );
    expect(within(financialCard).getByText('Financial summary')).toBeTruthy();
    expect(within(financialCard).queryByText('Discount')).toBeNull();
    expect(within(financialCard).queryByText('Applicable tax')).toBeNull();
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
    const effectiveAt = new Date('2026-12-16T10:24:00+05:30').toISOString();
    fireEvent.click(screen.getByRole('button', { name: 'Create discharge draft' }));

    await waitFor(() =>
      expect(createDischarge).toHaveBeenCalledWith(
        admission.id,
        expect.objectContaining({
          dischargeType: 'NORMAL',
          dischargeReason: 'Routine discharge',
          handoverReceivedBy: 'Asha Verma',
          handoverRelationship: 'SELF',
          handoverContactNumber: '+919876543210',
          effectiveDischargeAt: effectiveAt,
        })
      )
    );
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
    expect(within(financialCard).getAllByText('Partially paid').length).toBeGreaterThan(0);
    expect(
      within(financialCard).getByText('Total Bill Amount').parentElement.textContent
    ).toContain('₹1,000');
    expect(within(financialCard).getByText('Total Paid').parentElement.textContent).toContain(
      '₹400'
    );
    expect(within(financialCard).queryByText('Advance Received')).toBeNull();
    expect(within(financialCard).queryByText('Unapplied Advance')).toBeNull();
    expect(within(financialCard).getByText('OUTSTANDING DUE').parentElement.textContent).toContain(
      '₹600'
    );
    expect(screen.queryByRole('button', { name: 'Complete Discharge' })).toBeNull();
  });

  it('rejects a draft if the admission stopped being active before confirmation', async () => {
    let admittedQueries = 0;
    fetchAdmissions.mockImplementation(({ status, patientId } = {}) => {
      if (status === 'ADMITTED' && patientId) {
        return Promise.resolve([admission]);
      }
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
      'Complete all required discharge and handover details before creating a draft.'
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
    createDischarge.mockImplementation(
      () =>
        new Promise((resolve) => {
          finishDraft = resolve;
        })
    );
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

  it('finalizes only when the backend marks the workflow eligible and stays open until the user closes it', async () => {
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
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('does not trust a cleared billing status when backend eligibility is false', async () => {
    fetchDischargeWorkflow.mockResolvedValue({
      ...clearedWorkflow,
      finalizationEligible: false,
      blockers: ['IPD_MEDICAL_CLEARANCE_REQUIRED'],
    });
    renderDischarge();
    await selectActiveAdmission();

    const financialCard = screen.getByRole('region', { name: 'Patient Financial Verification' });
    expect(within(financialCard).getAllByText('Paid').length).toBeGreaterThan(0);
    expect(screen.queryByRole('button', { name: 'Complete Discharge' })).toBeNull();
    expect(finalizeDischarge).not.toHaveBeenCalled();
  });

  it('opens the payment history modal with a payment table', async () => {
    fetchDischargeWorkflow.mockResolvedValue({
      ...pendingWorkflow,
      billingClearance: {
        ...pendingWorkflow.billingClearance,
        departmentBalances: [
          {
            department: 'IPD_ADMISSION',
            billedAmount: 600,
            paidAmount: 400,
            outstandingAmount: 200,
            refundAmount: 0,
          },
        ],
      },
    });
    fetchPatientPayments.mockResolvedValue([
      {
        id: 'payment-1',
        paymentMethodId: 'method-1',
        amount: 400,
        status: 'COMPLETED',
      },
    ]);
    renderDischarge();
    await selectActiveAdmission();

    fireEvent.click(await screen.findByRole('button', { name: 'Payment history' }));

    const dialog = await screen.findByRole('dialog', { name: 'Payment history' });
    expect(within(dialog).getByRole('table')).toBeTruthy();
    expect(within(dialog).getByRole('columnheader', { name: 'Department' })).toBeTruthy();
    expect(within(dialog).getByRole('columnheader', { name: 'Billed' })).toBeTruthy();
    expect(within(dialog).getByRole('columnheader', { name: 'Paid' })).toBeTruthy();
    expect(within(dialog).getByRole('columnheader', { name: 'Due' })).toBeTruthy();
    expect(within(dialog).getByRole('columnheader', { name: 'Refund' })).toBeTruthy();
    expect(within(dialog).getByRole('columnheader', { name: 'Payment method' })).toBeTruthy();
    expect(within(dialog).getByText('Cash')).toBeTruthy();
    expect(within(dialog).queryByText(/Refund history|Payment refund/i)).toBeNull();
  });

  it('opens a patient payment history modal when no external billing callback is provided', async () => {
    renderDischarge();
    await selectActiveAdmission();

    fireEvent.click(await screen.findByRole('button', { name: 'Payment history' }));

    expect(await screen.findByRole('dialog', { name: 'Payment history' })).toBeTruthy();
    expect(await screen.findByText('Outstanding bills')).toBeTruthy();
    expect(screen.getByText('Final amount due')).toBeTruthy();
  });
});
