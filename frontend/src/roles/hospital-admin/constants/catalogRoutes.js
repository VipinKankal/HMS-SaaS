export function catalogPath(kind) {
  if (['laboratory', 'radiology'].includes(kind))
    return '/hospital-admin/laboratory-radiology/' + kind;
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
