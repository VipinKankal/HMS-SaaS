import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { roomService } from '../../../api/room.api';
import { RoomError } from './RoomEditorPage';
import { useRoomScope } from './roomQueries';
export default function RoomBedsPage() {
  const { id } = useParams();
  const { key, branch } = useRoomScope();
  const [page, setPage] = useState(0);
  const query = useQuery({
    queryKey: [...key, id, 'beds', page],
    enabled: Boolean(branch?.id),
    queryFn: async () => {
      const room = await roomService.get(id);
      return { room, beds: await roomService.beds({ roomId: id, page, size: 20 }) };
    },
  });
  return (
    <div className="space-y-5">
      <Link className="text-blue-700 underline" to="/hospital-admin/rooms">
        Back to Room List
      </Link>
      <h1 className="text-2xl font-bold">Room Bed Management</h1>
      {query.data?.room && (
        <Link
          className="inline-block rounded-lg bg-blue-600 px-4 py-2 text-white"
          to={`/hospital-admin/beds/new?wardId=${query.data.room.wardId}&roomId=${id}`}
        >
          Add New Bed
        </Link>
      )}
      <Link className="ml-4 text-blue-700 underline" to="/hospital-admin/beds">
        Open Bed Inventory
      </Link>
      <p>
        Configure Beds through Bed Inventory. Clinical assignment and transfer remain in their
        authorized workflows.
      </p>
      {!branch?.id ? (
        <RoomError error={{ message: 'An assigned branch is required.' }} />
      ) : query.isLoading ? (
        <p role="status">Loading beds-</p>
      ) : query.isError ? (
        <RoomError error={query.error} retry={query.refetch} />
      ) : (
        <>
          <h2>
            Room {query.data.room.roomNumber} - Capacity{' '}
            {query.data.room.capacity ?? 'Not configured'}
          </h2>
          <div className="rounded-xl border bg-white p-5">
            {query.data.beds.content.length ? (
              <ul>
                {query.data.beds.content.map((b) => (
                  <li className="border-b py-3" key={b.id}>
                    {b.bedNumber} - {b.bedType} - {b.status}
                  </li>
                ))}
              </ul>
            ) : (
              <p>No beds are configured in this room.</p>
            )}
          </div>
          <div className="flex gap-4">
            <button disabled={!page} onClick={() => setPage(page - 1)}>
              Previous
            </button>
            <span>Page {page + 1}</span>
            <button
              disabled={page + 1 >= query.data.beds.totalPages}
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
