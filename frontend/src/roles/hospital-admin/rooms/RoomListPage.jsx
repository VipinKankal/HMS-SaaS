import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { roomService } from '../../../api/room.api';
import { RoomError } from './RoomEditorPage';
import { useRoomScope, useActiveWards } from './roomQueries';
import { CATEGORIES } from './roomValidation';
export default function RoomListPage() {
  const { key, branch } = useRoomScope();
  const [page, setPage] = useState(0);
  const [wardId, setWard] = useState('');
  const [status, setStatus] = useState('');
  const [roomType, setRoomType] = useState('');
  const [search, setSearch] = useState('');
  const wards = useActiveWards();
  const query = useQuery({
    queryKey: [...key, 'list', page, wardId, status, roomType, search],
    enabled: Boolean(branch?.id),
    queryFn: () =>
      roomService.list({
        page,
        size: 20,
        wardId: wardId || undefined,
        status: status || undefined,
        roomType: roomType || undefined,
        search: search || undefined,
      }),
  });
  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold">Ward &amp; Bed Management - Rooms</h1>
          <p className="text-sm text-slate-600">
            {branch?.name || 'Assigned branch'} - Physical configuration
          </p>
        </div>
        <Link
          className="rounded-lg bg-blue-600 px-4 py-2 text-white"
          to={`new${wardId ? `?wardId=${wardId}` : ''}`}
        >
          Create Room
        </Link>
        <Link className="rounded-lg border border-blue-600 px-4 py-2 text-blue-700" to="bulk">Bulk Create</Link>
      </div>
      <div className="flex flex-wrap gap-3">
        <label>Search<input aria-label="Search rooms" className="ml-2 rounded border p-2" placeholder="Number or name" value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); }} /></label>
        <label>
          Ward
          <select
            className="ml-2 rounded border p-2"
            value={wardId}
            onChange={(e) => {
              setWard(e.target.value);
              setPage(0);
            }}
          >
            <option value="">All wards</option>
            {wards.data?.map((w) => (
              <option key={w.id} value={w.id}>
                {w.name} ({w.code})
              </option>
            ))}
          </select>
        </label>
        <label>
          Status
          <select
            className="ml-2 rounded border p-2"
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(0);
            }}
          >
            <option value="">All statuses</option>
            <option>ACTIVE</option>
            <option>INACTIVE</option>
          </select>
        </label>
        <label>Room Type<select className="ml-2 rounded border p-2" value={roomType} onChange={(e) => { setRoomType(e.target.value); setPage(0); }}><option value="">All room types</option>{CATEGORIES.map((type) => <option key={type}>{type}</option>)}</select></label>
      </div>
      {wards.isError && <RoomError error={wards.error} retry={wards.refetch} />}
      {!branch?.id ? (
        <RoomError error={{ message: 'An assigned branch is required.' }} />
      ) : query.isLoading ? (
        <p role="status">Loading rooms-</p>
      ) : query.isError ? (
        <RoomError error={query.error} retry={query.refetch} />
      ) : (
        <>
          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50">
                <tr>
                  {[
                    'Number',
                    'Name',
                    'Ward',
                    'Floor / Location',
                    'Category',
                    'Capacity',
                    'Beds',
                    'Available',
                    'Occupied',
                    'Status',
                    'Actions',
                  ].map((h) => (
                    <th className="p-3" key={h}>
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {query.data?.content.map((r) => (
                  <tr className="border-t" key={r.id}>
                    {[
                      r.roomNumber,
                      r.roomName || '-',
                      wards.data?.find((w) => w.id === r.wardId)?.name || r.wardId,
                      r.location || '-',
                      r.roomType,
                      r.capacity ?? 'Not configured',
                      r.actualBedCount,
                      r.availableBedCount,
                      r.occupiedBedCount,
                      r.status,
                    ].map((value, i) => (
                      <td key={i} className="p-3">
                        {value}
                      </td>
                    ))}
                    <td className="space-x-3 whitespace-nowrap p-3">
                      <Link className="text-blue-700 underline" to={r.id}>
                        View Room
                      </Link>
                      <Link className="text-blue-700 underline" to={`${r.id}/edit`}>
                        Edit / Status
                      </Link>
                      <Link className="text-blue-700 underline" to={`${r.id}/beds`}>
                        Open Bed Management
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!query.data?.content.length && (
              <p className="p-6 text-slate-500">No rooms found. Create a room in an active ward.</p>
            )}
          </div>
          <div className="flex items-center gap-4">
            <button disabled={page === 0} onClick={() => setPage(page - 1)}>
              Previous
            </button>
            <span>
              Page {page + 1} of {Math.max(1, query.data?.totalPages || 0)}
            </span>
            <button
              disabled={page + 1 >= (query.data?.totalPages || 0)}
              onClick={() => setPage(page + 1)}
            >
              Next
            </button>
          </div>
        </>
      )}
    </div>
  );
}
