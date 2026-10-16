import { useState } from 'react';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useToast } from '../hooks/useToast';

const initialItem = {
  medicine: '',
  dosage: '',
  frequency: '',
  route: '',
  duration: '',
  instructions: '',
};

export default function PrescriptionManager() {
  const [items, setItems] = useState([initialItem]);
  const { showToast } = useToast();

  const addItem = () => {
    setItems([...items, initialItem]);
  };

  const removeItem = (index) => {
    setItems(items.filter((_, i) => i !== index));
  };

  const saveDraft = () => {
    showToast({ title: 'Success', description: 'Prescription saved as draft', type: 'success' });
  };

  const activate = () => {
    showToast({ title: 'Success', description: 'Prescription activated', type: 'success' });
  };

  const complete = () => {
    showToast({ title: 'Success', description: 'Prescription completed', type: 'success' });
  };

  const cancel = () => {
    showToast({ title: 'Success', description: 'Prescription cancelled', type: 'success' });
  };

  return (
    <div className="p-6 max-w-3xl">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Prescription</h1>
      </div>

      <div className="bg-white p-6 rounded-lg shadow-sm border border-slate-200">
        <div className="flex items-center justify-between mb-6">
          <div>
            <p className="text-sm text-slate-500">Patient</p>
            <p className="font-medium text-slate-900">John Doe</p>
          </div>
          <div>
            <p className="text-sm text-slate-500">Doctor</p>
            <p className="font-medium text-slate-900">Dr. Smith</p>
          </div>
          <div>
            <p className="text-sm text-slate-500">Date</p>
            <p className="font-medium text-slate-900">Today</p>
          </div>
        </div>

        <div className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-6 gap-4 mb-2">
            <div className="font-medium text-slate-700 text-sm">Medicine</div>
            <div className="font-medium text-slate-700 text-sm">Dosage</div>
            <div className="font-medium text-slate-700 text-sm">Frequency</div>
            <div className="font-medium text-slate-700 text-sm">Route</div>
            <div className="font-medium text-slate-700 text-sm">Duration</div>
            <div className="font-medium text-slate-700 text-sm">Instructions</div>
          </div>

          {items.map((item, index) => (
            <div key={index} className="grid grid-cols-1 md:grid-cols-6 gap-4 p-3 border border-slate-200 rounded-lg bg-white">
              <Input value={item.medicine} onChange={(e) => {
                const newItems = [...items];
                newItems[index].medicine = e.target.value;
                setItems(newItems);
              }} placeholder="Medicine" />
              <Input value={item.dosage} onChange={(e) => {
                const newItems = [...items];
                newItems[index].dosage = e.target.value;
                setItems(newItems);
              }} placeholder="Dosage" />
              <Input value={item.frequency} onChange={(e) => {
                const newItems = [...items];
                newItems[index].frequency = e.target.value;
                setItems(newItems);
              }} placeholder="Frequency" />
              <Select
                options={[
                  { value: 'ORAL', label: 'Oral' },
                  { value: 'IV', label: 'IV' },
                  { value: 'IM', label: 'IM' },
                  { value: 'TOPICAL', label: 'Topical' },
                ]}
                value={item.route}
                onChange={(v) => {
                  const newItems = [...items];
                  newItems[index].route = v;
                  setItems(newItems);
                }}
              />
              <Input value={item.duration} onChange={(e) => {
                const newItems = [...items];
                newItems[index].duration = e.target.value;
                setItems(newItems);
              }} placeholder="Duration" />
              <Input value={item.instructions} onChange={(e) => {
                const newItems = [...items];
                newItems[index].instructions = e.target.value;
                setItems(newItems);
              }} placeholder="Instructions" />
              <Button
                variant="danger"
                size="sm"
                onClick={() => removeItem(index)}
                className="h-9 mt-6"
              >
                Remove
              </Button>
            </div>
          ))}

          <Button onClick={addItem} variant="outline" size="sm" className="mt-4">
            + Add Medication
          </Button>
        </div>

        <div className="flex gap-3 mt-8 pt-6 border-t border-slate-200">
          <Button onClick={saveDraft} variant="outline">Save Draft</Button>
          <Button onClick={activate} variant="outline">Activate</Button>
          <Button onClick={complete} variant="primary">Complete</Button>
          <Button onClick={cancel} variant="danger">Cancel</Button>
        </div>
      </div>
    </div>
  );
}