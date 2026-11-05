export const validDate = (value) => {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value || '')) return false;
  const parsed = new Date(`${value}T12:00:00Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value;
};
export const validSlot = (value) =>
  /^\d{2}:(00|15|30|45)$/.test(value || '') && value >= '09:00' && value < '17:00';
