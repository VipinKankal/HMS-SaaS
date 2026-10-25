export const EMPTY_BED = {
  wardId: '',
  roomId: '',
  placement: 'room',
  bedNumber: '',
  bedType: '',
  status: 'AVAILABLE',
  eligibility: 'ANY',
  equipment: [],
  notes: '',
  active: true,
};
export function bedPayload(form, options) {
  if (!form.wardId) throw new Error('Select a Ward.');
  if (!['room', 'ward'].includes(form.placement)) throw new Error('Select Bed Placement.');
  if (form.placement === 'room' && !form.roomId)
    throw new Error('Select a Room or choose Direct Ward placement.');
  const number = form.bedNumber.trim();
  if (!/^[A-Za-z0-9][A-Za-z0-9 _/-]{0,49}$/.test(number))
    throw new Error(
      'Bed Number must be 1-50 characters using letters, numbers, spaces, hyphens, underscores or slashes.',
    );
  if (!options.bedTypes.some((o) => o.code === form.bedType))
    throw new Error('Select a configured Bed Type.');
  if (!options.eligibility.some((o) => o.code === form.eligibility))
    throw new Error('Select a supported eligibility value.');
  if (!form.equipment.every((code) => options.equipment.some((o) => o.code === code)))
    throw new Error('Unknown Bed Equipment code.');
  if (form.notes.trim().length > 2000) throw new Error('Notes must be at most 2000 characters.');
  return {
    wardId: form.wardId,
    roomId: form.placement === 'room' ? form.roomId : null,
    bedNumber: number,
    bedType: form.bedType,
    status: form.status,
    eligibility: form.eligibility,
    equipment: [...form.equipment],
    notes: form.notes.trim(),
    active: Boolean(form.active),
    ...(form.updatedAt ? { expectedUpdatedAt: form.updatedAt } : {}),
  };
}
