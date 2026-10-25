export const bedControl =
  'mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5 text-sm disabled:bg-slate-100';
export function BedSelect({ label, value, onChange, options, disabled = false, required = false }) {
  return (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <select
        className={bedControl}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        disabled={disabled}
        required={required}
      >
        {options.map((o) => (
          <option key={o.code} value={o.code} disabled={o.disabled}>
            {o.label}
          </option>
        ))}
      </select>
    </label>
  );
}
export function BedError({ error, retry }) {
  return (
    <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-4 text-red-800">
      {error?.message || 'Bed inventory could not be loaded.'}
      {retry && (
        <button type="button" className="ml-4 underline" onClick={retry}>
          Try again
        </button>
      )}
      {error?.details?.length > 0 && (
        <ul className="mt-2 list-inside list-disc">
          {error.details.map((d) => (
            <li key={d}>{d}</li>
          ))}
        </ul>
      )}
    </div>
  );
}
