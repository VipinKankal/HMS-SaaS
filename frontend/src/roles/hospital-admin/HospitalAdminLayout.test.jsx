import '@testing-library/jest-dom/vitest';

import { it, vi, expect, describe, afterEach } from 'vitest';
import { Route, Routes, useLocation, MemoryRouter } from 'react-router-dom';
import { render, screen, cleanup, waitFor, fireEvent } from '@testing-library/react';

import HospitalAdminLayout from './HospitalAdminLayout';

vi.mock('./navigation/Sidebar', () => ({
  default: ({ activeModule, selectModule }) => (
    <div>
      <output>Active module: {activeModule}</output>
      <button onClick={() => selectModule('radiology')}>Open Radiology</button>
    </div>
  ),
}));
vi.mock('./layouts/components/Header', () => ({ default: () => null }));
vi.mock('./features/clinical-config/ClinicalConfigPage', () => ({
  ClinicalConfigManagement: ({ module }) => <div>Clinical module: {module}</div>,
}));
vi.mock('./features/notifications/NotificationsDrawer', () => ({
  HospitalAdminNotificationsDrawer: () => null,
}));
vi.mock('../../services/sessionManager', async (importOriginal) => ({
  ...await importOriginal(),
  hasSessionPermission: () => false,
}));
vi.mock('./features/ward-room-bed/services/wardRoomBedApi', () => ({
  listWards: vi.fn().mockResolvedValue([]),
  listRooms: vi.fn().mockResolvedValue([]),
  getBedInventoryOptions: vi.fn().mockResolvedValue({ bedTypes: [] }),
  listBeds: vi.fn().mockResolvedValue([]),
}));

function CurrentPath() {
  const { pathname, search } = useLocation();
  return <output aria-label="Current path">{pathname}{search}</output>;
}

function renderLayout(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/hospital-admin/*" element={<HospitalAdminLayout />} />
      </Routes>
      <CurrentPath />
    </MemoryRouter>,
  );
}

describe('HospitalAdminLayout route state', () => {
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('restores a nested clinical module from the URL', async () => {
    renderLayout('/hospital-admin/laboratory');

    expect(await screen.findByText('Clinical module: laboratory')).toBeInTheDocument();
    expect(screen.getByLabelText('Current path')).toHaveTextContent('/hospital-admin/laboratory');
  });

  it('updates the URL when switching admin modules', async () => {
    renderLayout('/hospital-admin/laboratory');
    fireEvent.click(await screen.findByRole('button', { name: 'Open Radiology' }));

    await waitFor(() => {
      expect(screen.getByLabelText('Current path')).toHaveTextContent('/hospital-admin/radiology');
    });
    expect(screen.getByText('Clinical module: radiology')).toBeInTheDocument();
  });
});
