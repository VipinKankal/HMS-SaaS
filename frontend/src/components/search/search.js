export function matchesSearch(values, query) {
  const term = String(query || '').trim().toLowerCase();
  if (!term) return true;
  const text = (value) => {
    if (value == null) return '';
    if (Array.isArray(value)) return value.map(text).join(' ');
    if (typeof value === 'object') return Object.values(value).map(text).join(' ');
    return String(value);
  };
  return text(values).toLowerCase().includes(term);
}
