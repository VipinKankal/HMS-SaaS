import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import DepartmentBillingPage from './DepartmentBillingPage';

const mocks = vi.hoisted(() => ({
  fetchBillingRecords: vi.fn(),
  fetchPatientDirectory: vi.fn(),
  apiFetch: vi.fn(),
  hasSessionPermission: vi.fn(),
}));

vi.mock('../services/billingApi', () => ({
  fetchBillingRecords: mocks.fetchBillingRecords,
}));

vi.mock('../../patients/services/patientApi', () => ({
  fetchPatientDirectory: mocks.fetchPatientDirectory,
}));

vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: () => ({ apiFetch: mocks.apiFetch }),
  hasSessionPermission: mocks.hasSessionPermission,
}));

vi.mock('../components/PatientServiceBookingModal', () => ({
  default: () => null,
}));

describe('DepartmentBillingPage pagination', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.hasSessionPermission.mockReturnValue(false);
    mocks.fetchBillingRecords.mockResolvedValue(
      ['LABORATORY', 'RADIOLOGY'].flatMap((department) =>
        Array.from({ length: 11 }, (_, index) => ({
          id: `${department}-${index + 1}`,
          patientId: `patient-${index + 1}`,
          department,
          issuedAt: '2026-12-10T12:00:00Z',
          grandTotal: 800,
        }))
      )
    );
    mocks.fetchPatientDirectory.mockResolvedValue({
      content: Array.from({ length: 11 }, (_, index) => ({
        id: `patient-${index + 1}`,
        firstName: 'Patient',
        lastName: String(index + 1),
      })),
    });
    mocks.apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({ success: true, data: { content: [] } }),
    });
  });

  afterEach(cleanup);

  it.each([
    ['LABORATORY', 'Lab'],
    ['RADIOLOGY', 'Radiology'],
  ])('paginates %s invoices and resets to page one after search', async (type, label) => {
    render(<DepartmentBillingPage type={type} />);

    expect(await screen.findByText('Patient 10')).toBeInTheDocument();
    expect(screen.queryByText('Patient 11')).not.toBeInTheDocument();
    expect(screen.getByText('Page 1 of 2')).toBeInTheDocument();
    expect(screen.getByText('Showing 1–10 of 11 invoices')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Next page' }));
    expect(await screen.findByText('Patient 11')).toBeInTheDocument();
    expect(screen.getByText('Page 2 of 2')).toBeInTheDocument();

    fireEvent.change(screen.getByRole('searchbox', { name: 'Search department booking' }), {
      target: { value: 'Patient 11' },
    });
    expect(await screen.findByText('Page 1 of 1')).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: `${label} invoices pagination` })).toBeInTheDocument();
  });

  it.each([
    ['LABORATORY', '/api/v1/lab-reports/order/'],
    ['RADIOLOGY', '/api/v1/radiology/studies?orderId='],
  ])('does not request unauthorized %s report details', async (type, detailPath) => {
    const orderId = 'order-1';
    const billId = `${type}-bill`;
    mocks.fetchBillingRecords.mockResolvedValue([{
      id: billId,
      patientId: 'patient-1',
      department: type,
      issuedAt: '2026-12-10T12:00:00Z',
      grandTotal: 800,
    }]);
    mocks.apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          content: [{
            id: orderId,
            patientBillId: billId,
            orderNumber: 'LAB-001',
            accessionNumber: 'RAD-001',
          }],
        },
      }),
    });

    render(<DepartmentBillingPage type={type} />);

    expect(await screen.findByText(type === 'LABORATORY' ? 'LAB-001' : 'RAD-001'))
      .toBeInTheDocument();
    expect(mocks.apiFetch.mock.calls.some(([path]) => path.startsWith(detailPath))).toBe(false);
    expect(screen.queryByRole('button', { name: /View report or image/ })).not.toBeInTheDocument();
  });
});
