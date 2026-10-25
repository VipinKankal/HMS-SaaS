import { useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { roomService } from '../../../api/room.api';
import { CATEGORIES } from './roomValidation';
import { RoomError } from './RoomEditorPage';
import { useActiveWards, useRoomScope } from './roomQueries';

export default function BulkCreateRoomsPage() {
  const { key, branch } = useRoomScope();
  const wards = useActiveWards();
  const [form, setForm] = useState({ wardId: '', prefix: 'R-', startingNumber: '101', count: '3', roomType: 'GENERAL', capacity: '4', eligibility: 'ANY' });
  const client = useQueryClient();
  const navigate = useNavigate();
  const numbers = useMemo(() => {
    const count = Math.min(25, Math.max(0, Number(form.count) || 0));
    return Array.from({ length: count }, (_, i) => `${form.prefix}${(Number(form.startingNumber) || 0) + i}`);
  }, [form]);
  const mutation = useMutation({
    mutationFn: roomService.createBulk,
    retry: false,
    onSuccess: async (data) => {
      await client.invalidateQueries({ queryKey: key });
      toast.success(`${data.length} rooms created`);
      navigate('/hospital-admin/rooms');
    },
  });
  const update = (name) => (event) => setForm((previous) => ({ ...previous, [name]: event.target.value }));
  const submit = (event) => {
    event.preventDefault();
    const count = Number(form.count);
    const start = Number(form.startingNumber);
    const capacity = Number(form.capacity);
    if (!form.wardId || !form.prefix.trim() || !Number.isInteger(count) || count < 1 || count > 25 || !Number.isInteger(start) || start < 1 || !Number.isInteger(capacity) || capacity < 1 || capacity > 50) return;
    if (new Set(numbers.map((n) => n.trim().toLowerCase())).size !== numbers.length) return;
    mutation.mutate({ ...form, prefix: form.prefix.trim(), startingNumber: start, count, capacity, location: '' });
  };
  if (!branch?.id) return <RoomError error={{ message: 'An authenticated assigned branch is required.' }} />;
  if (wards.isLoading) return <p role="status">Loading active wards…</p>;
  if (wards.isError) return <RoomError error={wards.error} retry={wards.refetch} />;
  return <div className="mx-auto max-w-3xl space-y-5">
    <Link className="text-blue-700 underline" to="/hospital-admin/rooms">Back to Room List</Link>
    <h1 className="text-2xl font-bold">Bulk Create Rooms</h1>
    {mutation.isError && <RoomError error={mutation.error} />}
    <form onSubmit={submit} className="space-y-4 rounded-xl border bg-white p-5">
      <label className="block">Ward<select required className="mt-1 block w-full rounded border p-2" value={form.wardId} onChange={update('wardId')}><option value="">Select active ward</option>{wards.data?.map((w) => <option key={w.id} value={w.id}>{w.name} ({w.code})</option>)}</select></label>
      <div className="grid gap-4 sm:grid-cols-2">
        <label>Room Number Prefix<input required maxLength={40} className="mt-1 block w-full rounded border p-2" value={form.prefix} onChange={update('prefix')} /></label>
        <label>Starting Number<input required type="number" min="1" className="mt-1 block w-full rounded border p-2" value={form.startingNumber} onChange={update('startingNumber')} /></label>
        <label>Number of Rooms<input required type="number" min="1" max="25" className="mt-1 block w-full rounded border p-2" value={form.count} onChange={update('count')} /></label>
        <label>Room Type<select className="mt-1 block w-full rounded border p-2" value={form.roomType} onChange={update('roomType')}>{CATEGORIES.map((c) => <option key={c}>{c}</option>)}</select></label>
        <label>Max Bed Capacity<input required type="number" min="1" max="50" className="mt-1 block w-full rounded border p-2" value={form.capacity} onChange={update('capacity')} /></label>
        <label>Gender Policy<select className="mt-1 block w-full rounded border p-2" value={form.eligibility} onChange={update('eligibility')}><option>ANY</option><option>MALE</option><option>FEMALE</option><option>PEDIATRIC</option><option>MATERNITY</option></select></label>
      </div>
      <section aria-label="Generated room number preview" className="rounded-lg bg-slate-50 p-4"><h2 className="font-semibold">Preview ({numbers.length})</h2><ul className="mt-2 flex flex-wrap gap-2">{numbers.map((n, i) => <li className="rounded border bg-white px-3 py-1" key={`${n}-${i}`}>{n}</li>)}</ul></section>
      <button disabled={mutation.isPending || !numbers.length || numbers.length > 25} className="rounded bg-blue-600 px-4 py-2 text-white disabled:opacity-50">{mutation.isPending ? 'Creating…' : 'Create Rooms'}</button>
    </form>
  </div>;
}
