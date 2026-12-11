import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import IpdMedicalClearancePage from './IpdMedicalClearancePage';
import {
  decideMedicalClearance,
  fetchMedicalClearanceDetails,
  fetchPendingMedicalClearances,
} from '../services/ipdMedicalClearanceApi';

vi.mock('../services/ipdMedicalClearanceApi', () => ({
  authorizeCoveringDoctor: vi.fn(),
  decideMedicalClearance: vi.fn(),
  fetchMedicalClearanceDetails: vi.fn(),
  fetchPendingMedicalClearances: vi.fn(),
  requestMedicalReReview: vi.fn(),
  revokeCoveringDoctor: vi.fn(),
}));

const pendingAdmission = {
  admissionId: 'admission-1',
  admissionNumber: 'ADM-001',
  patientName: 'Asha Verma',
  patientUhid: 'UH-001',
  branchName: 'Central',
  treatingDoctorName: 'Dr. Doctor',
};

const details = {
  ...pendingAdmission,
  admissionStatus: 'ADMITTED',
  medicalClearance: { status: 'PENDING' },
  discharge: { diagnosisSummary: 'Pneumonia', treatmentSummary: 'Antibiotics' },
  decisionHistory: [],
  canManageCoveringDoctors: false,
};

afterEach(cleanup);

describe('IpdMedicalClearancePage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.confirm = vi.fn(() => true);
    fetchPendingMedicalClearances.mockResolvedValue([pendingAdmission]);
    fetchMedicalClearanceDetails.mockResolvedValue(details);
    decideMedicalClearance.mockResolvedValue({});
  });

  it('requires remarks and submits an assigned admission decision', async () => {
    render(<IpdMedicalClearancePage />);
    fireEvent.click(await screen.findByRole('button', { name: /Asha Verma/ }));

    const approveButton = await screen.findByRole('button', { name: 'Approve Medical Clearance' });
    expect(approveButton.disabled).toBe(true);
    expect(screen.getByText('Diagnosis:').parentElement.textContent).toContain('Pneumonia');

    fireEvent.change(screen.getByLabelText('Clinical decision remarks (required)'), {
      target: { value: 'Patient is clinically stable for discharge.' },
    });
    expect(approveButton.disabled).toBe(false);
    fireEvent.click(approveButton);

    await waitFor(() => expect(decideMedicalClearance).toHaveBeenCalledWith(
      'admission-1', 'APPROVED', 'Patient is clinically stable for discharge.',
    ));
    expect(window.confirm).toHaveBeenCalled();
  });

  it('shows backend rejection errors without changing the displayed clearance', async () => {
    decideMedicalClearance.mockRejectedValueOnce(new Error('Doctor assignment is no longer active.'));
    render(<IpdMedicalClearancePage />);
    fireEvent.click(await screen.findByRole('button', { name: /Asha Verma/ }));
    fireEvent.change(await screen.findByLabelText('Clinical decision remarks (required)'), {
      target: { value: 'Reviewed.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Reject Medical Clearance' }));

    expect((await screen.findByRole('alert')).textContent).toContain(
      'Doctor assignment is no longer active.',
    );
    expect(screen.getByText('PENDING')).toBeTruthy();
  });

  it('displays immutable decision history and limits actions to pending decisions', async () => {
    fetchMedicalClearanceDetails.mockResolvedValue({
      ...details,
      medicalClearance: { status: 'REJECTED' },
      decisionHistory: [{
        id: 'decision-1',
        eventType: 'DECISION',
        decision: 'REJECTED',
        doctorName: 'Dr. Doctor',
        authorizationType: 'TREATING_DOCTOR',
        remarks: 'Further monitoring is required.',
      }],
    });
    render(<IpdMedicalClearancePage />);
    fireEvent.click(await screen.findByRole('button', { name: /Asha Verma/ }));

    expect(await screen.findByText('Further monitoring is required.')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Approve Medical Clearance' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Reject Medical Clearance' })).toBeNull();
    expect(screen.getByRole('button', { name: 'Request Medical Re-review' })).toBeTruthy();
  });
});
