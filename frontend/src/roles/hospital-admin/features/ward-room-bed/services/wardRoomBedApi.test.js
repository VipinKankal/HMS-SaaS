import { it, vi, expect, describe, beforeEach } from 'vitest';

import { apiFetch } from '../../../../../services/apiClient';
import { getSessionManager } from '../../../../../services/sessionManager';
import {
  saveBed,
  listBeds,
  saveRoom,
  saveWard,
  listRooms,
  listWards,
  getFacilitySetup,
  completeBedCleaning,
  changeFacilityStatus,
  removeFacilityRecord,
  changeBedReservation,
  changeBedMaintenance,
  getBedInventoryOptions,
  permanentlyDeleteFacilityRecord,
} from './wardRoomBedApi';

const { sessionApiFetch } = vi.hoisted(() => ({ sessionApiFetch: vi.fn() }));

vi.mock('../../../../../services/apiClient', () => ({ apiFetch: vi.fn() }));
vi.mock('../../../../../services/sessionManager', () => ({
  getSessionManager: vi.fn(() => ({ apiFetch: sessionApiFetch })),
}));

function response(data, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => ({ success: true, data }),
  };
}

describe('Ward / Room / Bed API', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads live facility records and maps backend fields for the UI', async () => {
    apiFetch
      .mockResolvedValueOnce(
        response({
          content: [
            {
              id: 'ward-1',
              code: 'WRD-001',
              name: 'North General',
              wardType: 'General Ward',
              status: 'ACTIVE',
              building: 'Main',
              floor: 1,
              genderPolicy: 'ANY',
            },
          ],
          totalPages: 1,
        })
      )
      .mockResolvedValueOnce(
        response({
          content: [
            {
              id: 'room-1',
              serviceCode: 'ROM-001',
              wardId: 'ward-1',
              roomNumber: 'N-201',
              roomType: 'SEMI_PRIVATE',
              status: 'ACTIVE',
              capacity: 2,
              location: 'North Wing',
              notes: 'Two-bed room',
              updatedAt: '2026-11-21T12:00:00Z',
            },
          ],
          totalPages: 1,
        })
      )
      .mockResolvedValueOnce(
        response({
          bedTypes: [{ code: 'STANDARD', label: 'STANDARD' }],
          eligibility: [{ code: 'ANY', label: 'ANY' }],
          equipment: [{ code: 'OXYGEN', label: 'OXYGEN' }],
          initialStatuses: [],
          availabilityStatuses: ['AVAILABLE'],
        })
      )
      .mockResolvedValueOnce(
        response({
          content: [
            {
              id: 'bed-1',
              serviceCode: 'BED-001',
              wardId: 'ward-1',
              roomId: 'room-1',
              bedNumber: 'N-201-A',
              bedType: 'STANDARD',
              status: 'CLEANING',
              active: true,
              eligibility: 'ANY',
              equipment: ['OXYGEN'],
              updatedAt: '2026-11-21T12:00:00Z',
            },
          ],
          totalPages: 1,
        })
      );

    const wards = await listWards();
    const rooms = await listRooms();
    const options = await getBedInventoryOptions();
    const beds = await listBeds(options.bedTypes);

    expect(wards[0]).toMatchObject({
      id: 'ward-1',
      type: 'General Ward',
      status: 'Active',
      building: 'Main',
    });
    expect(rooms[0]).toMatchObject({
      code: 'ROM-001',
      name: 'N-201',
      type: 'Semi-Private',
      description: 'Two-bed room',
    });
    expect(options.bedTypes[0].label).toBe('General Bed');
    expect(beds[0]).toMatchObject({
      code: 'BED-001',
      name: 'N-201-A',
      typeLabel: 'General Bed',
      status: 'Active',
      occupancy: 'Cleaning',
    });
  });

  it('uses the explicitly selected session when loading IPD hierarchy records', async () => {
    sessionApiFetch.mockResolvedValue(response({
      content: [{
        id: 'ward-1',
        code: 'WRD-001',
        name: 'North General',
        wardType: 'General Ward',
        status: 'ACTIVE',
      }],
      totalPages: 1,
    }));

    await expect(listWards('HOSPITAL_ADMIN')).resolves.toMatchObject([
      { id: 'ward-1', name: 'North General' },
    ]);

    expect(getSessionManager).toHaveBeenCalledWith('HOSPITAL_ADMIN');
    expect(sessionApiFetch).toHaveBeenCalledWith(
      '/api/v1/wards?status=ALL&page=0&size=100',
      expect.any(Object),
    );
    expect(apiFetch).not.toHaveBeenCalled();
  });

  it('submits create and update requests using the backend DTO fields', async () => {
    apiFetch
      .mockResolvedValueOnce(
        response({
          id: 'ward-2',
          code: 'WRD-002',
          name: 'Critical Care',
          wardType: 'ICU',
          status: 'ACTIVE',
          building: 'Main',
          floor: 2,
          genderPolicy: 'ANY',
        })
      )
      .mockResolvedValueOnce(
        response({
          id: 'room-2',
          serviceCode: 'ROM-002',
          wardId: 'ward-1',
          roomNumber: 'N-202',
          roomType: 'ICU',
          status: 'ACTIVE',
          capacity: 3,
          location: 'North Wing',
          updatedAt: '2026-11-21T12:00:00Z',
        })
      )
      .mockResolvedValueOnce(
        response({
          id: 'bed-2',
          serviceCode: 'BED-002',
          wardId: 'ward-1',
          roomId: 'room-1',
          bedNumber: 'N-201-B',
          bedType: 'STANDARD',
          status: 'AVAILABLE',
          active: true,
          eligibility: 'ANY',
          equipment: [],
        })
      )
      .mockResolvedValueOnce(
        response({
          id: 'room-2',
          serviceCode: 'ROM-002',
          wardId: 'ward-1',
          roomNumber: 'N-202',
          roomType: 'ICU',
          status: 'ACTIVE',
          capacity: 4,
          location: 'North Wing',
          updatedAt: '2026-11-21T12:00:00Z',
        })
      );

    await saveWard(
      {
        name: 'Critical Care',
        code: '',
        type: 'ICU',
        status: 'Active',
        building: 'Main',
        floor: '2',
        genderPolicy: 'ANY',
      },
      false
    );
    await saveRoom(
      {
        name: 'N-202',
        wardId: 'ward-1',
        type: 'ICU Room',
        status: 'Active',
        capacity: 3,
        location: 'North Wing',
      },
      false
    );
    await saveBed(
      {
        name: 'N-201-B',
        wardId: 'ward-1',
        roomId: 'room-1',
        type: 'STANDARD',
        status: 'Active',
        occupancy: 'Available',
        eligibility: 'ANY',
        equipment: [],
      },
      false,
      [{ code: 'STANDARD', label: 'General Bed' }]
    );
    await saveRoom(
      {
        id: 'room-2',
        name: 'N-202',
        wardId: 'ward-1',
        type: 'ICU Room',
        status: 'Active',
        capacity: 4,
        location: 'North Wing',
        updatedAt: '2026-11-21T12:00:00Z',
      },
      true
    );

    expect(JSON.parse(apiFetch.mock.calls[0][1].body)).toMatchObject({
      wardType: 'ICU',
      status: 'ACTIVE',
      building: 'Main',
      floor: 2,
    });
    expect(JSON.parse(apiFetch.mock.calls[1][1].body)).toMatchObject({
      roomType: 'ICU',
      roomNumber: 'N-202',
      location: 'North Wing',
      capacity: 3,
    });
    expect(JSON.parse(apiFetch.mock.calls[2][1].body)).toMatchObject({
      bedType: 'STANDARD',
      status: 'AVAILABLE',
      active: true,
    });
    expect(apiFetch).toHaveBeenNthCalledWith(
      4,
      '/api/v1/rooms/room-2',
      expect.objectContaining({ method: 'PUT' })
    );
  });

  it('sends workflow reasons to status and removal endpoints', async () => {
    const wardResponse = {
      id: 'ward-1',
      code: 'WRD-001',
      name: 'North General',
      wardType: 'General Ward',
      status: 'INACTIVE',
      building: 'Main',
      floor: 1,
      genderPolicy: 'ANY',
    };
    apiFetch
      .mockResolvedValueOnce(response(wardResponse))
      .mockResolvedValueOnce(response(wardResponse));

    await changeFacilityStatus('ward', 'ward-1', 'Inactive', 'Seasonal closure');
    await removeFacilityRecord('ward', 'ward-1', 'Ward reconfiguration');

    expect(apiFetch).toHaveBeenNthCalledWith(
      1,
      '/api/v1/wards/ward-1/status',
      expect.objectContaining({
        method: 'PATCH',
        body: JSON.stringify({ status: 'INACTIVE', reason: 'Seasonal closure' }),
      })
    );
    expect(apiFetch).toHaveBeenNthCalledWith(
      2,
      '/api/v1/wards/ward-1',
      expect.objectContaining({
        method: 'DELETE',
        body: JSON.stringify({ reason: 'Ward reconfiguration' }),
      })
    );
  });

  it('permanently deletes archived records through the separate endpoint', async () => {
    apiFetch.mockResolvedValueOnce({
      ok: true,
      status: 204,
      json: async () => null,
    });

    await permanentlyDeleteFacilityRecord('room', 'room-1');

    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/rooms/room-1/permanent',
      expect.objectContaining({
        method: 'DELETE',
      })
    );
  });

  it('loads facility setup status for automatic completion tracking', async () => {
    const setup = {
      branchId: 'branch-1',
      setupStatus: 'IN_PROGRESS',
      requirements: [],
      unmetRequirements: [],
      canComplete: true,
    };
    apiFetch.mockResolvedValueOnce(response(setup));

    expect(await getFacilitySetup()).toMatchObject({ setupStatus: 'IN_PROGRESS' });
    expect(apiFetch).toHaveBeenCalledWith('/api/v1/facility-setup', { method: 'GET' });
  });

  it('creates exactly one Bed per Add Bed request', async () => {
    apiFetch.mockResolvedValueOnce(response({
      id: 'bed-one',
      serviceCode: 'BED-ONE',
      wardId: 'ward-1',
      roomId: 'room-1',
      bedNumber: 'N-201-C',
      bedType: 'STANDARD',
      status: 'AVAILABLE',
      active: true,
      eligibility: 'ANY',
      equipment: [],
    }, 201));

    await saveBed({
      name: 'N-201-C',
      wardId: 'ward-1',
      roomId: 'room-1',
      type: 'STANDARD',
      occupancy: 'Available',
      eligibility: 'ANY',
      equipment: [],
    }, false, [{ code: 'STANDARD', label: 'General Bed' }]);

    expect(apiFetch).toHaveBeenCalledTimes(1);
    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/beds',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({
          roomId: 'room-1',
          wardId: 'ward-1',
          bedNumber: 'N-201-C',
          bedType: 'STANDARD',
          status: 'AVAILABLE',
          eligibility: 'ANY',
          equipment: [],
          notes: null,
          active: true,
          expectedUpdatedAt: null,
          customBedType: false,
        }),
      })
    );
  });
  it('accepts a branch with no facility setup batch yet', async () => {
    apiFetch.mockResolvedValueOnce(response({
      branchId: 'branch-1',
      setupStatus: 'NOT_STARTED',
      setupId: null,
      requirements: [],
      unmetRequirements: [],
      canComplete: false,
    }));

    expect(await getFacilitySetup()).toMatchObject({ setupStatus: 'NOT_STARTED', setupId: null });
  });

  it('reserves and releases an individual bed through the reservation endpoint', async () => {
    apiFetch.mockResolvedValueOnce(response({
      id: 'bed-1',
      serviceCode: 'BED-001',
      wardId: 'ward-1',
      roomId: 'room-1',
      bedNumber: '101-A',
      bedType: 'STANDARD',
      status: 'RESERVED',
      active: true,
      eligibility: 'ANY',
      equipment: [],
    }));
    const reserved = await changeBedReservation(
      'bed-1',
      'RESERVED',
      'Reserved for scheduled admission',
      [{ code: 'STANDARD', label: 'General Bed' }]
    );
    expect(reserved.occupancy).toBe('Reserved');
    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/beds/bed-1/reservation',
      expect.objectContaining({
        method: 'PATCH',
        body: JSON.stringify({
          status: 'RESERVED',
          reason: 'Reserved for scheduled admission',
        }),
      })
    );
  });

  it('calls maintenance endpoints with the required reason', async () => {
    apiFetch.mockResolvedValueOnce(response({
      id: 'bed-1',
      serviceCode: 'BED-001',
      wardId: 'ward-1',
      roomId: 'room-1',
      bedNumber: '101-A',
      bedType: 'STANDARD',
      status: 'MAINTENANCE',
      active: true,
      eligibility: 'ANY',
      equipment: [],
    }));
    const bed = await changeBedMaintenance(
      'bed-1',
      'MAINTENANCE',
      'Electrical equipment inspection',
      [{ code: 'STANDARD', label: 'General Bed' }]
    );
    expect(bed.occupancy).toBe('Maintenance');
  });

  it('completes cleaning through the existing cleaning endpoint', async () => {
    apiFetch.mockResolvedValueOnce(response({
      id: 'bed-1',
      serviceCode: 'BED-001',
      wardId: 'ward-1',
      roomId: 'room-1',
      bedNumber: '101-A',
      bedType: 'STANDARD',
      status: 'AVAILABLE',
      active: true,
      eligibility: 'ANY',
      equipment: [],
    }));
    const bed = await completeBedCleaning('bed-1', [
      { code: 'STANDARD', label: 'General Bed' },
    ]);
    expect(bed.occupancy).toBe('Available');
    expect(apiFetch).toHaveBeenCalledWith(
      '/api/v1/beds/bed-1/cleaning-complete',
      expect.objectContaining({ method: 'POST' })
    );
  });

  it('propagates backend errors for invalid bed transitions', async () => {
    apiFetch.mockResolvedValueOnce({
      ok: false,
      status: 409,
      json: async () => ({
        success: false,
        message: 'Assigned beds cannot change reservation state',
      }),
    });
    await expect(
      changeBedReservation('bed-1', 'RESERVED', 'Scheduled admission')
    ).rejects.toThrow('Assigned beds cannot change reservation state');
  });
});
