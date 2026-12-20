import { it, expect, describe } from 'vitest';
import { render, screen } from '@testing-library/react';

import WardRoomBedDetails from './WardRoomBedDetails';

describe('WardRoomBedDetails', () => {
  it('distinguishes setup, Bed operation, and effective pricing readiness', () => {
    render(
      <WardRoomBedDetails
        record={{
          kind: 'IPD_BED',
          category: 'STANDARD',
          setupStatus: 'SETUP_COMPLETED',
          wardName: 'Demo Ward 1',
          roomNumber: '101',
          roomCategory: 'GENERAL',
          operationalStatus: 'AVAILABLE',
          inventoryStatus: 'AVAILABLE',
          pricingReadiness: 'PRICE_READY',
          price: 199,
          currentVersionId: 'ward-price-1',
          version: 'V1',
          priceLabel: 'Covered by ward pricing',
          status: 'Priced',
        }}
        branch="Gajanan Hospital"
        formatPrice={() => 'Not configured'}
      />
    );

    expect(screen.getByText('Price ready')).toBeTruthy();
    expect(screen.getByText('Covered by ward pricing')).toBeTruthy();
    expect(screen.getByText('SETUP_COMPLETED')).toBeTruthy();
    expect(screen.getByText('AVAILABLE')).toBeTruthy();
    expect(screen.getByText('Pricing readiness')).toBeTruthy();
    expect(screen.getByText('V1')).toBeTruthy();
    expect(screen.getByText('Bed configuration')).toBeTruthy();
    expect(screen.getByText('Room', { selector: 'span' })).toBeTruthy();
    expect(screen.getByText('101')).toBeTruthy();
    expect(screen.getByText('Room category', { selector: 'span' })).toBeTruthy();
    expect(screen.getByText('GENERAL')).toBeTruthy();
    expect(screen.getByText('Bed availability')).toBeTruthy();
    expect(screen.queryByText('Not configured')).toBeNull();
  });
});
