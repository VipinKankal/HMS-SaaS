import { fireEvent, render, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import WardRoomTable from './WardRoomTable';

describe('WardRoomTable', () => {
  it('nests each Room and its individual Beds under a collapsed Ward summary', () => {
    const records = [
      { kind: 'IPD_WARD', serviceId: 'ward-1', code: 'WARD-1', name: 'Demo Ward 1' },
      {
        kind: 'IPD_ROOM',
        serviceId: 'room-1',
        wardId: 'ward-1',
        code: 'ROOM-1',
        name: 'Demo Room 101',
      },
      {
        kind: 'IPD_BED',
        serviceId: 'bed-1',
        wardId: 'ward-1',
        roomId: 'room-1',
        code: 'BED-1',
        name: 'Bed 101-A',
      },
      {
        kind: 'IPD_ROOM',
        serviceId: 'room-2',
        wardId: 'ward-1',
        code: 'ROOM-2',
        name: 'Demo Room 102',
      },
      {
        kind: 'IPD_BED',
        serviceId: 'bed-2',
        wardId: 'ward-1',
        roomId: 'room-2',
        code: 'BED-2',
        name: 'Bed 102-A',
      },
    ];
    const renderRow = (record, options = {}) => (
      <tr key={record.code} className={`depth-${options.depth || 0}`}>
        <td>
          {record.name}
          {options.isWardSummary && (
            <button
              aria-label={`${options.expanded ? 'Collapse' : 'Expand'} rooms and beds for Demo Ward 1`}
              onClick={options.onToggle}
            >
              Expand
            </button>
          )}
        </td>
      </tr>
    );

    render(<table><WardRoomTable records={records} renderRow={renderRow} /></table>);

    const table = screen.getByRole('table');
    expect(within(table).getByText('Demo Ward 1')).toBeTruthy();
    expect(within(table).queryByText('Demo Room 101')).toBeNull();
    expect(within(table).queryByText('Bed 101-A')).toBeNull();

    fireEvent.click(screen.getByRole('button', { name: 'Expand rooms and beds for Demo Ward 1' }));

    expect(within(table).getByText('Demo Room 101')).toBeTruthy();
    expect(within(table).getByText('Demo Room 102')).toBeTruthy();
    expect(within(table).getByText('Bed 101-A')).toBeTruthy();
    expect(within(table).getByText('Bed 102-A')).toBeTruthy();
    expect(within(table).getAllByRole('row').map((row) => row.className)).toEqual([
      'depth-0',
      'depth-1',
      'depth-2',
      'depth-1',
      'depth-2',
    ]);
  });
});
