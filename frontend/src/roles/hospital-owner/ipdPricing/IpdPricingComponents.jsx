export const fieldClass = 'mt-1 block w-full rounded-lg border border-slate-300 bg-white p-2 text-sm';
export function IpdError({ error }) { return error ? <p role="alert" className="rounded-lg bg-red-50 p-3 text-red-800">{error.response?.data?.message || error.message}</p> : null; }
export function IpdTable({ rows = [] }) {
  if (!rows.length) return <p className="p-4 text-slate-500">No records found.</p>;
  const columns = Object.keys(rows[0]).filter((key) => !['calculation', 'organization_id'].includes(key));
  return <div className="overflow-x-auto rounded-lg border"><table className="w-full text-left text-sm"><thead className="bg-slate-50"><tr>{columns.map((key) => <th key={key} className="whitespace-nowrap p-3">{key.replaceAll('_', ' ')}</th>)}</tr></thead><tbody>{rows.map((row, i) => <tr key={row.id || i} className="border-t">{columns.map((key) => <td key={key} className="max-w-xs break-words p-3">{row[key] == null ? '—' : typeof row[key] === 'object' ? JSON.stringify(row[key]) : String(row[key])}</td>)}</tr>)}</tbody></table></div>;
}
