import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import RoomEditorPage from '../roles/hospital-admin/rooms/RoomEditorPage';
import RoomListPage from '../roles/hospital-admin/rooms/RoomListPage';
import { roomService } from '../api/room.api';
import { EMPTY_ROOM, roomPayload } from '../roles/hospital-admin/rooms/roomValidation';
vi.mock('../shared/hooks/useSession', () => ({
  useSession: () => ({
    branches: [{ id: 'branch-a', name: 'Main Branch' }],
    organization: { id: 'org-a' },
  }),
}));
vi.mock('../api/room.api', () => ({
  roomService: { wards: vi.fn(), create: vi.fn(), list: vi.fn() },
}));
vi.mock('react-hot-toast', () => ({ default: { success: vi.fn() } }));
let client;
beforeEach(() => {
  vi.clearAllMocks();
  client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  roomService.wards.mockResolvedValue({
    content: [{ id: 'ward-a', name: 'East Ward', code: 'EW' }],
    totalPages: 1,
  });
  roomService.create.mockResolvedValue({ id: 'room-a' });
  roomService.list.mockResolvedValue({ content: [], totalPages: 0 });
});
function show() {
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={['/hospital-admin/rooms/new']}>
        <Routes>
          <Route path="/hospital-admin/rooms/new" element={<RoomEditorPage />} />
          <Route path="/hospital-admin/rooms" element={<RoomListPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}
async function fill() {
  await screen.findByRole('option', { name: 'East Ward (EW)' });
  fireEvent.change(screen.getByLabelText(/Select Ward/), { target: { value: 'ward-a' } });
  fireEvent.change(screen.getByLabelText(/Room Number/), { target: { value: ' 101 ' } });
  fireEvent.change(screen.getByLabelText(/Room Category/), { target: { value: 'ICU' } });
  fireEvent.change(screen.getByLabelText(/Floor \/ Location/), {
    target: { value: 'First Floor' },
  });
  fireEvent.change(screen.getByLabelText(/Bed Capacity/), { target: { value: '2' } });
  fireEvent.click(screen.getByLabelText('Oxygen Point'));
}
describe('Create Room', () => {
  it('loads the page with a read-only authenticated branch and actual ward options', async () => {
    show();
    await screen.findByRole('option', { name: 'East Ward (EW)' });
    expect(screen.getByLabelText('Assigned Branch')).toHaveValue('Main Branch');
    expect(screen.getByLabelText('Assigned Branch')).toHaveAttribute('readonly');
    expect(roomService.wards).toHaveBeenCalledWith({ page: 0, size: 100 });
  });
  it('saves selected category and facilities without a submitted branch, then refreshes the list', async () => {
    show();
    const invalidate = vi.spyOn(client, 'invalidateQueries');
    await fill();
    fireEvent.click(screen.getByRole('button', { name: 'Save Room' }));
    await screen.findByRole('heading', { name: /Ward & Bed Management/ });
    expect(roomService.create).toHaveBeenCalledWith(
      expect.objectContaining({
        roomNumber: '101',
        wardId: 'ward-a',
        roomType: 'ICU',
        facilities: 'OXYGEN',
        capacity: 2,
      }),
    );
    expect(roomService.create.mock.calls[0][0]).not.toHaveProperty('branchId');
    expect(invalidate).toHaveBeenCalled();
    await waitFor(() => expect(roomService.list).toHaveBeenCalled());
  });
  it.each([
    'This room number already exists in the selected ward.',
    'You do not have access to perform this action.',
  ])('retains form and displays backend failure: %s', async (message) => {
    roomService.create.mockRejectedValue(new Error(message));
    show();
    await fill();
    fireEvent.click(screen.getByRole('button', { name: 'Save Room' }));
    await screen.findByRole('alert');
    expect(screen.getByRole('alert')).toHaveTextContent(message);
    expect(screen.getByLabelText(/Room Number/)).toHaveValue(' 101 ');
  });
  it('prevents duplicate submissions while saving', async () => {
    roomService.create.mockReturnValue(new Promise(() => {}));
    show();
    await fill();
    const button = screen.getByRole('button', { name: 'Save Room' });
    fireEvent.click(button);
    fireEvent.click(button);
    await waitFor(() => expect(roomService.create).toHaveBeenCalledTimes(1));
    expect(screen.getByRole('button', { name: /Saving/ })).toBeDisabled();
  });
  it('shows empty wards and prevents submission', async () => {
    roomService.wards.mockResolvedValue({ content: [], totalPages: 0 });
    show();
    await screen.findByText(/No active wards/);
    expect(screen.queryByRole('button', { name: 'Save Room' })).not.toBeInTheDocument();
  });
  it('shows a ward network error with retry', async () => {
    roomService.wards.mockRejectedValue(new Error('Network unavailable'));
    show();
    await screen.findByRole('alert');
    expect(screen.getByRole('alert')).toHaveTextContent('Network unavailable');
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument();
  });
  it.each(['', '0', '-1', '1.5', '2147483648'])('rejects invalid capacity %s', (capacity) => {
    expect(() =>
      roomPayload({
        ...EMPTY_ROOM,
        wardId: 'a',
        roomNumber: '101',
        roomType: 'GENERAL',
        location: 'Ground',
        capacity,
      }),
    ).toThrow();
  });
  it('includes the loaded timestamp when saving edits', () => {
    const payload = roomPayload({
      ...EMPTY_ROOM,
      wardId: 'a',
      roomNumber: '101',
      roomType: 'GENERAL',
      location: 'Ground',
      capacity: 1,
      updatedAt: '2026-10-24T10:00:00Z',
    });
    expect(payload.expectedUpdatedAt).toBe('2026-10-24T10:00:00Z');
  });
  it('rejects missing required fields and invalid room characters', () => {
    expect(() => roomPayload(EMPTY_ROOM)).toThrow(/required/);
    expect(() =>
      roomPayload({
        ...EMPTY_ROOM,
        wardId: 'a',
        roomNumber: '<x>',
        roomType: 'GENERAL',
        location: 'Ground',
        capacity: 1,
      }),
    ).toThrow(/letters/);
  });
});
