export function staffName(person) {
  if (!person) return '';
  return [person.firstName, person.middleName, person.lastName]
    .filter(Boolean)
    .join(' ')
    .trim();
}
