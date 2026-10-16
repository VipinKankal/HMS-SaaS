import { useState } from 'react';
import { clinicalService } from '../services/opd';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { useToast } from '../hooks/useToast';

export default function ClinicalNotes() {
  const [chiefComplaint, setChiefComplaint] = useState('');
  const [history, setHistory] = useState('');
  const [examination, setExamination] = useState('');
  const [assessment, setAssessment] = useState('');
  const [plan, setPlan] = useState('');
  const [additionalNotes, setAdditionalNotes] = useState('');
  const { showToast } = useToast();

  const saveDraft = async () => {
    try {
      await clinicalService.saveDraft({
        chiefComplaint,
        history,
        examination,
        assessment,
        plan,
        additionalNotes,
        status: 'DRAFT',
      });
      showToast({ title: 'Success', description: 'Clinical notes saved as draft', type: 'success' });
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  const finalize = async () => {
    try {
      await clinicalService.finalize({
        chiefComplaint,
        history,
        examination,
        assessment,
        plan,
        additionalNotes,
        status: 'FINALIZED',
      });
      showToast({ title: 'Success', description: 'Clinical notes finalized', type: 'success' });
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  return (
    <div className="p-6 max-w-3xl">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Clinical Notes</h1>
      </div>

      <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200 space-y-6">
        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Chief Complaint</label>
          <Input
            value={chiefComplaint}
            onChange={(e) => setChiefComplaint(e.target.value)}
            placeholder="Enter chief complaint..."
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">History</label>
          <Input
            value={history}
            onChange={(e) => setHistory(e.target.value)}
            placeholder="Enter patient history..."
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Examination</label>
          <Input
            value={examination}
            onChange={(e) => setExamination(e.target.value)}
            placeholder="Enter examination findings..."
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Assessment</label>
          <Input
            value={assessment}
            onChange={(e) => setAssessment(e.target.value)}
            placeholder="Enter clinical assessment..."
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Plan</label>
          <Input
            value={plan}
            onChange={(e) => setPlan(e.target.value)}
            placeholder="Enter treatment plan..."
          />
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Additional Notes</label>
          <Input
            value={additionalNotes}
            onChange={(e) => setAdditionalNotes(e.target.value)}
            placeholder="Enter additional notes..."
          />
        </div>

        <div className="flex gap-3 pt-4 border-t border-slate-200">
          <Button onClick={saveDraft} variant="outline">Save Draft</Button>
          <Button onClick={finalize} variant="primary">Finalize</Button>
        </div>
      </div>
    </div>
  );
}