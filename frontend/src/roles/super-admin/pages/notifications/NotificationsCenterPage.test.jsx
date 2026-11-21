import { MemoryRouter } from 'react-router-dom';
import { it, vi, expect, describe, beforeEach } from 'vitest';
import { screen, render, waitFor, fireEvent } from '@testing-library/react';

import { apiFetch } from '../../../../services/apiClient';
import { NotificationsCenterPage } from './NotificationsCenterPage';

vi.mock('../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../../layouts/dashboard', () => ({ DashboardContent: ({ children }) => <main>{children}</main> }));
vi.mock('../../../../components/search/PageSearchContext', () => ({ usePageSearch: () => ({ query: '' }) }));
vi.mock('../../../../components/iconify', () => ({ Iconify: () => <span aria-hidden="true" /> }));

const pageResponse = (content, totalPages = 1) => ({
  ok: true,
  json: async () => ({ data: { content, page: 0, size: 20, totalElements: content.length, totalPages } }),
});

describe('NotificationsCenterPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    apiFetch.mockResolvedValue(pageResponse([{
      id: 'notification-1',
      eventType: 'BRANCH_REQUEST',
      body: 'A branch request needs review.',
      status: 'PENDING',
      readAt: null,
      createdAt: '2026-11-11T10:00:00Z',
    }], 2));
  });

  it('uses the paginated notification contract and marks an opened item as read', async () => {
    render(<MemoryRouter><NotificationsCenterPage /></MemoryRouter>);

    expect(await screen.findByText('A branch request needs review.')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledWith('/api/v1/notifications?page=0&size=20&unreadOnly=false');

    fireEvent.click(screen.getByText('A branch request needs review.'));
    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith('/api/v1/notifications/notification-1/read', { method: 'POST' }));
    expect(screen.getByText('Read status: Read')).toBeTruthy();
    expect(screen.getByText('Page 1 of 2')).toBeTruthy();
  });

  it('shows a retry action when the notification API fails', async () => {
    apiFetch.mockRejectedValueOnce(new Error('Notifications unavailable'));
    render(<MemoryRouter><NotificationsCenterPage /></MemoryRouter>);

    expect(await screen.findByText('Notifications unavailable')).toBeTruthy();
    expect(screen.getByText('Retry')).toBeTruthy();
  });
});
