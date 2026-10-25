import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import BedEditorPage from '../roles/hospital-admin/beds/BedEditorPage';
import BedListPage from '../roles/hospital-admin/beds/BedListPage';
import { bedService } from '../api/bed.api';
import { roomService } from '../api/room.api';
import { EMPTY_BED, bedPayload } from '../roles/hospital-admin/beds/bedValidation';
vi.mock('../shared/hooks/useSession', () => ({
  useSession: () => ({
    branches: [{ id: 'branch-a', name: 'Main Branch' }],
    organization: { id: 'org-a' },
  }),
}));
vi.mock('../api/bed.api', () => ({
  bedService: {
    options: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    list: vi.fn(),
    get: vi.fn(),
    completeCleaning: vi.fn(),
  },
}));
vi.mock('../api/room.api', () => ({ roomService: { wards: vi.fn(), list: vi.fn() } }));
vi.mock('react-hot-toast', () => ({ default: { success: vi.fn() } }));
const options = {
  bedTypes: [{ code: 'CONFIGURED_TYPE', label: 'Configured Bed Type' }],
  eligibility: [
    { code: 'ANY', label: 'Any patient' },
    { code: 'FEMALE', label: 'Female only' },
  ],
  equipment: [
    { code: 'OXYGEN', label: 'Oxygen Point' },
    { code: 'MONITOR', label: 'Configured Monitor' },
  ],
  initialStatuses: [
    { code: 'AVAILABLE', label: 'Available' },
    { code: 'MAINTENANCE', label: 'Maintenance' },
  ],
  availabilityStatuses: ['AVAILABLE', 'MAINTENANCE', 'OCCUPIED', 'RESERVED', 'CLEANING'],
};
let client;
beforeEach(() => {
  vi.clearAllMocks();
  client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  bedService.options.mockResolvedValue(options);
  bedService.create.mockResolvedValue({ id: 'bed-a' });
  bedService.list.mockResolvedValue({ content: [], totalPages: 0 });
  roomService.wards.mockResolvedValue({
    content: [
      { id: 'ward-a', name: 'East Ward', code: 'EW' },
      { id: 'ward-b', name: 'West Ward', code: 'WW' },
    ],
    totalPages: 1,
  });
  roomService.list.mockImplementation(async ({ wardId }) => ({
    content: [
      {
        id: `room-${wardId}`,
        wardId,
        roomNumber: wardId === 'ward-a' ? '101' : '201',
        roomName: 'East Wing',
        capacity: 2,
        actualBedCount: 0,
        eligibility: 'ANY',
      },
    ],
    totalPages: 1,
  }));
});
function show(path = '/hospital-admin/beds/new') {
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="/hospital-admin/beds/new" element={<BedEditorPage />} />
          <Route path="/hospital-admin/beds" element={<BedListPage />} />
          <Route path="/hospital-admin/beds/:id" element={<BedEditorPage readOnly />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}
async function fill(mode = 'room') {
  await screen.findByRole('option', { name: 'Configured Bed Type' });
  fireEvent.change(screen.getByLabelText('Select Ward *'), { target: { value: 'ward-a' } });
  if (mode === 'room') {
    await screen.findByRole('option', { name: /101 - East Wing/ });
    fireEvent.change(screen.getByLabelText('Select Room *'), { target: { value: 'room-ward-a' } });
  } else fireEvent.click(screen.getByLabelText('Directly inside Ward (No Room)'));
  fireEvent.change(screen.getByLabelText('Bed Number *'), { target: { value: ' B-101 ' } });
  fireEvent.change(screen.getByLabelText('Bed Type *'), { target: { value: 'CONFIGURED_TYPE' } });
  fireEvent.click(screen.getByLabelText('Oxygen Point'));
}
describe('Create Bed and inventory', () => {
  it('loads all backend dropdowns, read-only branch and active default', async () => {
    show();
    await screen.findByRole('option', { name: 'Configured Bed Type' });
    expect(screen.getByLabelText('Assigned Branch')).toHaveAttribute('readonly');
    expect(screen.getByLabelText('Assigned Branch')).toHaveValue('Main Branch');
    expect(screen.getByRole('option', { name: 'Female only' })).toBeInTheDocument();
    expect(screen.getByLabelText('Configured Monitor')).toBeInTheDocument();
    expect(bedService.options).toHaveBeenCalled();
    expect(roomService.wards).toHaveBeenCalled();
    expect(screen.getByLabelText('Active Bed')).toBeChecked();
  });
  it('filters Rooms by actual Ward id', async () => {
    show();
    await fill();
    expect(roomService.list).toHaveBeenCalledWith({
      wardId: 'ward-a',
      status: 'ACTIVE',
      page: 0,
      size: 100,
    });
    expect(screen.getByLabelText('Select Room *')).toHaveValue('room-ward-a');
  });
  it('clears Room when Ward changes', async () => {
    show();
    await fill();
    fireEvent.change(screen.getByLabelText('Select Ward *'), { target: { value: 'ward-b' } });
    await screen.findByRole('option', { name: /201 - East Wing/ });
    expect(screen.getByLabelText('Select Room *')).toHaveValue('');
  });
  it('hides Room and submits null instead of a stale id for Direct Ward', async () => {
    show();
    await fill();
    fireEvent.click(screen.getByLabelText('Directly inside Ward (No Room)'));
    expect(screen.queryByLabelText('Select Room *')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Save Bed' }));
    await waitFor(() => expect(bedService.create).toHaveBeenCalled());
    expect(bedService.create.mock.calls[0][0]).toMatchObject({ roomId: null, wardId: 'ward-a' });
  });
  it('saves Room placement and invalidates inventory and IPD queries', async () => {
    show();
    const invalidate = vi.spyOn(client, 'invalidateQueries');
    await fill();
    fireEvent.click(screen.getByRole('button', { name: 'Save Bed' }));
    await screen.findByRole('heading', { name: /Ward & Bed Management - Beds/ });
    expect(bedService.create).toHaveBeenCalledWith(
      expect.objectContaining({
        roomId: 'room-ward-a',
        wardId: 'ward-a',
        bedNumber: 'B-101',
        bedType: 'CONFIGURED_TYPE',
        equipment: ['OXYGEN'],
        status: 'AVAILABLE',
        active: true,
      }),
    );
    expect(bedService.create.mock.calls[0][0]).not.toHaveProperty('branchId');
    for (const key of [
      ['hospital-admin', 'beds'],
      ['hospital-admin', 'rooms'],
      ['receptionist', 'ipd'],
    ])
      expect(invalidate).toHaveBeenCalledWith({ queryKey: key });
    expect(bedService.list).toHaveBeenCalled();
  });
  it('offers only backend initial statuses', async () => {
    show();
    await fill('ward');
    const select = screen.getByLabelText('Initial Bed Status *');
    expect([...select.options].map((o) => o.value)).toEqual(['AVAILABLE', 'MAINTENANCE']);
    expect(select).toHaveValue('AVAILABLE');
  });
  it.each(['Duplicate Bed Number', 'Forbidden', 'Session expired', 'Network unavailable'])(
    'retains form values on failure: %s',
    async (message) => {
      bedService.create.mockRejectedValue(new Error(message));
      show();
      await fill('ward');
      fireEvent.click(screen.getByRole('button', { name: 'Save Bed' }));
      expect(await screen.findByRole('alert')).toHaveTextContent(message);
      expect(screen.getByLabelText('Bed Number *')).toHaveValue(' B-101 ');
      expect(bedService.create).toHaveBeenCalledTimes(1);
    },
  );
  it('prevents duplicate submissions', async () => {
    bedService.create.mockReturnValue(new Promise(() => {}));
    show();
    await fill('ward');
    const button = screen.getByRole('button', { name: 'Save Bed' });
    fireEvent.click(button);
    fireEvent.click(button);
    await waitFor(() => expect(bedService.create).toHaveBeenCalledTimes(1));
    expect(screen.getByRole('button', { name: 'Saving...' })).toBeDisabled();
  });
  it('handles empty Wards', async () => {
    roomService.wards.mockResolvedValue({ content: [], totalPages: 0 });
    show();
    await screen.findByText('No active Wards are available in this branch.');
    expect(screen.queryByRole('button', { name: 'Save Bed' })).not.toBeInTheDocument();
  });
  it('handles options API failure', async () => {
    bedService.options.mockRejectedValue(new Error('Options unavailable'));
    show();
    expect(await screen.findByRole('alert')).toHaveTextContent('Options unavailable');
  });
  it('disables full Rooms and Rooms without configured capacity', async () => {
    roomService.list.mockResolvedValue({
      content: [
        { id: 'full', roomNumber: 'Full', capacity: 1, actualBedCount: 1 },
        { id: 'missing', roomNumber: 'Missing', capacity: null, actualBedCount: 0 },
      ],
      totalPages: 1,
    });
    show();
    await screen.findByRole('option', { name: 'Configured Bed Type' });
    fireEvent.change(screen.getByLabelText('Select Ward *'), { target: { value: 'ward-a' } });
    expect(await screen.findByRole('option', { name: /Full/ })).toBeDisabled();
    expect(screen.getByRole('option', { name: /Capacity not configured/ })).toBeDisabled();
  });
  it('sends server-side list filters', async () => {
    show('/hospital-admin/beds');
    await screen.findByText('No Beds match these filters.');
    fireEvent.change(screen.getByLabelText('Search Bed Number'), { target: { value: 'B1' } });
    fireEvent.change(screen.getByLabelText('Filter Active Status'), { target: { value: 'false' } });
    await waitFor(() =>
      expect(bedService.list).toHaveBeenLastCalledWith(
        expect.objectContaining({ search: 'B1', active: 'false', page: 0, size: 20 }),
      ),
    );
  });
  it('validates placement, number, type and equipment against the backend options', () => {
    expect(() => bedPayload(EMPTY_BED, options)).toThrow(/Ward/);
    const form = {
      ...EMPTY_BED,
      placement: 'ward',
      wardId: 'ward-a',
      bedNumber: 'B1',
      bedType: 'CONFIGURED_TYPE',
    };
    expect(() => bedPayload({ ...form, placement: 'room' }, options)).toThrow(/Room/);
    expect(() => bedPayload({ ...form, bedNumber: '<B1>' }, options)).toThrow(/Bed Number/);
    expect(() => bedPayload({ ...form, bedType: 'UNKNOWN' }, options)).toThrow(/Bed Type/);
    expect(() => bedPayload({ ...form, equipment: ['UNKNOWN'] }, options)).toThrow(/Equipment/);
    expect(
      bedPayload({ ...form, roomId: 'stale', updatedAt: '2026-10-24T10:00:00Z' }, options),
    ).toMatchObject({ roomId: null, expectedUpdatedAt: '2026-10-24T10:00:00Z' });
  });
});
