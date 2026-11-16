export const money = (value) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(value || 0);
export const person = (s, id) => s.patients.find((p) => p.id === id)?.name || id;
export const doctorName = (s, id) => s.doctors.find((d) => d.id === id)?.name || id;
export const stamp = (value) => new Date(value).toLocaleString('en-IN');
export const ageFromDob = (dob) => {
  if (!dob) return '';
  const d = new Date(dob);
  const n = new Date();
  return (
    n.getFullYear() -
    d.getFullYear() -
    (n.getMonth() < d.getMonth() || (n.getMonth() === d.getMonth() && n.getDate() < d.getDate())
      ? 1
      : 0)
  );
};
