export function catalogReadiness(data, kind, record) {
  const missing = [];
  if (!(record.name || record.number || record.bedNumber || record.roomNumber))
    missing.push('Name / number');
  if (['laboratory', 'radiology', 'wards', 'ipd-packages'].includes(kind) && !record.code)
    missing.push('Code');
  if (kind === 'laboratory' && !record.sampleTypeId) missing.push('Sample type');
  if (kind === 'radiology' && !record.modalityId) missing.push('Modality');
  if (kind === 'rooms' && !data.catalogs.wards.some((row) => row.id === record.wardId))
    missing.push('Valid ward');
  if (kind === 'beds' && !data.catalogs.rooms.some((row) => row.id === record.roomId))
    missing.push('Valid room');
  if (kind === 'ipd-packages' && !record.includedServices?.length)
    missing.push('Included services');
  return { status: missing.length ? 'INCOMPLETE' : 'COMPLETE', missing };
}
