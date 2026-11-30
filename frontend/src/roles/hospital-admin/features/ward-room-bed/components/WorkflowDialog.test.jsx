import { it, vi, expect, describe } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';

import { WorkflowDialog } from './WorkflowDialog';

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
});
