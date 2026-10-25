import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { laboratoryApi } from '../../../api/laboratoryPricing.api';
import { useNavigate, useParams } from 'react-router-dom';

export default function LaboratoryPackageCompositionPage() {
  const client = useQueryClient();
  const navigate = useNavigate();
  const { id } = useParams();
  const [form, setForm] = useState({ testIds: [] });
  const [tests, setTests] = useState([]);
  const [selectedTestIds, setSelectedTestIds] = useState([]);
  const composition = useQuery({ queryKey: ['laboratory', 'composition', id], queryFn: () => laboratoryApi.packageComposition(id), enabled: !!id });
  const catalog = useQuery({ queryKey: ['laboratory', 'catalog-all'], queryFn: () => laboratoryApi.tests({ size: 200 }) });
  const save = useMutation({
    mutationFn: () => laboratoryApi.selectPackageTests(id, { testIds: selectedTestIds }),
    onSuccess: () => { client.invalidateQueries({ queryKey: ['laboratory'] }); setSelectedTestIds([]); },
  });
  const error = composition.error || catalog.error || save.error;
  const items = composition.data?.items || [];
  const allTests = (catalog.data?.items || catalog.data?.content || []);
  return (
    <div className="space-y-5">
      <header>
        <h1 className="text-2xl font-bold">Package Composition</h1>
        <p>Included tests for this composition version. Changing tests creates a new version.</p>
      </header>
      {error && <p role="alert" className="text-red-700">{error.response?.data?.message || error.message}</p>}
      <div className="overflow-auto rounded-xl border bg-white">
        <table className="w-full text-left text-sm">
          <thead><tr><th>Test</th><th>Code</th><th className="w-40">Version</th></tr></thead>
          <tbody>
            {items.map((it) => (
              <tr key={it.testId} className="border-t">
                <td className="p-3">{it.testNameSnapshot}</td><td className="p-3">{it.testCodeSnapshot}</td>
                <td className="p-3">v{(composition.data?.versionNumber || 1)}</td>
              </tr>
            ))}
            {items.length === 0 && <tr><td colSpan="3" className="p-4">No tests in this composition.</td></tr>}
          </tbody>
        </table>
      </div>
      <div className="rounded-xl border bg-white p-4">
        <h2 className="font-semibold mb-3">Revise composition</h2>
        <p className="text-xs text-slate-500 mb-3">Select tests for the next composition version.</p>
        <div className="overflow-auto max-h-60 rounded border border-slate-300 p-2 mb-3">
          {allTests.map((t) => (
            <label key={t.id} className="flex items-center gap-2 p-1 hover:bg-slate-50 rounded">
              <input type="checkbox" checked={selectedTestIds.includes(t.id)} onChange={(e) => {
                setSelectedTestIds(e.target.checked ? [...selectedTestIds, t.id] : selectedTestIds.filter((x) => x !== t.id));
              }} />
              <span>{t.code} — {t.name}</span>
            </label>
          ))}
        </div>
        <button disabled={save.isPending || selectedTestIds.length === 0} className="rounded bg-blue-700 px-4 py-2 text-white" onClick={() => save.mutate()}>Save new composition version</button>
        <p className="text-xs text-slate-500">{selectedTestIds.length} test(s) selected</p>
      </div>
    </div>
  );
}
