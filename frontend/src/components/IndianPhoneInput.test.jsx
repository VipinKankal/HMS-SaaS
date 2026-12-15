import { it, vi, expect, describe } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';

import { IndianPhoneInput } from './IndianPhoneInput';

describe('IndianPhoneInput', () => {
  it('shows a fixed +91 prefix and reports only the local 10 digits', () => {
    const onChange = vi.fn((event) => event.target.value);
    render(<IndianPhoneInput aria-label="Mobile number" value="" onChange={onChange} />);

    fireEvent.change(screen.getByLabelText('Mobile number'), {
      target: { value: '+91 98765 43210' },
    });

    expect(screen.getByText('+91')).toBeTruthy();
    expect(onChange.mock.results[0].value).toBe('9876543210');
  });
});
