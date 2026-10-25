import { useState, useRef } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { roomService } from '../../../api/room.api';
import { useRoomScope, useActiveWards } from './roomQueries';
import RoomForm from './RoomForm.jsx';
import { EMPTY_ROOM, roomPayload } from './roomValidation';
const base = '/hospital-admin/rooms';
export function RoomError({ error, retry }) {
  return (
    <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-4 text-red-800">
      {error?.message || 'Unable to load rooms.'}
      {retry && (
        <button className="ml-4 underline" onClick={retry}>
          Try again
        </button>
      )}
    </div>
  );
}
function Editor({ initial, wards, readOnly, id }) {
  const [form, setForm] = useState({
    ...EMPTY_ROOM,
    ...initial,
    facilities: initial?.facilities || '',
    notes: initial?.notes || '',
    roomName: initial?.roomName || '',
    eligibility: initial?.eligibility || 'ANY',
  });
  const [error, setError] = useState(null);
  const busy = useRef(false);
  const navigate = useNavigate();
  const client = useQueryClient();
  const { key } = useRoomScope();
  const mutation = useMutation({
    mutationFn: (body) => (id ? roomService.update(id, body) : roomService.create(body)),
    retry: false,
    onSuccess: async () => {
      await Promise.all([
        client.invalidateQueries({ queryKey: key }),
        client.invalidateQueries({ queryKey: ['receptionist', 'ipd'] }),
      ]);
      toast.success(id ? 'Room updated' : 'Room created');
      navigate(base);
    },
    onError: setError,
    onSettled: () => {
      busy.current = false;
    },
  });
  const submit = (event) => {
    event.preventDefault();
    if (busy.current) return;
    try {
      const body = roomPayload(form);
      setError(null);
      busy.current = true;
      mutation.mutate(body);
    } catch (e) {
      setError(e);
    }
  };
  return (
    <>
      {error && (
        <RoomError
          error={error}
          retry={
            error.code === 'CONCURRENT_MODIFICATION' ? () => window.location.reload() : undefined
          }
        />
      )}
      <RoomForm
        wardFixed={Boolean(id)}
        form={form}
        setForm={setForm}
        wards={wards}
        pending={mutation.isPending}
        readOnly={readOnly}
        onSubmit={submit}
      />
      {!mutation.isPending && (
        <Link className="mt-4 inline-block text-blue-700 underline" to={base}>
          {readOnly ? 'Back to Room List' : 'Cancel'}
        </Link>
      )}
    </>
  );
}
export default function RoomEditorPage({ readOnly = false }) {
  const { id } = useParams();
  const [params] = useSearchParams();
  const { key, branch } = useRoomScope();
  const wards = useActiveWards();
  const room = useQuery({
    queryKey: [...key, id],
    queryFn: () => roomService.get(id),
    enabled: Boolean(id && branch?.id),
    staleTime: 0,
  });
  if (!branch?.id)
    return <RoomError error={{ message: 'An authenticated assigned branch is required.' }} />;
  return (
    <div className="mx-auto max-w-4xl space-y-5">
      <Link className="text-blue-700 underline" to={base}>
        Back to Room List
      </Link>
      <h1 className="text-2xl font-bold">
        {readOnly ? 'Room Details' : id ? 'Edit Room' : 'Create Room'}
      </h1>
      <label className="block text-sm font-medium">
        Assigned Branch
        <input
          readOnly
          className="mt-1 block w-full rounded-lg border bg-slate-100 p-3"
          value={branch.name || branch.id}
        />
      </label>
      <p className="rounded-lg bg-amber-50 p-3 text-sm text-amber-900">
        Room tariffs are managed separately by the Hospital Owner. Saving does not create a tariff;
        confirm applicable pricing before admission.
      </p>
      {wards.isLoading || (id && room.isLoading) ? (
        <p role="status">Loading ward and room data-</p>
      ) : wards.isError || room.isError ? (
        <RoomError
          error={wards.error || room.error}
          retry={() => {
            wards.refetch();
            if (id) room.refetch();
          }}
        />
      ) : !id && !wards.data?.length ? (
        <p>No active wards are available in your assigned branch.</p>
      ) : (
        <Editor
          key={`${branch.id}-${id || 'new'}`}
          id={id}
          initial={id ? room.data : { ...EMPTY_ROOM, wardId: params.get('wardId') || '' }}
          wards={
            id && !wards.data?.some((w) => w.id === room.data?.wardId)
              ? [
                  ...(wards.data || []),
                  { id: room.data.wardId, name: 'Current ward (inactive)', code: room.data.wardId },
                ]
              : wards.data
          }
          readOnly={readOnly}
        />
      )}
    </div>
  );
}
