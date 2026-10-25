export const CATEGORIES = [
  'GENERAL',
  'SEMI_PRIVATE',
  'PRIVATE',
  'DELUXE',
  'ICU',
  'HDU',
  'ISOLATION',
];
export const FACILITIES = {
  OXYGEN: 'Oxygen Point',
  AIR_CONDITIONING: 'Air Conditioning',
  ATTACHED_BATHROOM: 'Attached Bathroom',
  PATIENT_MONITOR: 'Patient Monitor',
  ISOLATION: 'Isolation Facility',
};
export const EMPTY_ROOM = {
  wardId: '',
  roomNumber: '',
  roomName: '',
  roomType: '',
  location: '',
  capacity: '',
  eligibility: 'ANY',
  facilities: '',
  status: 'ACTIVE',
  notes: '',
};
export function roomPayload(form) {
  const {
    wardId,
    roomNumber,
    roomName,
    roomType,
    location,
    capacity,
    eligibility,
    facilities,
    status,
    notes,
  } = form;
  if (!wardId || !roomNumber.trim() || !roomType || !location.trim())
    throw new Error('Ward, room number, category and location are required.');
  if (!/^[A-Za-z0-9][A-Za-z0-9 _/-]*$/.test(roomNumber.trim()) || roomNumber.trim().length > 50)
    throw new Error(
      'Use up to 50 letters, numbers, spaces, hyphens, underscores or slashes for the room number.',
    );
  if (
    !Number.isSafeInteger(Number(capacity)) ||
    Number(capacity) < 1 ||
    Number(capacity) > 50
  )
    throw new Error('Capacity must be a positive whole number.');
  return {
    wardId,
    roomNumber: roomNumber.trim(),
    roomName: roomName.trim(),
    roomType,
    location: location.trim(),
    capacity: Number(capacity),
    eligibility,
    facilities,
    status,
    notes: notes.trim(),
    ...(form.updatedAt ? { expectedUpdatedAt: form.updatedAt } : {}),
  };
}
