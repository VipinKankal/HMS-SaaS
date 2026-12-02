import { it, vi, expect, describe, beforeEach } from 'vitest';

vi.mock('./apiClient', () => ({ apiRequest: vi.fn() }));

import { apiRequest } from './apiClient';
import { wardRoomBedApi } from './wardRoomBedApi';

describe('wardRoomBedApi', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads all three IPD inventory catalogs and maps backend pricing state', async () => {
    apiRequest.mockImplementation(async (path) => {
      if (path.endsWith('/branches')) {
        return { success: true, data: [{ id: 'branch-1', name: 'Main Branch' }] };
      }

      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      return {
        success: true,
        data: {
          items: [
            {
              service_id: `${kind}-1`,
              kind,
              branch_id: 'branch-1',
              branch_name: 'Main Branch',
              name: `${kind} example`,
              code: `${kind}-CODE`,
              category: 'General',
              inventory_status: 'ACTIVE',
              pricing_status: kind === 'IPD_BED' ? 'PRICING_REQUIRED' : 'CONFIGURED',
              current_price: kind === 'IPD_BED' ? null : 1250,
              currency_code: 'INR',
              base_version_id: kind === 'IPD_WARD' ? 'version-1' : null,
              version_number: kind === 'IPD_WARD' ? 3 : null,
              current_version_id: kind === 'IPD_WARD' ? 'version-1' : null,
            },
          ],
          totalElements: 1,
        },
      };
    });

    const records = await wardRoomBedApi.list('branch-1');

    expect(apiRequest).toHaveBeenCalledTimes(3);
    expect(records.map((record) => record.kind)).toEqual(['IPD_WARD', 'IPD_ROOM', 'IPD_BED']);
    expect(records[0]).toMatchObject({
      serviceId: 'IPD_WARD-1',
      price: 1250,
      version: 'V3',
      status: 'Priced',
      baseVersionId: 'version-1',
    });
    expect(records[2]).toMatchObject({
      price: null,
      status: 'Unpriced',
      pricingReadiness: 'PRICE_PENDING',
    });
  });

  it('adds room and bed totals to each ward record', async () => {
    apiRequest.mockImplementation(async (path) => {
      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      const itemsByKind = {
        IPD_WARD: [{ service_id: 'ward-1', kind: 'IPD_WARD', ward_id: 'ward-1' }],
        IPD_ROOM: [
          {
            service_id: 'room-1',
            kind: 'IPD_ROOM',
            ward_id: 'ward-1',
            ward_name: 'Ward 028',
            room_number: 'Room 1',
          },
          {
            service_id: 'room-2',
            kind: 'IPD_ROOM',
            ward_id: 'ward-1',
            ward_name: 'Ward 028',
            room_number: 'Room 2',
          },
        ],
        IPD_BED: Array.from({ length: 10 }, (_, index) => ({
          service_id: `bed-${index + 1}`,
          kind: 'IPD_BED',
          ward_id: 'ward-1',
          room_id: 'room-1',
          ward_name: 'Ward 028',
          room_number: 'Room 1',
        })),
      };
      const items = itemsByKind[kind];
      return { success: true, data: { items, totalElements: items.length } };
    });

    const records = await wardRoomBedApi.list('branch-1');

    expect(records.find((record) => record.kind === 'IPD_WARD')).toMatchObject({
      roomCount: 2,
      bedCount: 10,
    });
    expect(records.filter((record) => record.kind === 'IPD_BED')).toHaveLength(10);
    expect(records.find((record) => record.kind === 'IPD_ROOM' && record.serviceId === 'room-1'))
      .toMatchObject({ bedCount: 10 });
    expect(records.find((record) => record.kind === 'IPD_BED')).toMatchObject({
      wardName: 'Ward 028',
      roomNumber: 'Room 1',
      roomId: 'room-1',
    });
  });

  it('marks a category-priced bed as ready and requests category price history', async () => {
    apiRequest.mockImplementation(async (path) => {
      if (path.includes('/history?')) return { success: true, data: { items: [] } };
      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      const item = {
        service_id: `${kind}-1`,
        kind,
        branch_id: 'branch-1',
        name: `${kind} example`,
        code: `${kind}-CODE`,
        category: 'STANDARD',
        setup_status: 'SETUP_COMPLETED',
        inventory_status: 'ACTIVE',
        pricing_status: kind === 'IPD_BED' ? 'CONFIGURED' : 'PRICING_REQUIRED',
        applicable_price: kind === 'IPD_BED' ? 1250 : null,
        applicable_price_kind: kind === 'IPD_BED' ? 'IPD_BED' : null,
        applicable_category_pricing: kind === 'IPD_BED',
        applicable_price_version_id: kind === 'IPD_BED' ? 'category-version' : null,
        category_base_version_id: kind === 'IPD_BED' ? 'category-version' : null,
        bed_category_key: kind === 'IPD_BED' ? 'branch-1:ward-1:GENERAL:STANDARD' : null,
      };
      return { success: true, data: { items: [item], totalElements: 1 } };
    });

    const records = await wardRoomBedApi.list('branch-1');
    const bed = records.find((item) => item.kind === 'IPD_BED');
    expect(bed).toMatchObject({
      price: 1250,
      status: 'Priced',
      categoryPricing: true,
      categoryBaseVersionId: 'category-version',
      categoryKey: 'branch-1:ward-1:GENERAL:STANDARD',
      roomCategory: 'GENERAL',
      currentVersionId: 'category-version',
      pricingReadiness: 'PRICE_READY',
      setupStatus: 'SETUP_COMPLETED',
    });

    await wardRoomBedApi.history('branch-1', bed);
    expect(apiRequest).toHaveBeenLastCalledWith(
      expect.stringContaining('categoryPricing=true')
    );
  });

  it('preserves individual Beds and their Room IDs when a category price is shared', async () => {
    apiRequest.mockImplementation(async (path) => {
      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      const itemsByKind = {
        IPD_WARD: [],
        IPD_ROOM: [],
        IPD_BED: [
          {
            service_id: 'bed-1',
            kind,
            ward_id: 'ward-1',
            ward_name: 'General Ward',
            room_id: 'room-1',
            room_number: '101',
            name: 'Bed 101-A',
            code: 'BED001',
            category: 'STANDARD',
            bed_category_key: 'branch-1:ward-1:STANDARD',
            inventory_status: 'AVAILABLE',
            pricing_status: 'CONFIGURED',
            applicable_price: 1500,
            applicable_price_kind: 'IPD_BED',
            applicable_price_version_id: 'category-version',
            version_number: 1,
            applicable_category_pricing: true,
          },
          {
            service_id: 'bed-2',
            kind,
            ward_id: 'ward-1',
            ward_name: 'General Ward',
            room_id: 'room-2',
            room_number: '102',
            name: 'Bed 102-A',
            code: 'BED002',
            category: 'STANDARD',
            bed_category_key: 'branch-1:ward-1:STANDARD',
            inventory_status: 'AVAILABLE',
            pricing_status: 'CONFIGURED',
            applicable_price: 1500,
            applicable_price_kind: 'IPD_BED',
            applicable_price_version_id: 'category-version',
            version_number: 1,
            applicable_category_pricing: true,
          },
          {
            service_id: 'bed-3',
            kind,
            ward_id: 'ward-2',
            ward_name: 'Private Ward',
            room_id: 'room-3',
            room_number: '201',
            name: 'Bed 201-A',
            code: 'BED003',
            category: 'STANDARD',
            bed_category_key: 'branch-1:ward-2:STANDARD',
            inventory_status: 'AVAILABLE',
            pricing_status: 'PRICING_REQUIRED',
          },
        ],
      };
      const items = itemsByKind[kind];
      return { success: true, data: { items, totalElements: items.length } };
    });

    const records = await wardRoomBedApi.list('branch-1');
    const beds = records.filter((record) => record.kind === 'IPD_BED');

    expect(beds).toHaveLength(3);
    expect(beds).toMatchObject([
      {
        serviceId: 'bed-1',
        roomId: 'room-1',
        name: 'Bed 101-A',
        code: 'BED001',
        categoryPricing: true,
        categoryKey: 'branch-1:ward-1:STANDARD',
        price: 1500,
        status: 'Priced',
        pricingReadiness: 'PRICE_READY',
      },
      {
        serviceId: 'bed-2',
        roomId: 'room-2',
        name: 'Bed 102-A',
        code: 'BED002',
        categoryPricing: true,
        categoryKey: 'branch-1:ward-1:STANDARD',
        price: 1500,
        status: 'Priced',
        pricingReadiness: 'PRICE_READY',
      },
      {
        serviceId: 'bed-3',
        roomId: 'room-3',
        name: 'Bed 201-A',
        code: 'BED003',
        categoryPricing: false,
        price: null,
        status: 'Unpriced',
        pricingReadiness: 'PRICE_PENDING',
      },
    ]);
    expect(beds[0]).toMatchObject({
      categoryPricing: true,
    });
  });

  it('shows each Bed covered by its Ward fallback and opens that rule history', async () => {
    apiRequest.mockImplementation(async (path) => {
      if (path.includes('/history?')) {
        return {
          success: true,
          data: {
            items: [
              {
                id: 'ward-price-1',
                version_number: 1,
                effective_from: '2026-01-01T00:00:00Z',
              },
            ],
          },
        };
      }

      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      const items =
        kind === 'IPD_BED'
          ? [
              {
                service_id: 'bed-1',
                kind,
                ward_id: 'ward-1',
                ward_name: 'General Ward',
                room_id: 'room-1',
                room_number: '101',
                category: 'STANDARD',
                bed_category_key: 'branch-1:ward-1:STANDARD',
                inventory_status: 'AVAILABLE',
                pricing_status: 'CONFIGURED',
                pricing_readiness: 'PRICE_READY',
                applicable_price: 199,
                applicable_price_kind: 'IPD_WARD',
                applicable_price_version_id: 'ward-price-1',
                applicable_category_pricing: false,
              },
              {
                service_id: 'bed-2',
                kind,
                ward_id: 'ward-1',
                ward_name: 'General Ward',
                room_id: 'room-2',
                room_number: '102',
                category: 'STANDARD',
                bed_category_key: 'branch-1:ward-1:STANDARD',
                inventory_status: 'AVAILABLE',
                pricing_status: 'CONFIGURED',
                pricing_readiness: 'PRICE_READY',
                applicable_price: 199,
                applicable_price_kind: 'IPD_WARD',
                applicable_price_version_id: 'ward-price-1',
                applicable_category_pricing: false,
              },
            ]
          : [];
      return { success: true, data: { items, totalElements: items.length } };
    });

    const beds = (await wardRoomBedApi.list('branch-1')).filter(
      (record) => record.kind === 'IPD_BED'
    );

    expect(beds).toHaveLength(2);
    expect(beds[0]).toMatchObject({
      price: 199,
      unit: 'Ward fallback per day',
      priceLabel: 'Covered by Ward pricing',
      pricingReadiness: 'PRICE_READY',
      historyTargets: [
        {
          kind: 'IPD_WARD',
          serviceId: 'ward-1',
          sourceName: 'General Ward',
          currentVersionId: 'ward-price-1',
          categoryPricing: false,
        },
      ],
    });

    const history = await wardRoomBedApi.history('branch-1', beds[0]);
    expect(history).toMatchObject([{ id: 'ward-price-1', sourceName: 'General Ward' }]);
    expect(apiRequest).toHaveBeenLastCalledWith(
      expect.stringContaining('kind=IPD_WARD&serviceId=ward-1')
    );
  });

  it('links an inherited Room-category tariff to its category history', async () => {
    apiRequest.mockImplementation(async (path) => {
      if (path.includes('/history?')) return { success: true, data: { items: [] } };

      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      const items =
        kind === 'IPD_BED'
          ? [
              {
                service_id: 'bed-1',
                kind,
                ward_id: 'ward-1',
                ward_name: 'General Ward',
                room_id: 'room-1',
                room_number: '101',
                category: 'STANDARD',
                inventory_status: 'AVAILABLE',
                applicable_price: 899,
                applicable_price_kind: 'IPD_ROOM',
                applicable_price_version_id: 'room-category-v1',
                applicable_category_pricing: true,
              },
            ]
          : [];
      return { success: true, data: { items, totalElements: items.length } };
    });

    const [bed] = (await wardRoomBedApi.list('branch-1')).filter(
      (record) => record.kind === 'IPD_BED'
    );

    expect(bed).toMatchObject({
      unit: 'Room per day',
      price: 899,
      pricingReadiness: 'PRICE_READY',
      historyTargets: [
        {
          kind: 'IPD_ROOM',
          serviceId: 'room-1',
          sourceName: '101',
          currentVersionId: 'room-category-v1',
          categoryPricing: true,
        },
      ],
    });

    await wardRoomBedApi.history('branch-1', bed);
    expect(apiRequest).toHaveBeenLastCalledWith(
      expect.stringContaining('kind=IPD_ROOM&serviceId=room-1')
    );
    expect(apiRequest).toHaveBeenLastCalledWith(
      expect.stringContaining('categoryPricing=true')
    );
  });

  it('never marks a Bed price-ready without an effective published price version', async () => {
    apiRequest.mockImplementation(async (path) => {
      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      const items =
        kind === 'IPD_BED'
          ? [
              {
                service_id: 'bed-unpriced',
                kind,
                ward_id: 'ward-1',
                room_id: 'room-1',
                inventory_status: 'AVAILABLE',
                pricing_status: 'CONFIGURED',
                pricing_readiness: 'PRICE_READY',
                applicable_price: null,
                applicable_price_version_id: null,
              },
            ]
          : [];
      return { success: true, data: { items, totalElements: items.length } };
    });

    const [bed] = (await wardRoomBedApi.list('branch-1')).filter(
      (record) => record.kind === 'IPD_BED'
    );

    expect(bed).toMatchObject({
      price: null,
      currentVersionId: null,
      pricingReadiness: 'PRICE_PENDING',
      status: 'Unpriced',
    });
  });

  it('loads every catalog page beyond the backend page-size limit', async () => {
    apiRequest.mockImplementation(async (path) => {
      const { searchParams } = new URL(path, 'http://localhost');
      const kind = searchParams.get('kind');
      const page = Number(searchParams.get('page'));
      const pageItems =
        kind === 'IPD_WARD' && page === 0
          ? Array.from({ length: 100 }, (_, index) => ({
              service_id: `ward-${index}`,
              kind,
              inventory_status: 'ACTIVE',
              pricing_status: 'PRICING_REQUIRED',
            }))
          : [
              {
                service_id: `${kind}-${page}`,
                kind,
                inventory_status: 'ACTIVE',
                pricing_status: 'PRICING_REQUIRED',
              },
            ];

      return {
        success: true,
        data: {
          items: pageItems,
          totalElements: kind === 'IPD_WARD' ? 101 : 1,
        },
      };
    });

    const records = await wardRoomBedApi.list('branch-1');

    expect(apiRequest).toHaveBeenCalledTimes(4);
    expect(apiRequest).toHaveBeenCalledWith(
      expect.stringContaining('kind=IPD_WARD&branchId=branch-1&page=1&size=100')
    );
    expect(records).toHaveLength(103);
  });

  it('previews price changes through the owner IPD endpoint and rejects invalid previews', async () => {
    apiRequest.mockResolvedValue({
      success: true,
      data: {
        valid: false,
        rows: [{ errors: ['Price changed; reload and preview again'] }],
      },
    });

    await expect(
      wardRoomBedApi.preview({
        mode: 'REVISION',
        rows: [{ kind: 'IPD_BED', serviceId: 'bed-1', branchId: 'branch-1', price: 500 }],
      })
    ).rejects.toThrow('Price changed; reload and preview again');
    expect(apiRequest).toHaveBeenCalledWith(
      '/api/v1/owner/ipd-pricing/revisions/preview',
      expect.objectContaining({ method: 'POST' })
    );
  });
});
