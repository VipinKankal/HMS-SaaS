<<<<<<< HEAD
export const wardTypeOptions = [
  'General Ward',
  'Private Ward',
  'ICU',
  'NICU',
  'PICU',
  'Maternity Ward',
  'Emergency Ward',
  'Other',
];
export const roomTypeOptions = [
  'General',
  'Semi-Private',
  'Private',
  'Deluxe',
  'ICU Room',
  'HDU',
  'Isolation',
];
export const bedTypeOptions = [
  'General Bed',
  'Semi-Private Bed',
  'Private Bed',
  'ICU Bed',
  'Electric Bed',
  'Other',
];
export const occupancyOptions = ['Available', 'Occupied', 'Reserved', 'Maintenance', 'Cleaning'];

export function summarizeActiveBedOccupancy(beds, statuses = occupancyOptions) {
  const activeBeds = beds.filter((bed) => bed.status === 'Active');
  const occupancyCounts = Object.fromEntries(statuses.map((status) => [status, 0]));

  activeBeds.forEach((bed) => {
    if (Object.hasOwn(occupancyCounts, bed.occupancy)) {
      occupancyCounts[bed.occupancy] += 1;
    }
  });

  const totalBeds = activeBeds.length;
  const percentages = Object.fromEntries(
    statuses.map((status) => [
      status,
      totalBeds ? Number(((occupancyCounts[status] / totalBeds) * 100).toFixed(1)) : 0,
    ])
  );

  return { totalBeds, occupancyCounts, percentages };
}

