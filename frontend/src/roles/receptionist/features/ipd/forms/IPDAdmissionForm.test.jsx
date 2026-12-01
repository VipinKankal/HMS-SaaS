import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor, cleanup } from '@testing-library/react';

import { IPDAdmissionForm } from './IPDAdmissionForm';
import {
  searchPatients,
  createAdmission,
  fetchAvailableBeds,
  fetchAdmissionTypes,
  fetchPatient,
  fetchEffectiveAdmissionPricing,
  fetchEffectiveBedPricing,
} from '../services/ipdApi';

vi.mock('../services/ipdApi', () => ({
  searchPatients: vi.fn(),
  createAdmission: vi.fn(),
  fetchAvailableBeds: vi.fn(),
  fetchAdmissionTypes: vi.fn(),
  fetchPatient: vi.fn(),
  fetchEffectiveAdmissionPricing: vi.fn(),
  fetchEffectiveBedPricing: vi.fn(),
}));

afterEach(cleanup);

describe('IPDAdmissionForm', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    fetchAvailableBeds.mockResolvedValue([
      { id: 'bed-1', wardId: 'ward-1', wardName: 'North Ward', roomId: 'room-1', roomNumber: '101', bedNumber: '101-A', bedType: 'STANDARD', status: 'AVAILABLE' },
    ]);
    fetchAdmissionTypes.mockResolvedValue([{ id: 'type-1', name: 'General' }]);
    fetchEffectiveAdmissionPricing.mockResolvedValue({
      status: 'CONFIGURED',
      price: { amount: 500, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
  });

  it('searches, selects a patient, loads bed pricing, and reviews admission', async () => {
    searchPatients.mockResolvedValue([
      { id: 'patient-1', firstName: 'Asha', lastName: 'Verma', uhid: 'UH-001' },
    ]);
    fetchPatient.mockResolvedValue({
      id: 'patient-1',
      firstName: 'Asha',
      lastName: 'Verma',
      uhid: 'UH-001',
      dateOfBirth: '1992-04-10',
      status: 'ACTIVE',
    });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });

    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} />);

    fireEvent.change(screen.getByLabelText('Patient name, UHID, or mobile'), {
      target: { value: 'Asha' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Search' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Select' }));
    await screen.findByText(/Selected patient profile/i);

    fireEvent.change(screen.getByLabelText('Available bed'), {
      target: { value: 'bed-1' },
    });
    await screen.findByText(/2400 INR \/ day/i);

    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    expect(await screen.findByText('Review before confirmation')).toBeTruthy();
  });

  it('blocks confirmation when effective pricing is missing', async () => {
    fetchEffectiveAdmissionPricing.mockResolvedValue({ status: 'PRICING_REQUIRED', price: null });
    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} />);
    await waitFor(() => expect(fetchAvailableBeds).toHaveBeenCalled());
    expect(screen.getByRole('button', { name: 'Review admission' }).disabled).toBe(true);
  });

  it('refreshes and rejects a bed that becomes unavailable before confirmation', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
    fetchAvailableBeds
      .mockResolvedValueOnce([{ id: 'bed-1', wardId: 'ward-1', wardName: 'North Ward', roomId: 'room-1', roomNumber: '101', bedNumber: '101-A', bedType: 'STANDARD', status: 'AVAILABLE' }])
      .mockResolvedValueOnce([]);

    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} />);
    fireEvent.change(screen.getByLabelText('Patient name, UHID, or mobile'), { target: { value: 'Asha' } });
    fireEvent.click(screen.getByRole('button', { name: 'Search' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Select' }));
    fireEvent.change(screen.getByLabelText('Available bed'), { target: { value: 'bed-1' } });
    await screen.findByText(/2400 INR \/ day/i);
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm admission' }));

    expect(await screen.findByText(/no longer available/i)).toBeTruthy();
    expect(createAdmission).not.toHaveBeenCalled();
  });

  it('prevents duplicate confirmation submissions', async () => {
    searchPatients.mockResolvedValue([{ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' }]);
    fetchPatient.mockResolvedValue({ id: 'patient-1', firstName: 'Asha', uhid: 'UH-001' });
    fetchEffectiveBedPricing.mockResolvedValue({
      status: 'PRICE_READY',
      price: { amount: 2400, currency: 'INR', effectiveFrom: '2026-12-01T00:00:00Z' },
    });
    fetchAvailableBeds.mockResolvedValue([
      { id: 'bed-1', wardId: 'ward-1', wardName: 'North Ward', roomId: 'room-1', roomNumber: '101', bedNumber: '101-A', bedType: 'STANDARD', status: 'AVAILABLE' },
    ]);
    createAdmission.mockImplementation(() => new Promise((resolve) => setTimeout(() => resolve({ id: 'admission-1', admissionNumber: 'ADM-001' }), 50)));

    render(<IPDAdmissionForm onCancel={vi.fn()} onSubmit={vi.fn()} onToast={vi.fn()} />);
    fireEvent.change(screen.getByLabelText('Patient name, UHID, or mobile'), { target: { value: 'Asha' } });
    fireEvent.click(screen.getByRole('button', { name: 'Search' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Select' }));
    fireEvent.change(screen.getByLabelText('Available bed'), { target: { value: 'bed-1' } });
    await screen.findByText(/2400 INR \/ day/i);
    fireEvent.click(screen.getByRole('button', { name: 'Review admission' }));
    const confirm = await screen.findByRole('button', { name: 'Confirm admission' });
    fireEvent.click(confirm);
    fireEvent.click(confirm);

    await waitFor(() => expect(createAdmission).toHaveBeenCalledTimes(1));
  });
});
