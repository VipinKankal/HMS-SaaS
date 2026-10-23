import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { clearSession, setAuthenticatedSession } from '../auth/session';
import NotificationBell from '../shared/notifications/NotificationBell';
import { notificationApi } from '../api/notification.api';

vi.mock('../api/notification.api', () => ({
  notificationApi: {
    list: vi.fn(), unreadCount: vi.fn(), markRead: vi.fn(), markAllRead: vi.fn(), clearAll: vi.fn(),
  },
}));

describe('shared notification bell', () => {
  let client;
  beforeEach(() => {
    vi.clearAllMocks();
    clearSession();
    setAuthenticatedSession({
      accessToken: 'access', refreshToken: 'refresh',
      user: { id: 'user-1', roles: ['DOCTOR'] },
      organization: { id: 'org-1' },
    });
    client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    notificationApi.unreadCount.mockResolvedValue(125);
    notificationApi.list.mockResolvedValue({ content: [{ id: 'n-1', title: 'New appointment', body: 'Review the assigned appointment.', eventType: 'APPOINTMENT_ASSIGNED', createdAt: '2026-10-23T10:00:00Z', readAt: null }], totalElements: 1 });
    notificationApi.markRead.mockResolvedValue({});
  });
  afterEach(() => { cleanup(); client.clear(); clearSession(); });

  it('uses the backend count, caps the badge, and presents notification details', async () => {
    render(<QueryClientProvider client={client}><MemoryRouter><NotificationBell inboxPath="/staff/notifications"/></MemoryRouter></QueryClientProvider>);
    expect(await screen.findByText('99+')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Notifications, 125 unread' }));
    expect(await screen.findByText('New appointment')).toBeInTheDocument();
    expect(screen.getByText('Review the assigned appointment.')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Mark as read' }));
    await waitFor(() => expect(notificationApi.markRead.mock.calls[0]?.[0]).toBe('n-1'));
  });

  it('closes the dropdown on Escape and returns focus to the bell', async () => {
    render(<QueryClientProvider client={client}><MemoryRouter><NotificationBell inboxPath="/staff/notifications"/></MemoryRouter></QueryClientProvider>);
    const bell = await screen.findByRole('button', { name: 'Notifications, 125 unread' });
    fireEvent.click(bell);
    expect(await screen.findByRole('dialog', { name: 'Notifications' })).toBeInTheDocument();

    fireEvent.keyDown(window, { key: 'Escape' });

    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Notifications' })).not.toBeInTheDocument());
    expect(bell).toHaveFocus();
  });
});
