import { it, expect, describe } from 'vitest';

import { summarizeActiveBedOccupancy } from './ward-room-bed-data';

describe('summarizeActiveBedOccupancy', () => {
  it('counts only active beds and calculates percentages against active capacity', () => {
    const summary = summarizeActiveBedOccupancy([
      { status: 'Active', occupancy: 'Available' },
      { status: 'Active', occupancy: 'Occupied' },
      { status: 'Active', occupancy: 'Cleaning' },
      { status: 'Inactive', occupancy: 'Available' },
    ]);

    expect(summary).toEqual({
      totalBeds: 3,
      occupancyCounts: {
        Available: 1,
        Occupied: 1,
        Reserved: 0,
        Maintenance: 0,
        Cleaning: 1,
      },
      percentages: {
        Available: 33.3,
        Occupied: 33.3,
        Reserved: 0,
        Maintenance: 0,
        Cleaning: 33.3,
      },
    });
  });

  it('returns zero percentages when there are no active beds', () => {
    const summary = summarizeActiveBedOccupancy([{ status: 'Inactive', occupancy: 'Available' }]);

    expect(summary.totalBeds).toBe(0);
    expect(Object.values(summary.percentages)).toEqual([0, 0, 0, 0, 0]);
  });
});
