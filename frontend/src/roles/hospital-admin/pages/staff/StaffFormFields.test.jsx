import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { StaffFormFields } from './StaffFormFields';

describe('StaffFormFields', () => {
  afterEach(cleanup);

  it('renders each create-only field once with its intended control', () => {
    render(<StaffFormFields mode="create" values={{ roleCode: 'DOCTOR' }} errors={{}} onChange={vi.fn()} />);

    expect(screen.getAllByRole('combobox', { name: 'Gender' })).toHaveLength(1);
    expect(screen.getAllByLabelText('Date of birth')).toHaveLength(1);
    expect(screen.getAllByLabelText('Joining date')).toHaveLength(1);
    expect(screen.getAllByRole('combobox', { name: 'Employment type' })).toHaveLength(1);
    expect(screen.getAllByLabelText('Residential address')).toHaveLength(1);
    expect(screen.queryByLabelText('Address')).toBeNull();
  });
});
