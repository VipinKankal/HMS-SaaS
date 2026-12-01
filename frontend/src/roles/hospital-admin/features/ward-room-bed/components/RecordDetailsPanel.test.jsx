import { it, vi, expect, describe, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent } from '@testing-library/react';

import { RecordDetailsPanel } from './RecordDetailsPanel';

afterEach(cleanup);

describe('RecordDetailsPanel', () => {
  it('offers permanent deletion only for archived records', () => {
    const onStatus = vi.fn();
    const onHardDelete = vi.fn();
    render(
      <RecordDetailsPanel
        kind="ward"
        record={{
          id: 'ward-1',
          code: 'WARD-001',
          name: 'Retired Ward',
          type: 'General Ward',
          status: 'Archived',
        }}
        wards={[]}
        rooms={[]}
        beds={[]}
        onClose={vi.fn()}
        onEdit={vi.fn()}
        onStatus={onStatus}
        onRemove={vi.fn()}
        onHardDelete={onHardDelete}
      />
    );

    expect(screen.queryByRole('button', { name: /^Edit/ })).toBeNull();
    expect(screen.queryByRole('button', { name: /^Archive/ })).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: /Delete permanently/ }));
    expect(onHardDelete).toHaveBeenCalledOnce();
    fireEvent.click(screen.getByRole('button', { name: /Reactivate/ }));
    expect(onStatus).toHaveBeenCalledOnce();
  });

  it('does not offer permanent deletion for an active record', () => {
    render(
      <RecordDetailsPanel
        kind="bed"
        record={{
          id: 'bed-1',
          code: 'BED-001',
          name: 'Bed 1',
          type: 'STANDARD',
          status: 'Active',
          occupancy: 'Available',
        }}
        wards={[]}
        rooms={[]}
        beds={[]}
        onClose={vi.fn()}
        onEdit={vi.fn()}
        onStatus={vi.fn()}
        onRemove={vi.fn()}
        onHardDelete={vi.fn()}
      />
    );

    expect(screen.queryByRole('button', { name: /Delete permanently/ })).toBeNull();
  });

  it.each([
    ['Available', 'Reserve Bed'],
    ['Reserved', 'Release Reservation'],
    ['Maintenance', 'Complete Maintenance'],
    ['Cleaning', 'Complete Cleaning'],
  ])('shows the valid occupancy action for %s beds', (occupancy, actionName) => {
    render(
      <RecordDetailsPanel
        kind="bed"
        record={{
          id: 'bed-1',
          code: 'BED-001',
          name: 'Bed 1',
          type: 'STANDARD',
          status: 'Active',
          occupancy,
        }}
        wards={[]}
        rooms={[]}
        beds={[]}
        onClose={vi.fn()}
        onEdit={vi.fn()}
        onStatus={vi.fn()}
        onRemove={vi.fn()}
        onHardDelete={vi.fn()}
        onOccupancyAction={vi.fn()}
      />
    );
    expect(screen.getByRole('button', { name: new RegExp(actionName) })).toBeTruthy();
  });

  it('does not offer reservation or maintenance actions for occupied or inactive beds', () => {
    const onOccupancyAction = vi.fn();
    render(
      <RecordDetailsPanel
        kind="bed"
        record={{
          id: 'bed-1',
          code: 'BED-001',
          name: 'Bed 1',
          type: 'STANDARD',
          status: 'Inactive',
          occupancy: 'Occupied',
        }}
        wards={[]}
        rooms={[]}
        beds={[]}
        onClose={vi.fn()}
        onEdit={vi.fn()}
        onStatus={vi.fn()}
        onRemove={vi.fn()}
        onHardDelete={vi.fn()}
        onOccupancyAction={onOccupancyAction}
      />
    );
    expect(screen.queryByRole('button', { name: /Reserve Bed/ })).toBeNull();
    expect(screen.queryByRole('button', { name: /Maintenance/ })).toBeNull();
  });
});
