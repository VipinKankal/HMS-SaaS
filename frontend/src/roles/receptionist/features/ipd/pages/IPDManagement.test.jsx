import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { IPDManagement } from './IPDManagement';
import { fetchBeds, fetchPatient, fetchAdmissions, fetchActiveBedAssignment } from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  fetchActiveBedAssignment: vi.fn(),
  fetchAdmissions: vi.fn(),
  fetchBeds: vi.fn(),
  fetchPatient: vi.fn(),
}));

vi.mock('../forms/IPDTransferForm', () => ({
  IPDTransferForm: ({ sessionRole }) => <div>Direct transfer form for {sessionRole}</div>,
}));

afterEach(cleanup);

describe('IPDManagement active admissions', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchBeds.mockResolvedValue([
      { id: 'bed-1', wardId: 'ward-1', wardName: 'North Ward', roomId: 'room-1', roomNumber: '101', bedNumber: '101-A', status: 'OCCUPIED' },
    ]);
    fetchAdmissions.mockImplementation(({ status }) => Promise.resolve(
      status === 'ADMITTED'
        ? [{ id: 'admission-1', patientId: 'patient-1', admissionNumber: 'ADM-001', admittedAt: '2026-12-01T10:00:00Z', status: 'ADMITTED' }]
        : [],
    ));
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-001' });
    fetchActiveBedAssignment.mockResolvedValue({ id: 'assignment-1', admissionId: 'admission-1', bedId: 'bed-1' });
  });

  it('shows patient, admission identifier/date, current bed placement, and returned status', async () => {
    render(<IPDManagement
      section="admissions"
      onSectionChange={vi.fn()}
      onToast={vi.fn()}
      canViewPatientIdentifiers
    />);

    expect(await screen.findByText('ADM-001')).toBeTruthy();
    expect(screen.getByText(/Asha Verma · UH-001/)).toBeTruthy();
    expect(screen.getByText(/North Ward · 101 · 101-A/)).toBeTruthy();
    expect(screen.getAllByText('ADMITTED').length).toBeGreaterThan(1);
  });

  it.each([
    ['Receptionist', 'RECEPTIONIST'],
    ['Hospital Admin', 'HOSPITAL_ADMIN'],
  ])('%s with transfer permission can open the direct transfer form', async (_label, sessionRole) => {
    render(<IPDManagement
      section="admissions"
      onSectionChange={vi.fn()}
      onToast={vi.fn()}
      canTransfer
      sessionRole={sessionRole}
    />);

    fireEvent.click(await screen.findByRole('button', { name: /Transfer/ }));

    expect(await screen.findByText(`Direct transfer form for ${sessionRole}`)).toBeTruthy();
  });

  it('does not show Transfer without transfer permission', async () => {
    render(<IPDManagement
      section="admissions"
      onSectionChange={vi.fn()}
      onToast={vi.fn()}
      sessionRole="HOSPITAL_ADMIN"
    />);

    await screen.findByText('ADM-001');
    expect(screen.queryByRole('button', { name: /Transfer/ })).toBeNull();
  });
});
