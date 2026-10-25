import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';
import { useNavigate } from 'react-router-dom';

export default function LaboratoryPackagesPage() {
  const client = useQueryClient();
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState('');
  const [search, setSearch] = useState('');
  const packages = useQuery({
    queryKey: ['laboratory', 'packages', status, page, search],
    queryFn: () => laboratoryApi.packages({ status: status || undefined, page, size: 20, search }),
  });
  const create = useMutation({
    mutationFn: laboratoryApi.createPackage,
    onSuccess: () => { client.invalidateQueries({ queryKey: ['laboratory'] }); navigate('/hospital-admin/laboratory-packages'); },
  });
  const setPkgStatus = useMutation({
    mutationFn: ({ id, state }) => laboratoryApi.packageStatus(id, state),
    onSuccess: () => client.invalidateQueries({ queryKey: ['laboratory'] }),
  });
  const error = packages.error || create.error || setPkgStatus.error;
  const rows = (packages.data?.content || packages.data || []);
  const filtered = rows.filter((p) => `${p.code} ${p.name}`.toLowerCase().includes(search.toLowerCase()));
  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">Laboratory Packages</h1>
        <p>Package catalog. The Hospital Owner publishes package prices.</p>
      </header>
      {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
      <div className="flex flex-wrap gap-3">
        <button className="rounded bg-blue-700 px-4 py-2 text-white" onClick={() => navigate('/hospital-admin/laboratory-packages/new')}>Create package</button>
        <label>Status <select className="rounded border p-2" value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }}>
          <option value="">All</option><option>ACTIVE</option><option>INACTIVE</option>
        </select></label>
        <label>Search <input className="rounded border p-2" value={search} onChange={(e) => setSearch(e.target.value)} /></label>
      </div>
      {packages.isLoading ? <p role="status">Loading packages…</p> : (
        <div className="overflow-auto rounded-xl border bg-white">
          <table className="w-full text-left">
            <thead><tr><th>Code</th><th>Name</th><th>Version</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>
              {filtered.map((p) => (
                <tr key={p.id} className="border-t">
                  <td className="p-3">{p.code}</td><td>{p.name}</td><td>{p.currentCompositionVersion}</td>
                  <td>{p.catalogStatus}</td>
                  <td className="p-3">
                    <button onClick={() => navigate(`/hospital-admin/laboratory-packages/${p.id}`)}>Edit</button>
                    <button className="ml-4" onClick={() => setPkgStatus.mutate({ id: p.id, state: p.catalogStatus === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE' })}>
                      {p.catalogStatus === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                    </button>
                    <button className="ml-4" onClick={() => navigate(`/hospital-admin/laboratory-packages/${p.id}/composition`)}>Composition</button>
                  </td>
                </tr>
              ))}
              {filtered.length === 0 && <tr><td colSpan="5" className="p-4">No packages found.</td></tr>}
            </tbody>
          </table>
        </div>
      )}
      <div className="flex gap-4">
        <button disabled={!page} onClick={() => setPage(page - 1)}>Previous</button>
        <span>Page {page + 1}</span>
        <button disabled={page + 1 >= (packages.data?.totalPages || 1)} onClick={() => setPage(page + 1)}>Next</button>
      </div>
    </div>
  );
}
