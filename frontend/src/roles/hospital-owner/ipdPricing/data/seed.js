export const inventory = [
  { id: 1, code: 'WARD-GEN', name: 'General Ward', type: 'Ward', branch: 'Main Branch', rate: 1800, version: 2, effective: '2026-10-01', capacity: 24, occupied: 17 },
  { id: 2, code: 'ROOM-PRV', name: 'Private Room', type: 'Room', branch: 'Main Branch', rate: 4500, version: 1, effective: '2026-10-01', capacity: 12, occupied: 9 },
  { id: 3, code: 'BED-ICU', name: 'ICU Bed', type: 'Bed', branch: 'Main Branch', rate: 8500, version: 1, effective: '2026-10-01', capacity: 10, occupied: 8 },
  { id: 4, code: 'WARD-SEMI', name: 'Semi-Private Ward', type: 'Ward', branch: 'City Branch', rate: 2800, version: 1, effective: '2026-09-01', capacity: 16, occupied: 11 },
  { id: 5, code: 'BED-HDU', name: 'HDU Bed', type: 'Bed', branch: 'City Branch', rate: null, version: 0, effective: '', capacity: 8, occupied: 0 },
  { id: 6, code: 'ROOM-DLX', name: 'Deluxe Room', type: 'Room', branch: 'North Branch', rate: null, version: 0, effective: '', capacity: 6, occupied: 0 },
];

export const money = (amount) => amount === null ? 'Not Set' : '₹' + Number(amount).toLocaleString('en-IN');
