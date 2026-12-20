import { render, screen, cleanup } from '@testing-library/react';
import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';

import { apiFetch } from '../../../../services/apiClient';
import WardRoomBedManagement from './WardRoomBedManagement';

vi.mock('../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));

describe('WardRoomBedManagement', () => {
  afterEach(cleanup);

  beforeEach(() => {
    vi.clearAllMocks();
    apiFetch.mockResolvedValue({
      ok: true,
      json: async () => ({
        success: true,
        data: {
          branchId: 'branch-1',
          setupStatus: 'IN_PROGRESS',
          requirements: [{ key: 'ward', label: 'At least one active ward', count: 1, complete: true }],
          unmetRequirements: [],
          canComplete: true,
        },
      }),
    });
  });

  it('hides the private facility addition card while setup is in progress', async () => {
    render(
      <WardRoomBedManagement
        activeTab="ward"
        setActiveTab={vi.fn()}
        openCreate={vi.fn()}
        wards={[]}
        rooms={[]}
        beds={[]}
        totalBeds={0}
        occupancyCounts={{ Available: 0, Occupied: 0, Reserved: 0, Maintenance: 0, Cleaning: 0 }}
        occupancyOptions={['Available', 'Occupied', 'Reserved', 'Maintenance', 'Cleaning']}
        filteredRows={[]}
        wardCounts={[]}
        currentRows={[]}
        search=""
        setSearch={vi.fn()}
        statusFilter="Active"
        setStatusFilter={vi.fn()}
        occupancyFilter="All occupancy"
        setOccupancyFilter={vi.fn()}
        onSelectRecord={vi.fn()}
        loading={false}
        error=""
        onRetry={vi.fn()}
      />
    );

    expect(await screen.findByText('Live facility inventory')).toBeTruthy();
    expect(screen.queryByText('PRIVATE FACILITY ADDITION')).toBeNull();
    expect(await screen.findByText('Branch setup in progress')).toBeTruthy();
    expect(screen.getByText('Setup completes automatically when all requirements are met.')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Complete Setup' })).toBeNull();
    expect(screen.queryByText('CAPACITY SNAPSHOT')).toBeNull();
    expect(screen.queryByText('Bed occupancy overview')).toBeNull();
  });
});
