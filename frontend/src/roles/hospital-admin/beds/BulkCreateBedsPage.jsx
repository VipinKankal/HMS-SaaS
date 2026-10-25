import { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import { bedService } from '../../../api/bed.api';
import { useActiveWards } from '../rooms/roomQueries';
import { useBedScope, useBedOptions, useWardRooms, useBedMutation } from './bedQueries';
import { BedError, BedSelect, bedControl } from './BedFields';

export default function BulkCreateBedsPage() {
  const { branch } = useBedScope();
  const wards = useActiveWards();
  const options = useBedOptions();
  const [form, setForm] = useState({ wardId: '', roomId: '', prefix: 'B-', startingNumber: 1, count: 4, bedType: '', status: 'AVAILABLE', equipment: [], notes: '' });
  const rooms = useWardRooms(form.wardId);
  const navigate = useNavigate();
  const mutation = useBedMutation((body) => bedService.createBulk(body), {
    onSuccess: () => { toast.success('Beds created'); navigate('/hospital-admin/beds'); },
  });
  const room = rooms.data?.find((item) => item.id === form.roomId);
  const codes = useMemo(() => Array.from({ length: Math.min(25, Math.max(0, Number(form.count) || 0)) }, (_, i) => {
    const value = Number(form.startingNumber) + i;
    const pad = Number(form.startingNumber) < 10 && Number(form.startingNumber) + Number(form.count) - 1 < 10;
    return `${form.prefix}${pad ? String(value).padStart(2, '0') : value}`;
  }), [form.prefix, form.startingNumber, form.count]);
  const error = wards.error || options.error || rooms.error || mutation.error;
  if (!branch?.id) return <BedError error={{ message: 'An assigned branch is required.' }} />;
  if (wards.isLoading || options.isLoading) return <p role="status">Loading Bed options...</p>;
  const set = (key, value) => setForm((current) => ({ ...current, [key]: value }));
  const submit = (event) => {
    event.preventDefault();
    mutation.mutate({ ...form, startingNumber: Number(form.startingNumber), count: Number(form.count) });
  };
  return <div className="mx-auto max-w-3xl space-y-5">
    <Link className="text-blue-700 underline" to="/hospital-admin/beds">Back to Beds</Link>
    <h1 className="text-2xl font-bold">Bulk Create Beds</h1>
    <p className="rounded-lg bg-blue-50 p-3 text-sm">Creates physical inventory only. Occupancy and pricing remain controlled by existing workflows.</p>
    {error && <BedError error={error} retry={() => { wards.refetch(); options.refetch(); rooms.refetch(); }} />}
    <form onSubmit={submit} className="space-y-4 rounded-xl border bg-white p-5">
      <BedSelect label="Ward *" required value={form.wardId} onChange={(v) => setForm({ ...form, wardId: v, roomId: '' })} options={[{ code: '', label: 'Select active Ward' }, ...(wards.data || []).map((w) => ({ code: w.id, label: w.name }))]} />
      <BedSelect label="Room *" required disabled={!form.wardId} value={form.roomId} onChange={(v) => set('roomId', v)} options={[{ code: '', label: 'Select active Room' }, ...(rooms.data || []).map((r) => ({ code: r.id, label: `${r.roomNumber} (${r.actualBedCount}/${r.capacity ?? '—'})`, disabled: !r.capacity || r.actualBedCount >= r.capacity }))]} />
      {room && <p className="text-sm">Capacity: {room.actualBedCount} / {room.capacity}; remaining {Math.max(0, room.capacity - room.actualBedCount)}</p>}
      <div className="grid gap-4 sm:grid-cols-3">
        <label className="text-sm">Prefix<input className={bedControl} required maxLength={30} value={form.prefix} onChange={(e) => set('prefix', e.target.value)} /></label>
        <label className="text-sm">Starting number<input className={bedControl} type="number" min="1" value={form.startingNumber} onChange={(e) => set('startingNumber', e.target.value)} /></label>
        <label className="text-sm">Bed count (1–25)<input className={bedControl} type="number" min="1" max="25" value={form.count} onChange={(e) => set('count', e.target.value)} /></label>
      </div>
      <BedSelect label="Bed Type *" required value={form.bedType} onChange={(v) => set('bedType', v)} options={[{ code: '', label: 'Select Bed Type' }, ...(options.data?.bedTypes || [])]} />
      <BedSelect label="Initial Status" value={form.status} onChange={(v) => set('status', v)} options={options.data?.initialStatuses || []} />
      <fieldset><legend className="mb-2 text-sm font-medium">Common equipment</legend><div className="grid gap-2 sm:grid-cols-2">{(options.data?.equipment || []).map((o) => <label key={o.code} className="flex gap-2 text-sm"><input type="checkbox" checked={form.equipment.includes(o.code)} onChange={(e) => set('equipment', e.target.checked ? [...form.equipment, o.code] : form.equipment.filter((x) => x !== o.code))} />{o.label}</label>)}</div></fieldset>
      <label className="block text-sm">Notes<textarea className={bedControl} maxLength={2000} value={form.notes} onChange={(e) => set('notes', e.target.value)} /></label>
      <section className="rounded-lg bg-slate-50 p-4"><h2 className="font-semibold">Generated preview</h2><ol className="mt-2 grid grid-cols-2 gap-1 sm:grid-cols-4">{codes.map((code, i) => <li key={`${code}-${i}`}>{code}</li>)}</ol></section>
      {room && Number(form.count) > room.capacity - room.actualBedCount && <p role="alert" className="text-sm text-red-700">Requested count exceeds remaining room capacity.</p>}
      <button className="rounded-lg bg-blue-600 px-5 py-3 font-semibold text-white disabled:opacity-50" disabled={mutation.isPending || !room || Number(form.count) < 1 || Number(form.count) > 25 || Number(form.count) > room.capacity - room.actualBedCount}>{mutation.isPending ? 'Creating...' : `Create ${form.count} Beds`}</button>
    </form>
  </div>;
}
