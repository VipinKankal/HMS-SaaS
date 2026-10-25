import { describe, expect, it, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { FeePreviewModal, FeeHistoryTable, FeeState } from '../roles/hospital-owner/doctorFees/FeeComponents';
import BulkFeeEditor from '../roles/hospital-owner/doctorFees/BulkFeeEditor';

const doctors = [{ doctorId: 'doctor-1', branchId: 'branch-1', name: 'Doctor One', branchName: 'Main', pricingStatus: 'PENDING_FEE_SETUP', effective: null }];
describe('Doctor fee management', () => {
  it('requires explicit confirmation before publishing and shows row errors', () => {
    const publish = vi.fn();
    const preview = { operationId: 'operation-1', valid: true, rows: [{ row: 1, change: { doctorId: 'doctor-1', newFee: 500, followUpFee: 300, effectiveFrom: '2026-11-01T00:00:00Z' }, errors: [] }] };
    render(<FeePreviewModal preview={preview} onPublish={publish} onClose={() => {}} />);
    expect(screen.getByRole('button', { name: 'Publish confirmed fees' })).toBeDisabled();
    fireEvent.click(screen.getByRole('checkbox'));
    fireEvent.click(screen.getByRole('button', { name: 'Publish confirmed fees' }));
    expect(publish).toHaveBeenCalledWith('operation-1');
  });
  it('blocks invalid imports and displays the exact row validation errors', () => {
    render(<FeePreviewModal preview={{ valid: false, rows: [{ row: 3, change: null, errors: ['CSV row 4: unauthorized branch'] }] }} onClose={() => {}} />);
    expect(screen.getByText('CSV row 4: unauthorized branch')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Publish confirmed fees' })).toBeDisabled();
  });
  it('selects, edits and previews paired initial fees without publishing', () => {
    const preview = vi.fn();
    render(<BulkFeeEditor rows={doctors} scope="BRANCH_OVERRIDE" onPreview={preview} />);
    fireEvent.click(screen.getByRole('button', { name: 'Select all on page' }));
    fireEvent.change(screen.getByLabelText('Doctor One newFee'), { target: { value: '500' } });
    fireEvent.change(screen.getByLabelText('Doctor One followUpFee'), { target: { value: '300' } });
    fireEvent.change(screen.getByLabelText(/Effective from/), { target: { value: '2026-11-01T09:00' } });
    fireEvent.change(screen.getByLabelText('Change reason'), { target: { value: 'Initial setup' } });
    fireEvent.click(screen.getByRole('button', { name: 'Validate and preview' }));
    expect(preview).toHaveBeenCalledWith(expect.objectContaining({ mode: 'INITIAL', rows: [expect.objectContaining({ doctorId: 'doctor-1', newFee: 500, followUpFee: 300 })] }));
    fireEvent.click(screen.getByRole('button', { name: 'Deselect all' }));
    expect(screen.getByRole('button', { name: 'Validate and preview' })).toBeDisabled();
  });
  it('shows scheduled status and immutable history details', () => {
    render(<FeeHistoryTable rows={[{ id: 'v1', doctor_name: 'Doctor One', version_number: 2, derived_status: 'SCHEDULED', price: 600, follow_up_price: 350, change_reason: 'Annual revision', effective_from: '2026-11-01T00:00:00Z', created_by: 'owner' }]} />);
    expect(screen.getByText('SCHEDULED')).toBeInTheDocument();
    expect(screen.getByText('V2')).toBeInTheDocument();
    expect(screen.getByText('Annual revision')).toBeInTheDocument();
  });
  it('provides loading and retry states', () => {
    const retry = vi.fn();
    const { rerender } = render(<FeeState query={{ isLoading: true }} />);
    expect(screen.getByRole('status')).toHaveTextContent('Loading doctor fees');
    rerender(<FeeState query={{ isError: true, error: new Error('Network unavailable'), refetch: retry }} />);
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    expect(retry).toHaveBeenCalled();
  });
});
