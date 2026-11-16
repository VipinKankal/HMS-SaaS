import { MemoryRouter } from 'react-router-dom';
import { apiFetch } from 'src/services/apiClient';
import { it, vi, expect, describe, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';

import NotificationsPage from './NotificationsPage';

vi.mock('src/services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('src/layouts/dashboard', () => ({ DashboardContent: ({ children }) => <main>{children}</main> }));

const pageResponse = (content, totalPages = 1) => ({
  ok: true,
  json: async () => ({ success: true, data: { content, totalPages } }),
});

describe('Hospital Admin NotificationsPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    apiFetch.mockResolvedValue(pageResponse([{
      id: 'notification-1',
      title: 'Branch approved',
      body: 'Your branch is ready.',
      eventType: 'BRANCH_AUTHORIZED',
      readAt: null,
      createdAt: '2026-11-12T10:00:00Z',
      relatedPath: '/hospital-admin',
    }], 2));
  });

  it('loads notifications from the authenticated backend contract', async () => {
    render(<MemoryRouter><NotificationsPage /></MemoryRouter>);

    expect(await screen.findByText('Your branch is ready.')).toBeTruthy();
    expect(apiFetch).toHaveBeenCalledWith('/api/v1/notifications?page=0&size=20&unreadOnly=false');
    expect(screen.getByText('Page 1 of 2')).toBeTruthy();
  });

  it('marks a notification read and refreshes from the backend', async () => {
    apiFetch
      .mockResolvedValueOnce(pageResponse([{
        id: 'notification-1', title: 'Branch approved', body: 'Your branch is ready.',
        eventType: 'BRANCH_AUTHORIZED', readAt: null, createdAt: '2026-11-12T10:00:00Z',
      }]))
      .mockResolvedValueOnce({ ok: true, json: async () => ({ success: true }) })
      .mockResolvedValueOnce(pageResponse([]));
    render(<MemoryRouter><NotificationsPage /></MemoryRouter>);

    await screen.findByText('Your branch is ready.');
    fireEvent.click(screen.getAllByText('Mark as Read').at(-1));
    await waitFor(() => expect(apiFetch).toHaveBeenCalledWith('/api/v1/notifications/notification-1/read', { method: 'POST' }));
    await waitFor(() => expect(apiFetch).toHaveBeenLastCalledWith('/api/v1/notifications?page=0&size=20&unreadOnly=false'));
  });
});
