import { it, vi, expect, describe, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup } from '@testing-library/react';

import WardRoomBedManagement from './WardRoomBedManagement';

describe('WardRoomBedManagement', () => {
  afterEach(cleanup);

  beforeEach(() => {
    vi.clearAllMocks();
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
    expect(screen.queryByText('Facility setup in progress')).toBeNull();
    expect(screen.queryByText('CAPACITY SNAPSHOT')).toBeNull();
    expect(screen.queryByText('Bed occupancy overview')).toBeNull();
  });
});
