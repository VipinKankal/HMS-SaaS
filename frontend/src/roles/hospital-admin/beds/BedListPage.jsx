import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { bedService } from '../../../api/bed.api';
import { useActiveWards } from '../rooms/roomQueries';
import { useBedScope, useBedOptions, useWardRooms } from './bedQueries';
import { BedError, BedSelect, bedControl } from './BedFields';
export default function BedListPage() {
  const { branch, key } = useBedScope();
  const wards = useActiveWards();
  const options = useBedOptions();
  const [filters, setFilters] = useState({
    wardId: '',
    roomId: '',
    bedType: '',
    status: '',
    active: '',
    search: '',
  });
  const [page, setPage] = useState(0);
  const rooms = useWardRooms(filters.wardId);
  const change = (name, value) => {
    setFilters({ ...filters, [name]: value, ...(name === 'wardId' ? { roomId: '' } : {}) });
    setPage(0);
  };
  const query = useQuery({
    queryKey: [...key, 'list', filters, page],
    enabled: Boolean(branch?.id),
    queryFn: () =>
      bedService.list({
        ...Object.fromEntries(Object.entries(filters).filter(([, v]) => v !== '')),
        page,
        size: 20,
      }),
  });
  const all = (label) => ({ code: '', label });
  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold">Ward &amp; Bed Management - Beds</h1>
          <p className="text-sm text-slate-600">
            {branch?.name || 'Assigned branch'} - Inventory and occupancy visibility
          </p>
        </div>
        <div className="flex gap-4">
          <Link className="text-blue-700 underline" to="/hospital-admin/rooms">
            Rooms
          </Link>
          <Link
            className="rounded-lg bg-blue-600 px-4 py-2 text-white"
            to={`new${filters.wardId ? `?wardId=${filters.wardId}` : ''}`}
          >
            Add New Bed
          </Link>
          <Link className="rounded-lg border border-blue-600 px-4 py-2 text-blue-700" to="bulk">Bulk Create</Link>
        </div>
      </div>
      <div className="grid gap-3 rounded-xl border bg-white p-4 sm:grid-cols-2 lg:grid-cols-3">
        <BedSelect
          label="Filter Ward"
          value={filters.wardId}
          onChange={(v) => change('wardId', v)}
          options={[
            all('All Wards'),
            ...(wards.data || []).map((w) => ({
              code: w.id,
              label: `${w.name} (${w.code || 'No code'})`,
            })),
          ]}
        />
        <BedSelect
          label="Filter Room"
          disabled={!filters.wardId || rooms.isLoading}
          value={filters.roomId}
          onChange={(v) => change('roomId', v)}
          options={[
            all('All placements'),
            ...(rooms.data || []).map((r) => ({ code: r.id, label: r.roomNumber })),
          ]}
        />
        <BedSelect
          label="Filter Bed Type"
          value={filters.bedType}
          onChange={(v) => change('bedType', v)}
          options={[all('All Bed Types'), ...(options.data?.bedTypes || [])]}
        />
        <BedSelect
          label="Filter Availability Status"
          value={filters.status}
          onChange={(v) => change('status', v)}
          options={[
            all('All availability states'),
            ...(options.data?.availabilityStatuses || []).map((c) => ({ code: c, label: c })),
          ]}
        />
        <BedSelect
          label="Filter Active Status"
          value={filters.active}
          onChange={(v) => change('active', v)}
          options={[
            all('Active and Inactive'),
            { code: 'true', label: 'Active' },
            { code: 'false', label: 'Inactive' },
          ]}
        />
        <label className="text-sm font-medium">
          Search Bed Number
          <input
            className={bedControl}
            maxLength={50}
            value={filters.search}
            onChange={(e) => change('search', e.target.value)}
          />
        </label>
      </div>
      {(wards.error || options.error || rooms.error) && (
        <BedError
          error={wards.error || options.error || rooms.error}
          retry={() => {
            wards.refetch();
            options.refetch();
            if (filters.wardId) rooms.refetch();
          }}
        />
      )}
      {!branch?.id ? (
        <BedError error={{ message: 'An assigned branch is required.' }} />
      ) : query.isLoading ? (
        <p role="status">Loading Beds...</p>
      ) : query.isError ? (
        <BedError error={query.error} retry={query.refetch} />
      ) : (
        <>
          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50">
                <tr>
                  {[
                    'Bed Number',
                    'Type',
                    'Ward',
                    'Room / Direct Ward',
                    'Branch',
                    'Availability',
                    'Administrative State',
                    'Eligibility',
                    'Equipment',
                    'Last Updated',
                    'Actions',
                  ].map((h) => (
                    <th className="p-3" key={h}>
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {query.data?.content.map((b) => (
                  <tr className="border-t" key={b.id}>
                    {[
                      b.bedNumber,
                      b.bedType,
                      b.wardName || b.wardId,
                      b.roomId ? b.roomNumber || b.roomId : 'Direct Ward',
                      branch?.name || b.branchId,
                      b.status,
                      b.active ? 'Active' : 'Inactive',
                      b.eligibility || 'ANY',
                      (b.equipment || []).join(', ') || '-',
                      b.updatedAt ? new Date(b.updatedAt).toLocaleString() : '-',
                    ].map((value, i) => (
                      <td className="p-3" key={i}>
                        {value}
                      </td>
                    ))}
                    <td className="whitespace-nowrap p-3">
                      <Link className="mr-3 text-blue-700 underline" to={b.id}>
                        View / Occupancy
                      </Link>
                      <Link className="text-blue-700 underline" to={`${b.id}/edit`}>
                        Edit / Active State
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!query.data?.content.length && (
              <p className="p-6 text-slate-500">No Beds match these filters.</p>
            )}
          </div>
          <div className="flex gap-4">
            <button disabled={!page} onClick={() => setPage(page - 1)}>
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
