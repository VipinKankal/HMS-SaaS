import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';

import { WorkflowDialog } from './WorkflowDialog';

afterEach(cleanup);

describe('WorkflowDialog permanent deletion', () => {
  it('requires the exact record name before confirming', async () => {
    const onConfirm = vi.fn();
    render(
      <WorkflowDialog
        action="hard-delete"
        kind="ward"
        record={{ code: 'WRD-001', name: 'Retired Ward', status: 'Archived' }}
        onCancel={vi.fn()}
        onConfirm={onConfirm}
      />
    );

    expect(screen.queryByText('Reason for permanent deletion')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: 'Review permanent deletion' }));
    expect(
      screen.getByText('Type the record name exactly to confirm permanent deletion.')
    ).toBeTruthy();

    fireEvent.change(screen.getByRole('textbox', { name: 'Type the record name to confirm' }), {
      target: { value: 'Retired Ward' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Review permanent deletion' }));
    fireEvent.click(screen.getByRole('button', { name: 'Delete permanently' }));

    await waitFor(() => expect(onConfirm).toHaveBeenCalledOnce());
  });

  it('requires a reason for reservation and maintenance changes', () => {
    render(
      <WorkflowDialog
        action="reserve"
        kind="bed"
        record={{ code: 'BED-001', name: 'Bed 1', status: 'Active', occupancy: 'Available' }}
        onCancel={vi.fn()}
        onConfirm={vi.fn()}
      />
    );
    expect(screen.getByText('Reason for occupancy change')).toBeTruthy();
  });

  it('confirms cleaning completion without a reason', async () => {
    const onConfirm = vi.fn();
    render(
      <WorkflowDialog
        action="complete-cleaning"
        kind="bed"
        record={{ code: 'BED-001', name: 'Bed 1', status: 'Active', occupancy: 'Cleaning' }}
        onCancel={vi.fn()}
        onConfirm={onConfirm}
      />
    );
    fireEvent.click(screen.getByRole('button', { name: 'Review changes' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm status change' }));
    await waitFor(() => expect(onConfirm).toHaveBeenCalledOnce());
  });

  it('shows an API error and keeps the dialog open', async () => {
    const onConfirm = vi.fn().mockRejectedValue(new Error('Bed is not available for assignment'));
    render(
      <WorkflowDialog
        action="reserve"
        kind="bed"
        record={{ code: 'BED-001', name: 'Bed 1', status: 'Active', occupancy: 'Available' }}
        onCancel={vi.fn()}
        onConfirm={onConfirm}
      />
    );
    fireEvent.change(screen.getAllByRole('textbox')[0], {
      target: { value: 'Scheduled admission' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Review changes' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm status change' }));
    expect(await screen.findByText('Bed is not available for assignment')).toBeTruthy();
  });
});
