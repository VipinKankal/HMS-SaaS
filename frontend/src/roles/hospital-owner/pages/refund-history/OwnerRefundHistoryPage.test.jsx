import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, waitFor } from '@testing-library/react';

vi.mock('../../../../services/sessionManager.js', () => ({
  hasSessionPermission: vi.fn(),
}));
vi.mock('../../services/api/ownerRefundApi.js', () => ({
  fetchConsultationRefundReport: vi.fn(),
}));

import OwnerRefundHistoryPage from './OwnerRefundHistoryPage.jsx';
import { hasSessionPermission } from '../../../../services/sessionManager.js';
import { fetchConsultationRefundReport } from '../../services/api/ownerRefundApi.js';

afterEach(cleanup);

function renderPage() {
  return render(
    <MemoryRouter>
      <OwnerRefundHistoryPage />
    </MemoryRouter>
  );
}

describe('OwnerRefundHistoryPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    hasSessionPermission.mockReturnValue(true);
    fetchConsultationRefundReport.mockResolvedValue({
      content: [{
        refundId: 'refund-1',
        status: 'PROCESSED',
        refundAmount: 125,
        currencyCode: 'INR',
        reason: 'Duplicate payment',
        branchName: 'Central Branch',
        patientName: 'Asha Rao',
        patientUhid: 'HMS-1001',
        appointmentNumber: 'APT-42',
        appointmentAt: '2025-01-02T09:00:00Z',
        paymentAmount: 500,
        paymentMethod: 'UPI',
        paymentReference: 'UPI-778',
        originalReceiptNumber: 'RCP-20',
        refundMethod: 'BANK_TRANSFER',
        requestedBy: 'Reception One',
        requestedAt: '2025-01-02T10:00:00Z',
        approvedBy: 'Reception Two',
        approvedAt: '2025-01-02T10:30:00Z',
        processedBy: 'Reception Three',
        processedAt: '2025-01-02T11:00:00Z',
        executionMethod: 'BANK_TRANSFER',
        executedAmount: 125,
        executionReference: 'BANK-901',
        refundReceiptNumber: 'RFR-4',
      }],
      totalPages: 1,
    });
  });

  it('shows scoped refund and audit details without refund action controls', async () => {
    renderPage();

    expect(await screen.findByText(
      (_, element) => element.tagName === 'TD' && element.textContent.includes('Asha Rao (HMS-1001)')
    )).toBeTruthy();
    expect(screen.getByText('Central Branch')).toBeTruthy();
    expect(screen.getByText(/RCP-20/)).toBeTruthy();
    expect(screen.getByText(/RFR-4/)).toBeTruthy();
    expect(screen.getByText(/BANK-901/)).toBeTruthy();
    expect(screen.queryByRole('button', { name: /request refund|approve|process/i })).toBeNull();
    await waitFor(() => expect(fetchConsultationRefundReport).toHaveBeenCalledWith({ page: 0, size: 50 }));
  });

  it('does not request the report without the read-only permission', () => {
    hasSessionPermission.mockReturnValue(false);

    renderPage();

    expect(screen.getByRole('alert').textContent).toContain('Refund history access is not available');
    expect(fetchConsultationRefundReport).not.toHaveBeenCalled();
  });
});
