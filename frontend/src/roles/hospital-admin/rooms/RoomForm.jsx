import { FACILITIES, CATEGORIES } from './roomValidation';
const control =
  'mt-1 w-full rounded-lg border border-slate-300 bg-white p-2.5 text-sm disabled:bg-slate-100';
export default function RoomForm({
  form,
  setForm,
  wards,
  pending,
  onSubmit,
  readOnly = false,
  wardFixed = false,
}) {
  const field = (key, label, props = {}) => (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <input
        className={control}
        value={form[key] ?? ''}
        onChange={(e) => setForm({ ...form, [key]: e.target.value })}
        {...props}
      />
    </label>
  );
  const select = (key, label, options) => (
    <label className="block text-sm font-medium text-slate-700">
      {label}
      <select
        required
        disabled={wardFixed && key === 'wardId'}
        className={control}
        value={form[key]}
        onChange={(e) => setForm({ ...form, [key]: e.target.value })}
      >
        {options.map(([value, text]) => (
          <option key={value} value={value}>
            {text}
          </option>
        ))}
      </select>
    </label>
  );
  return (
    <form onSubmit={onSubmit} className="space-y-6">
      <fieldset disabled={pending || readOnly} className="space-y-6">
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Branch &amp; Ward</h2>
          {select('wardId', 'Select Ward *', [
            ['', 'Select an active ward'],
            ...wards.map((w) => [w.id, `${w.name} (${w.code || 'No code'})`]),
          ])}
        </section>
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Room Details</h2>
          <div className="grid gap-4 md:grid-cols-2">
            {field('roomNumber', 'Room Number *', {
              required: true,
              maxLength: 50,
              placeholder: 'ICU-01',
            })}
            {field('roomName', 'Room Name', { maxLength: 150, placeholder: 'East Wing 101' })}
            {select('roomType', 'Room Category *', [
              ['', 'Select category'],
              ...CATEGORIES.map((c) => [c, c.replaceAll('_', ' ')]),
            ])}
            {field('location', 'Floor / Location *', { required: true, maxLength: 150 })}
            {field('capacity', 'Bed Capacity *', {
              type: 'number',
              min: 1,
              max: 2147483647,
              step: 1,
              required: true,
            })}
            {select(
              'eligibility',
              'Patient Eligibility',
              ['ANY', 'MALE', 'FEMALE', 'PEDIATRIC', 'MATERNITY'].map((c) => [c, c]),
            )}
          </div>
          <p className="mt-3 text-xs text-slate-500">
            Capacity is a planning limit. Saving a room does not create beds. Eligibility is
            descriptive; admission checks remain in the clinical workflow.
          </p>
        </section>
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Facilities</h2>
          <div className="grid gap-3 sm:grid-cols-2">
            {Object.entries(FACILITIES).map(([key, label]) => (
              <label key={key} className="flex gap-2 text-sm">
                <input
                  type="checkbox"
                  checked={form.facilities.split(',').includes(key)}
                  onChange={(e) => {
                    const selected = new Set(form.facilities.split(',').filter(Boolean));
                    if (e.target.checked) selected.add(key);
                    else selected.delete(key);
                    setForm({ ...form, facilities: [...selected].join(',') });
                  }}
                />
                {label}
              </label>
            ))}
          </div>
        </section>
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Status &amp; Notes</h2>
          {select('status', 'Administrative Status *', [
            ['ACTIVE', 'Active'],
            ['INACTIVE', 'Inactive'],
          ])}
          <label className="mt-4 block text-sm font-medium">
            Notes / Description
            <textarea
              className={control}
              rows={4}
              maxLength={2000}
              value={form.notes}
              onChange={(e) => setForm({ ...form, notes: e.target.value })}
            />
          </label>
        </section>
        {!readOnly && (
          <button
            className="rounded-lg bg-blue-600 px-5 py-3 font-semibold text-white disabled:opacity-50"
            type="submit"
          >
            {pending ? 'Saving-' : 'Save Room'}
          </button>
        )}
      </fieldset>
    </form>
  );
}
