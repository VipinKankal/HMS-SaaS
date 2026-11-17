export function catalogPath(kind) {
  if (kind === 'laboratory') return '/hospital-admin/laboratory-tests';
  if (kind === 'radiology') return '/hospital-admin/radiology-services';
  if (['wards', 'rooms', 'beds'].includes(kind)) return '/hospital-admin/ward-room-bed/' + kind;
  if (kind === 'ipd-packages') return '/hospital-admin/ipd-packages';
  throw new Error('Unknown catalog type.');
}
export function canonicalCatalogPath(path) {
  return path.replace(
    /\/hospital-admin\/catalogs\/(laboratory|radiology|wards|rooms|beds|ipd-packages)(?=\/|\?|$)/,
    (_, kind) => catalogPath(kind)
  );
}
