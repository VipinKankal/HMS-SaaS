import { useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { clinicalService } from '../services/opd';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useToast } from '../hooks/useToast';

export default function ConsultationWorkspace() {
  const { visitId } = useParams();
  const [activeSection, setActiveSection] = useState('summary');
  const { showToast } = useToast();

  const { data: notes, isLoading, error } = useQuery({
    queryKey: ['clinical-notes', visitId],
    queryFn: () => clinicalService.getNotes(visitId),
    enabled: !!visitId,
  });

  const sections = [
    { key: 'summary', label: 'Patient Summary' },
    { key: 'vitals', label: 'Vitals' },
    { key: 'notes', label: 'Clinical Notes' },
    { key: 'diagnosis', label: 'Diagnosis' },
    { key: 'prescription', label: 'Prescription' },
    { key: 'orders', label: 'Lab/Rad Orders' },
    { key: 'followup', label: 'Follow-up' },
  ];

  const saveDraft = async () => {
    try {
      await clinicalService.saveDraft({ visitId, status: 'DRAFT' });
      showToast({ title: 'Success', description: 'Draft saved', type: 'success' });
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  const finalize = async () => {
    try {
      await clinicalService.finalize({ visitId, status: 'FINALIZED' });
      showToast({ title: 'Success', description: 'Consultation finalized', type: 'success' });
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  if (isLoading) {
    return (
      <div className="p-8 text-center">
        <p className="text-slate-500">Loading consultation...</p>
      </div>
    );
  }

  return (
    <div className="p-6">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Consultation Workspace</h1>
        <div className="flex gap-2">
          <Button onClick={saveDraft} disabled={!visitId} variant="outline">
            Save Draft
          </Button>
          <Button onClick={finalize} disabled={!visitId} variant="primary">
            Finalize
          </Button>
        </div>
      </div>

      <div className="flex gap-4">
        <nav className="w-64 border-r border-slate-200">
          <div className="p-4 border-b border-slate-200">
            <h3 className="text-sm font-semibold text-slate-700">Sections</h3>
          </div>
          <div className="p-2 space-y-1">
            {sections.map((section) => (
              <button
                key={section.key}
                onClick={() => setActiveSection(section.key)}
                className={`w-full text-left px-4 py-2 rounded-md text-sm transition-colors ${
                  activeSection === section.key
                    ? 'bg-brand-50 text-brand-600'
                    : 'text-slate-600 hover:bg-slate-50'
                }`}
              >
                {section.label}
              </button>
            ))}
          </div>
        </nav>

        <main className="flex-1 p-6 bg-white rounded-lg shadow-sm border border-slate-200">
          {activeSection === 'summary' && (
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-4">Patient Summary</h3>
              <p className="text-slate-500">Visit ID: {visitId || '—'}</p>
            </div>
          )}
          {activeSection === 'vitals' && (
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-4">Vitals</h3>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
                <div className="p-4 border border-slate-200 rounded-lg">
                  <div className="text-xs text-slate-500 uppercase">Temperature</div>
                  <div className="text-lg font-medium text-slate-900">98.6°F</div>
                </div>
                <div className="p-4 border border-slate-200 rounded-lg">
                  <div className="text-xs text-slate-500 uppercase">Blood Pressure</div>
                  <div className="text-lg font-medium text-slate-900">120/80</div>
                </div>
                <div className="p-4 border border-slate-200 rounded-lg">
                  <div className="text-xs text-slate-500 uppercase">Heart Rate</div>
                  <div className="text-lg font-medium text-slate-900">72 bpm</div>
                </div>
                <div className="p-4 border border-slate-200 rounded-lg">
                  <div className="text-xs text-slate-500 uppercase">Respiratory Rate</div>
                  <div className="text-lg font-medium text-slate-900">16 /min</div>
                </div>
              </div>
            </div>
          )}
          {activeSection === 'notes' && (
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-4">Clinical Notes</h3>
              <div className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">Chief Complaint</label>
                  <Input placeholder="Enter chief complaint..." />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">History</label>
                  <Input placeholder="Enter history..." />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">Examination</label>
                  <Input placeholder="Enter examination findings..." />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">Assessment</label>
                  <Input placeholder="Enter assessment..." />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700 mb-1">Plan</label>
                  <Input placeholder="Enter treatment plan..." />
                </div>
              </div>
            </div>
          )}
          {activeSection === 'diagnosis' && (
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-4">Diagnosis</h3>
              <div className="flex gap-4 items-end">
                <Input placeholder="Search diagnosis by name or code..." className="max-w-xs" />
                <Select
                  options={[
                    { value: 'SUSPECTED', label: 'Suspected' },
                    { value: 'ACTIVE', label: 'Active' },
                    { value: 'RESOLVED', label: 'Resolved' },
                  ]}
                  label="Status"
                />
                <Button variant="primary">Add Diagnosis</Button>
              </div>
            </div>
          )}
          {activeSection === 'prescription' && (
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-4">Prescription</h3>
              <p className="text-slate-500">Add prescription items here.</p>
            </div>
          )}
          {activeSection === 'orders' && (
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-4">Orders</h3>
              <p className="text-slate-500">Order laboratory and radiology tests.</p>
            </div>
          )}
          {activeSection === 'followup' && (
            <div>
              <h3 className="text-lg font-semibold text-slate-900 mb-4">Follow-up</h3>
              <p className="text-slate-500">Schedule follow-up appointments.</p>
            </div>
          )}
        </main>
      </div>
    </div>
  );
}