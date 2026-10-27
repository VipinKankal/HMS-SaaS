export function ageFromDateOfBirth(dateOfBirth, referenceDate = new Date()) {
  if (!dateOfBirth) return '';
  const [year, month, day] = dateOfBirth.split('-').map(Number);
  if (!year || !month || !day) return '';
  const birth = new Date(year, month - 1, day);
  const today = new Date(referenceDate.getFullYear(), referenceDate.getMonth(), referenceDate.getDate());
  if (birth > today) return '';
  const anniversaryDay = Math.min(day, new Date(today.getFullYear(), month, 0).getDate());
  const years = today.getFullYear() - year - (today < new Date(today.getFullYear(), month - 1, anniversaryDay) ? 1 : 0);
  if (years > 0) return `${years} ${years === 1 ? 'year' : 'years'}`;
  const months = (today.getFullYear() - year) * 12 + today.getMonth() - (month - 1) - (today.getDate() < day ? 1 : 0);
  if (months > 0) return `${months} ${months === 1 ? 'month' : 'months'}`;
  const days = Math.round((Date.UTC(today.getFullYear(), today.getMonth(), today.getDate()) - Date.UTC(year, month - 1, day)) / 86400000);
  return `${days} days`;
}

export function todayDateInputValue(date = new Date()) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}
