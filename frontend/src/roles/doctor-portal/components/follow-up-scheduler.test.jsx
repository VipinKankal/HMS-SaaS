import '@testing-library/jest-dom/vitest';

import { it, vi, expect, afterEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import FollowUpScheduler from './follow-up-scheduler';

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

it('disables weekend dates while keeping weekdays selectable', () => {
  vi.useFakeTimers();
  vi.setSystemTime(new Date('2026-06-15T10:00:00'));

  render(<FollowUpScheduler date="2026-07-06" time="10:00" />);

  expect(screen.getByRole('button', { name: 'Saturday, July 4, 2026' })).toBeDisabled();
  expect(screen.getByRole('button', { name: 'Sunday, July 5, 2026' })).toBeDisabled();
  expect(screen.getByRole('button', { name: 'Monday, July 6, 2026' })).toBeEnabled();
});
