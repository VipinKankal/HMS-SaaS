import { BedSelect, bedControl } from './BedFields';
export default function BedForm({
  form,
  setForm,
  wards,
  rooms,
  roomLoading,
  roomError,
  retryRooms,
  options,
  pending,
  readOnly,
  editing,
  onSubmit,
}) {
  const set = (key, value) => setForm({ ...form, [key]: value });
  const room = rooms?.find((r) => r.id === form.roomId);
  const managedStatus = !options.initialStatuses.some((o) => o.code === form.status);
  return (
    <form onSubmit={onSubmit} className="space-y-5">
      <fieldset disabled={pending || readOnly} className="space-y-5">
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Branch, Ward &amp; Placement</h2>
          <BedSelect
            label="Select Ward *"
            required
            value={form.wardId}
            onChange={(value) => setForm({ ...form, wardId: value, roomId: '' })}
            options={[
              { code: '', label: 'Select an active Ward' },
              ...wards.map((w) => ({ code: w.id, label: `${w.name} (${w.code || 'No code'})` })),
            ]}
          />
          <fieldset className="my-4">
            <legend className="mb-2 text-sm font-medium">Bed Placement *</legend>
            <div className="flex flex-wrap gap-5">
              {[
                ['room', 'Inside a Room'],
                ['ward', 'Directly inside Ward (No Room)'],
              ].map(([value, label]) => (
                <label className="flex gap-2 text-sm" key={value}>
                  <input
                    type="radio"
                    name="placement"
                    value={value}
                    checked={form.placement === value}
                    onChange={() => setForm({ ...form, placement: value, roomId: '' })}
                  />
                  {label}
                </label>
              ))}
            </div>
          </fieldset>
          {form.placement === 'room' && (
            <div className="space-y-2">
              {roomLoading ? (
                <p role="status">Loading Rooms...</p>
              ) : roomError ? (
                <div role="alert">
                  Unable to load Rooms.{' '}
                  <button type="button" onClick={retryRooms}>
                    Try again
                  </button>
                </div>
              ) : (
                <>
                  <BedSelect
                    label="Select Room *"
                    required
                    disabled={!form.wardId}
                    value={form.roomId}
                    onChange={(value) => {
                      const selected = rooms?.find((r) => r.id === value);
                      setForm({
                        ...form,
                        roomId: value,
                        eligibility: selected?.eligibility || 'ANY',
                      });
                    }}
                    options={[
                      { code: '', label: 'Select an active Room' },
                      ...(rooms || []).map((r) => ({
                        code: r.id,
                        label: `${r.roomNumber}${r.roomName ? ` - ${r.roomName}` : ''} (${r.capacity == null ? 'Capacity not configured' : `${r.actualBedCount}/${r.capacity} beds`})`,
                        disabled:
                          !editing && (r.capacity == null || r.actualBedCount >= r.capacity),
                      })),
                    ]}
                  />
                  {form.wardId && !rooms?.length && (
                    <p className="text-sm text-amber-800">
                      No active Rooms in this Ward. Use Direct Ward placement or configure a Room.
                    </p>
                  )}
                </>
              )}
              {room && (
                <p className="text-xs text-slate-600">
                  Configured: {room.actualBedCount} / {room.capacity ?? 'Capacity not configured'}.
                  Eligibility restriction: {room.eligibility || 'ANY'}.
                </p>
              )}
            </div>
          )}
        </section>
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Bed Details</h2>
          <div className="grid gap-4 md:grid-cols-2">
            <label className="text-sm font-medium">
              Bed Number *
              <input
                className={bedControl}
                required
                maxLength={50}
                value={form.bedNumber}
                onChange={(e) => set('bedNumber', e.target.value)}
                placeholder="B-101"
              />
            </label>
            <BedSelect
              label="Bed Type *"
              required
              value={form.bedType}
              onChange={(v) => set('bedType', v)}
              options={[{ code: '', label: 'Select Bed Type' }, ...options.bedTypes]}
            />
            {editing && managedStatus ? (
              <label className="text-sm font-medium">
                Availability Status
                <input readOnly className={bedControl} value={form.status} />
                <span className="text-xs text-slate-500">
                  Managed by the authorized IPD/cleaning workflow.
                </span>
              </label>
            ) : (
              <BedSelect
                label={editing ? 'Availability Status' : 'Initial Bed Status *'}
                required
                value={form.status}
                onChange={(v) => set('status', v)}
                options={options.initialStatuses}
              />
            )}
            <BedSelect
              label="Patient Eligibility"
              value={form.eligibility}
              onChange={(v) => set('eligibility', v)}
              options={options.eligibility.map((o) => ({
                ...o,
                disabled:
                  room?.eligibility && room.eligibility !== 'ANY' && o.code !== room.eligibility,
              }))}
            />
          </div>
          <p className="mt-3 text-xs text-slate-500">
            Eligibility restrictions are checked during privileged assignment. Pediatric and
            maternity restrictions require an approved clinical qualification policy; no age or
            maternity decision is inferred here.
          </p>
        </section>
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Bed Equipment</h2>
          <div className="grid gap-3 sm:grid-cols-2">
            {options.equipment.map((o) => (
              <label className="flex gap-2 text-sm" key={o.code}>
                <input
                  type="checkbox"
                  checked={form.equipment.includes(o.code)}
                  onChange={(e) =>
                    set(
                      'equipment',
                      e.target.checked
                        ? [...form.equipment, o.code]
                        : form.equipment.filter((c) => c !== o.code),
                    )
                  }
                />
                {o.label}
              </label>
            ))}
          </div>
        </section>
        <section className="rounded-xl border bg-white p-5">
          <h2 className="mb-4 text-lg font-semibold">Administration</h2>
          <label className="flex gap-2 text-sm font-medium">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(e) => set('active', e.target.checked)}
            />
            Active Bed
          </label>
          <p className="mt-1 text-xs text-slate-500">
            Inactive beds cannot be allocated. Active status is separate from occupancy.
          </p>
          <label className="mt-4 block text-sm font-medium">
            Notes / Description
            <textarea
              className={bedControl}
              rows={4}
              maxLength={2000}
              value={form.notes}
              onChange={(e) => set('notes', e.target.value)}
            />
          </label>
          <p className="text-xs text-slate-500">
            Inventory information only. Do not enter patient-specific clinical notes.
          </p>
        </section>
        {!readOnly && (
          <button
            disabled={pending || (form.placement === 'room' && (roomLoading || Boolean(roomError)))}
            className="rounded-lg bg-blue-600 px-5 py-3 font-semibold text-white disabled:opacity-50"
            type="submit"
          >
            {pending ? 'Saving...' : 'Save Bed'}
          </button>
        )}
      </fieldset>
    </form>
  );
}