export const initialWards = [
  {
    id: 'ward-1',
    code: 'WRD-001',
    name: 'North General',
    type: 'General Ward',
    customType: '',
    description: 'Adult inpatient care, north wing.',
    status: 'Active',
  },
  {
    id: 'ward-2',
    code: 'WRD-002',
    name: 'Critical Care',
    type: 'ICU',
    customType: '',
    description: 'Critical and post-operative care.',
    status: 'Active',
  },
  {
    id: 'ward-3',
    code: 'WRD-003',
    name: 'Maternity Suite',
    type: 'Maternity Ward',
    customType: '',
    description: 'Maternity and recovery unit.',
    status: 'Active',
  },
];
export const initialRooms = [
  {
    id: 'room-1',
    code: 'ROM-101',
    name: 'N-201',
    wardId: 'ward-1',
    type: 'General',
    customType: '',
    capacity: 4,
    description: 'North-facing, four-bed bay.',
    status: 'Active',
  },
  {
    id: 'room-2',
    code: 'ROM-102',
    name: 'N-202',
    wardId: 'ward-1',
    type: 'Semi-Private',
    customType: '',
    capacity: 2,
    description: 'Two-bed recovery room.',
    status: 'Active',
  },
  {
    id: 'room-3',
    code: 'ROM-201',
    name: 'CC-01',
    wardId: 'ward-2',
    type: 'ICU Room',
    customType: '',
    capacity: 3,
    description: 'Monitored critical care bay.',
    status: 'Active',
  },
  {
    id: 'room-4',
    code: 'ROM-301',
    name: 'M-101',
    wardId: 'ward-3',
    type: 'Private',
    customType: '',
    capacity: 2,
    description: 'Private maternity recovery.',
    status: 'Active',
  },
  {
    id: 'room-5',
    code: 'ROM-302',
    name: 'M-102',
    wardId: 'ward-3',
    type: 'General',
    customType: '',
    capacity: 3,
    description: 'Shared maternity recovery bay.',
    status: 'Active',
  },
];
export const initialBeds = [
  {
    id: 'bed-1',
    code: 'BED-001',
    name: 'N-201-A',
    wardId: 'ward-1',
    roomId: 'room-1',
    type: 'General Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Occupied',
  },
  {
    id: 'bed-2',
    code: 'BED-002',
    name: 'N-201-B',
    wardId: 'ward-1',
    roomId: 'room-1',
    type: 'General Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Available',
  },
  {
    id: 'bed-3',
    code: 'BED-003',
    name: 'N-201-C',
    wardId: 'ward-1',
    roomId: 'room-1',
    type: 'Electric Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Reserved',
  },
  {
    id: 'bed-4',
    code: 'BED-004',
    name: 'N-202-A',
    wardId: 'ward-1',
    roomId: 'room-2',
    type: 'Semi-Private Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Available',
  },
  {
    id: 'bed-5',
    code: 'BED-005',
    name: 'N-202-B',
    wardId: 'ward-1',
    roomId: 'room-2',
    type: 'Semi-Private Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Maintenance',
  },
  {
    id: 'bed-6',
    code: 'BED-006',
    name: 'CC-01-A',
    wardId: 'ward-2',
    roomId: 'room-3',
    type: 'ICU Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Occupied',
  },
  {
    id: 'bed-7',
    code: 'BED-007',
    name: 'CC-01-B',
    wardId: 'ward-2',
    roomId: 'room-3',
    type: 'ICU Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Occupied',
  },
  {
    id: 'bed-8',
    code: 'BED-008',
    name: 'CC-01-C',
    wardId: 'ward-2',
    roomId: 'room-3',
    type: 'Electric Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Available',
  },
  {
    id: 'bed-9',
    code: 'BED-009',
    name: 'M-101-A',
    wardId: 'ward-3',
    roomId: 'room-4',
    type: 'Private Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Occupied',
  },
  {
    id: 'bed-10',
    code: 'BED-010',
    name: 'M-102-A',
    wardId: 'ward-3',
    roomId: 'room-5',
    type: 'General Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Reserved',
  },
  {
    id: 'bed-11',
    code: 'BED-011',
    name: 'M-102-B',
    wardId: 'ward-3',
    roomId: 'room-5',
    type: 'General Bed',
    customType: '',
    status: 'Active',
    occupancy: 'Available',
  },
=======
export const wardTypeOptions = ['General Ward', 'Private Ward', 'ICU', 'NICU', 'PICU', 'Maternity Ward', 'Emergency Ward', 'Other'];
export const roomTypeOptions = ['General', 'Semi-Private', 'Private', 'Deluxe', 'ICU Room', 'Other'];
export const bedTypeOptions = ['General Bed', 'Semi-Private Bed', 'Private Bed', 'ICU Bed', 'Electric Bed', 'Other'];
export const occupancyOptions = ['Available', 'Occupied', 'Reserved', 'Maintenance'];
export const initialWards = [
    { id: 'ward-1', code: 'WRD-001', name: 'North General', type: 'General Ward', customType: '', description: 'Adult inpatient care, north wing.', status: 'Active' },
    { id: 'ward-2', code: 'WRD-002', name: 'Critical Care', type: 'ICU', customType: '', description: 'Critical and post-operative care.', status: 'Active' },
    { id: 'ward-3', code: 'WRD-003', name: 'Maternity Suite', type: 'Maternity Ward', customType: '', description: 'Maternity and recovery unit.', status: 'Active' },
];
export const initialRooms = [
    { id: 'room-1', code: 'ROM-101', name: 'N-201', wardId: 'ward-1', type: 'General', customType: '', capacity: 4, description: 'North-facing, four-bed bay.', status: 'Active' },
    { id: 'room-2', code: 'ROM-102', name: 'N-202', wardId: 'ward-1', type: 'Semi-Private', customType: '', capacity: 2, description: 'Two-bed recovery room.', status: 'Active' },
    { id: 'room-3', code: 'ROM-201', name: 'CC-01', wardId: 'ward-2', type: 'ICU Room', customType: '', capacity: 3, description: 'Monitored critical care bay.', status: 'Active' },
    { id: 'room-4', code: 'ROM-301', name: 'M-101', wardId: 'ward-3', type: 'Private', customType: '', capacity: 2, description: 'Private maternity recovery.', status: 'Active' },
    { id: 'room-5', code: 'ROM-302', name: 'M-102', wardId: 'ward-3', type: 'General', customType: '', capacity: 3, description: 'Shared maternity recovery bay.', status: 'Active' },
];
export const initialBeds = [
    { id: 'bed-1', code: 'BED-001', name: 'N-201-A', wardId: 'ward-1', roomId: 'room-1', type: 'General Bed', customType: '', status: 'Active', occupancy: 'Occupied' },
    { id: 'bed-2', code: 'BED-002', name: 'N-201-B', wardId: 'ward-1', roomId: 'room-1', type: 'General Bed', customType: '', status: 'Active', occupancy: 'Available' },
    { id: 'bed-3', code: 'BED-003', name: 'N-201-C', wardId: 'ward-1', roomId: 'room-1', type: 'Electric Bed', customType: '', status: 'Active', occupancy: 'Reserved' },
    { id: 'bed-4', code: 'BED-004', name: 'N-202-A', wardId: 'ward-1', roomId: 'room-2', type: 'Semi-Private Bed', customType: '', status: 'Active', occupancy: 'Available' },
    { id: 'bed-5', code: 'BED-005', name: 'N-202-B', wardId: 'ward-1', roomId: 'room-2', type: 'Semi-Private Bed', customType: '', status: 'Active', occupancy: 'Maintenance' },
    { id: 'bed-6', code: 'BED-006', name: 'CC-01-A', wardId: 'ward-2', roomId: 'room-3', type: 'ICU Bed', customType: '', status: 'Active', occupancy: 'Occupied' },
    { id: 'bed-7', code: 'BED-007', name: 'CC-01-B', wardId: 'ward-2', roomId: 'room-3', type: 'ICU Bed', customType: '', status: 'Active', occupancy: 'Occupied' },
    { id: 'bed-8', code: 'BED-008', name: 'CC-01-C', wardId: 'ward-2', roomId: 'room-3', type: 'Electric Bed', customType: '', status: 'Active', occupancy: 'Available' },
    { id: 'bed-9', code: 'BED-009', name: 'M-101-A', wardId: 'ward-3', roomId: 'room-4', type: 'Private Bed', customType: '', status: 'Active', occupancy: 'Occupied' },
    { id: 'bed-10', code: 'BED-010', name: 'M-102-A', wardId: 'ward-3', roomId: 'room-5', type: 'General Bed', customType: '', status: 'Active', occupancy: 'Reserved' },
    { id: 'bed-11', code: 'BED-011', name: 'M-102-B', wardId: 'ward-3', roomId: 'room-5', type: 'General Bed', customType: '', status: 'Active', occupancy: 'Available' },
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
];
