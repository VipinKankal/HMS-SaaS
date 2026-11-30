import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, waitFor, cleanup, fireEvent } from '@testing-library/react';

import PopupFilterMenu from './PopupFilterMenu';

afterEach(cleanup);

describe('PopupFilterMenu', () => {
  it('updates the selected filter from its menu', async () => {
    const onChange = vi.fn();

    render(
      <PopupFilterMenu
        label="Status"
        value="all"
        onChange={onChange}
        options={[
          { value: 'all', label: 'All statuses' },
          { value: 'active', label: 'Active' },
        ]}
      />
    );

    fireEvent.click(screen.getByRole('button', { name: 'Status: All statuses' }));
    fireEvent.click(await screen.findByRole('menuitem', { name: 'Active' }));

    expect(onChange).toHaveBeenCalledWith('active');
    await waitFor(() => expect(screen.queryByRole('menu')).toBeNull());
  });

  it('renders the popup inside an enclosing modal dialog', async () => {
    render(
      <dialog open>
        <PopupFilterMenu
          label="Status"
          value="all"
          onChange={vi.fn()}
          options={[{ value: 'all', label: 'All statuses' }]}
        />
      </dialog>
    );

    fireEvent.click(screen.getByRole('button', { name: 'Status: All statuses' }));

    expect(await screen.findByRole('menu')).toBeTruthy();
    expect(screen.getByRole('menu').closest('dialog')).toBe(screen.getByRole('dialog'));
  });
});
