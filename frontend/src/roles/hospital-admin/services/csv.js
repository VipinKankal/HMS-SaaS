export function csvText(headers, rows) {
  const cell = (value) =>
    '"' +
    String(value ?? '')
      .replace(/^[=+@\-\t\r]/, "'$&")
      .replaceAll('"', '""') +
    '"';
  return '\ufeff' + [headers, ...rows].map((row) => row.map(cell).join(',')).join('\r\n');
}
export function downloadCsv(name, headers, rows) {
  const url = URL.createObjectURL(
    new Blob([csvText(headers, rows)], { type: 'text/csv;charset=utf-8;' })
  );
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = name;
  anchor.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
export function parseCsv(text) {
  const rows = [];
  let row = [],
    value = '',
    quoted = false;
  text = text.replace(/^\ufeff/, '');
  for (let index = 0; index < text.length; index += 1) {
    const char = text[index];
    if (char === '"') {
      if (quoted && text[index + 1] === '"') {
        value += '"';
        index += 1;
      } else quoted = !quoted;
    } else if (char === ',' && !quoted) {
      row.push(value.trim());
      value = '';
    } else if ((char === '\n' || char === '\r') && !quoted) {
      if (char === '\r' && text[index + 1] === '\n') index += 1;
      row.push(value.trim());
      if (row.some(Boolean)) rows.push(row);
      row = [];
      value = '';
    } else value += char;
  }
  if (quoted) throw new Error('Unclosed quoted CSV field.');
  row.push(value.trim());
  if (row.some(Boolean)) rows.push(row);
  if (!rows.length) throw new Error('CSV is empty.');
  const headers = rows.shift();
  if (new Set(headers).size !== headers.length) throw new Error('Duplicate CSV headers.');
  return rows.map((cells, index) => {
    if (cells.length !== headers.length)
      throw new Error('Column count mismatch at row ' + (index + 2));
    return Object.fromEntries(headers.map((header, i) => [header, cells[i]]));
  });
}
