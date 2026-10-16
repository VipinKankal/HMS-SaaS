import { useState } from 'react';
import { clinicalService } from '../services/opd';
import { Input } from '../components/Input';
import { Button } from '../components/Button';
import { Select } from '../components/Select';
import { useToast } from '../hooks/useToast';

export default function DiagnosisSearch() {
  const [searchQuery, setSearchQuery] = useState('');
  const [results, setResults] = useState([]);
  const [selectedDiagnosis, setSelectedDiagnosis] = useState(null);
  const [status, setStatus] = useState('SUSPECTED');
  const { showToast } = useToast();

  const searchDiagnoses = async () => {
    if (!searchQuery.trim()) return;
    try {
      const result = await clinicalService.searchDiagnoses(searchQuery);
      setResults(result?.items || result?.data || []);
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  const addDiagnosis = async () => {
    if (!selectedDiagnosis) return;
    try {
      showToast({ title: 'Success', description: 'Diagnosis added', type: 'success' });
      setSelectedDiagnosis(null);
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  return (
    <div className="p-6 max-w-2xl">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Diagnosis Search</h1>
      </div>

      <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
        <div className="space-y-4">
          <div className="flex gap-2">
            <Input
              placeholder="Search diagnosis by name or code..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="flex-1"
            />
            <Button onClick={searchDiagnoses} variant="primary">Search</Button>
          </div>

          {results.length > 0 && (
            <div className="border border-slate-200 rounded-lg">
              <div className="bg-slate-50 px-3 py-2 border-b border-slate-200">
                <p className="text-xs font-medium text-slate-500 uppercase">Search Results</p>
              </div>
              <div className="divide-y divide-slate-200">
                {results.map((dx) => (
                  <div key={dx.code || dx.id} className="px-3 py-3 hover:bg-slate-50 cursor-pointer" onClick={() => setSelectedDiagnosis(dx)}>
                    <div className="font-medium text-slate-900">{dx.name || dx.diagnosis}</div>
                    <div className="text-xs text-slate-500">{dx.code || '—'} • {dx.status || 'ACTIVE'}</div>
                  </div>
                ))}
              </div>
            </div>
          )}

          {selectedDiagnosis && (
            <div className="mt-4 p-4 bg-brand-50 border border-brand-100 rounded-lg">
              <h3 className="text-sm font-medium text-brand-900 mb-2">Selected Diagnosis</h3>
              <p className="text-sm text-brand-700">{selectedDiagnosis.name || selectedDiagnosis.diagnosis}</p>
              <div className="flex gap-2 mt-2">
                <Select
                  options={[
                    { value: 'SUSPECTED', label: 'Suspected' },
                    { value: 'ACTIVE', label: 'Active' },
                    { value: 'RESOLVED', label: 'Resolved' },
                  ]}
                  value={status}
                  onChange={(v) => setStatus(v)}
                  label="Status"
                  className="max-w-xs"
                />
                <Button onClick={addDiagnosis} variant="primary">Add to Visit</Button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}