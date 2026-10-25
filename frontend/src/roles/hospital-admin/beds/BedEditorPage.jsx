import { useState, useRef } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { bedService } from '../../../api/bed.api';
import { useActiveWards } from '../rooms/roomQueries';
import { useBedScope, useBedOptions, useWardRooms, useBedMutation } from './bedQueries';
import { BedError } from './BedFields';
import BedForm from './BedForm';
import { EMPTY_BED, bedPayload } from './bedValidation';
const base = '/hospital-admin/beds';
function Editor({ initial, wards, options, id, readOnly }) {
  const [form, setForm] = useState({
    ...EMPTY_BED,
    ...initial,
    roomId: initial?.roomId || '',
    notes: initial?.notes || '',
    equipment: initial?.equipment || [],
    eligibility: initial?.eligibility || 'ANY',
  });
  const [error, setError] = useState(null);
  const busy = useRef(false);
  const navigate = useNavigate();
  const rooms = useWardRooms(form.wardId);
  const mutation = useBedMutation(
    (body) => (id ? bedService.update(id, body) : bedService.create(body)),
    {
      onSuccess: () => {
        toast.success(id ? 'Bed updated' : 'Bed created');
        navigate(base);
      },
      onError: setError,
      onSettled: () => {
        busy.current = false;
      },
    },
  );
  const cleaning = useBedMutation(() => bedService.completeCleaning(id), {
    onSuccess: () => {
      toast.success('Bed cleaning completed');
      navigate(base);
    },
    onError: setError,
  });
  const submit = (event) => {
    event.preventDefault();
    if (busy.current) return;
    try {
      const body = bedPayload(form, options);
      busy.current = true;
      setError(null);
      mutation.mutate(body);
    } catch (e) {
      setError(e);
    }
  };
  const wardOptions =
    id && !wards.some((w) => w.id === initial.wardId)
      ? [
          ...wards,
          { id: initial.wardId, name: initial.wardName || 'Current Ward (inactive)', code: '' },
        ]
      : wards;
  const roomOptions =
    id &&
    initial.roomId &&
    form.wardId === initial.wardId &&
    !rooms.data?.some((r) => r.id === initial.roomId)
      ? [
          ...(rooms.data || []),
          { id: initial.roomId, roomNumber: initial.roomNumber || 'Current Room (inactive)' },
        ]
      : rooms.data;
  return (
    <div className="space-y-5">
      {error && (
        <BedError
          error={error}
          retry={
            error.code === 'CONCURRENT_MODIFICATION' ? () => window.location.reload() : undefined
          }
        />
      )}
      {readOnly && (
        <section className="rounded-xl border bg-white p-5">
          <h2 className="font-semibold">Occupancy state: {form.status}</h2>
          <p className="text-sm">
            Administrative state: {form.active ? 'Active' : 'Inactive'}. Assignment, reservation and
            transfer remain in their privileged IPD workflows.
          </p>
          <p className="text-xs text-slate-500">
            Last updated:{' '}
            {initial.updatedAt ? new Date(initial.updatedAt).toLocaleString() : 'Unavailable'}
          </p>
          <div className="mt-3 flex gap-4">
            <Link className="text-blue-700 underline" to={`${base}/${id}/edit`}>
              Edit inventory / Activate or Deactivate
            </Link>
            {form.status === 'CLEANING' && form.active && (
              <button
                disabled={cleaning.isPending}
                className="text-blue-700 underline"
                onClick={() => cleaning.mutate()}
              >
                Mark cleaning complete
              </button>
            )}
          </div>
        </section>
      )}
      <BedForm
        form={form}
        setForm={setForm}
        wards={wardOptions}
        rooms={roomOptions}
        roomLoading={rooms.isLoading}
        roomError={rooms.error}
        retryRooms={rooms.refetch}
        options={options}
        pending={mutation.isPending || cleaning.isPending}
        readOnly={readOnly}
        editing={Boolean(id)}
        onSubmit={submit}
      />
      {!mutation.isPending && (
        <Link className="inline-block text-blue-700 underline" to={base}>
          {readOnly ? 'Back to Bed List' : 'Cancel'}
        </Link>
      )}
    </div>
  );
}
export default function BedEditorPage({ readOnly = false }) {
  const { id } = useParams();
  const [params] = useSearchParams();
  const { branch, key } = useBedScope();
  const wards = useActiveWards();
  const options = useBedOptions();
  const bed = useQuery({
    queryKey: [...key, 'detail', id],
    queryFn: () => bedService.get(id),
    enabled: Boolean(branch?.id && id),
    staleTime: 0,
  });
  if (!branch?.id)
    return <BedError error={{ message: 'An authenticated assigned branch is required.' }} />;
  const loading = wards.isLoading || options.isLoading || (id && bed.isLoading);
  const error = wards.error || options.error || bed.error;
  const initial = id
    ? { ...bed.data, placement: bed.data?.roomId ? 'room' : 'ward' }
    : {
        ...EMPTY_BED,
        wardId: params.get('wardId') || '',
        roomId: params.get('roomId') || '',
        placement: params.get('roomId') ? 'room' : params.get('wardId') ? 'ward' : 'room',
      };
  return (
    <div className="mx-auto max-w-4xl space-y-5">
      <Link className="text-blue-700 underline" to={base}>
        Back to Bed List
      </Link>
      <h1 className="text-2xl font-bold">
        {readOnly ? 'Bed Details' : id ? 'Edit Bed' : 'Add New Bed'}
      </h1>
      <label className="block text-sm font-medium">
        Assigned Branch
        <input
          readOnly
          className="mt-1 block w-full rounded-lg border bg-slate-100 p-3"
          value={branch.name || branch.id}
        />
      </label>
      <p className="rounded-lg bg-blue-50 p-3 text-sm text-blue-900">
        Physical inventory only. Saving a Bed does not create an admission or a price. Tariffs are
        managed separately by the Hospital Owner.
      </p>
      {loading ? (
        <p role="status">Loading Bed inventory...</p>
      ) : error ? (
        <BedError
          error={error}
          retry={() => {
            wards.refetch();
            options.refetch();
            if (id) bed.refetch();
          }}
        />
      ) : !id && !wards.data?.length ? (
        <p>No active Wards are available in this branch.</p>
      ) : (
        <Editor
          key={`${branch.id}-${id || 'new'}`}
          id={id}
          initial={initial}
          wards={wards.data || []}
          options={options.data}
          readOnly={readOnly}
        />
      )}
    </div>
  );
}
