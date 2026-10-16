import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { appointmentService } from '../services/appointment';
import { doctorService } from '../services/doctor';
import { Button } from '../components/Button';
import { Select } from '../components/Select';
import { Input } from '../components/Input';
import { useToast } from '../hooks/useToast';
import { toDateTimeLocal } from '../lib/utils';

export default function AppointmentBooking() {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [step, setStep] = useState(1);
  const [formData, setFormData] = useState({
    patientId: '',
    branchId: '',
    departmentId: '',
    doctorId: '',
    appointmentType: '',
    date: '',
    slotId: '',
  });
  const [doctors, setDoctors] = useState([]);
  const [availableSlots, setAvailableSlots] = useState([]);
  const [loading, setLoading] = useState(false);

  const totalSteps = 7;

  const handleNext = (data) => {
    setFormData((prev) => ({ ...prev, ...data }));
    setStep((prev) => prev + 1);
  };

  const loadDoctors = async (branchId, departmentId) => {
    try {
      const result = await doctorService.list({ branchId, departmentId });
      setDoctors(result?.items || result?.data || []);
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  const loadAvailableSlots = async () => {
    try {
      const result = await appointmentService.getAvailableSlots({
        doctorId: formData.doctorId,
        date: formData.date,
      });
      setAvailableSlots(result?.items || result?.data || []);
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    }
  };

  const handleBook = async (e) => {
    e.preventDefault();
    setLoading(true);
    try {
      await appointmentService.create(formData);
      showToast({ title: 'Success', description: 'Appointment booked successfully', type: 'success' });
      navigate('/internal/appointments');
    } catch (error) {
      showToast({ title: 'Error', description: error.message, type: 'destructive' });
    } finally {
      setLoading(false);
    }
  };

  const stepLabels = [
    'Select Patient',
    'Select Branch',
    'Select Department',
    'Select Doctor',
    'Select Appointment Type',
    'Select Date',
    'Select Slot',
  ];

  return (
    <div className="p-6 max-w-4xl">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Book Appointment</h1>
        <Button variant="secondary" onClick={() => navigate('/internal/appointments')}>
          Cancel
        </Button>
      </div>

      {/* Progress */}
      <div className="flex gap-2 mb-8">
        {[1, 2, 3, 4, 5, 6, 7].map((s) => (
          <div key={s} className="flex flex-col items-center gap-1">
            <div className={`w-8 h-8 rounded-full flex items-center justify-center text-xs font-medium ${
              step >= s ? 'bg-brand-600 text-white' : 'bg-slate-200 text-slate-500'
            }`}>
              {s}
            </div>
            <span className={`text-xs ${step >= s ? 'text-slate-600 font-medium' : 'text-slate-400'}`}>
              {stepLabels[s - 1]}
            </span>
          </div>
        ))}
      </div>

      <div className="bg-white p-8 rounded-xl shadow-sm border border-slate-200">
        {/* Step 1: Select Patient */}
        {step === 1 && (
          <div>
            <h3 className="text-lg font-semibold text-slate-900 mb-4">Select Patient</h3>
            <Input
              placeholder="Search by UHID, name, or mobile..."
              onChange={(e) => setFormData({ ...formData, patientId: e.target.value })}
              value={formData.patientId}
            />
            <Button
              onClick={() => handleNext({ patientId: formData.patientId })}
              disabled={!formData.patientId}
              variant="primary"
            >
              Next
            </Button>
          </div>
        )}

        {/* Step 2: Select Branch */}
        {step === 2 && (
          <div>
            <h3 className="text-lg font-semibold text-slate-900 mb-4">Select Branch</h3>
            <Select
              label="Branch"
              options={[
                { value: '1', label: 'Main Branch' },
                { value: '2', label: 'North Branch' },
                { value: '3', label: 'South Branch' },
              ]}
              onChange={(v) => setFormData({ ...formData, branchId: v })}
              value={formData.branchId}
            />
            <div className="flex justify-between mt-6">
              <Button variant="secondary" onClick={() => setStep(1)}>Back</Button>
              <Button
                onClick={() => handleNext({ branchId: formData.branchId })}
                disabled={!formData.branchId}
                variant="primary"
              >
                Next
              </Button>
            </div>
          </div>
        )}

        {/* Step 3: Select Department */}
        {step === 3 && (
          <div>
            <h3 className="text-lg font-semibold text-slate-900 mb-4">Select Department</h3>
            <Select
              label="Department"
              options={[
                { value: '1', label: 'General Medicine' },
                { value: '2', label: 'Cardiology' },
                { value: '3', label: 'Pediatrics' },
                { value: '4', label: 'Orthopedics' },
              ]}
              onChange={(v) => setFormData({ ...formData, departmentId: v })}
              value={formData.departmentId}
            />
            <div className="flex justify-between mt-6">
              <Button variant="secondary" onClick={() => setStep(2)}>Back</Button>
              <Button
                onClick={() => handleNext({ departmentId: formData.departmentId })}
                disabled={!formData.departmentId}
                variant="primary"
              >
                Next
              </Button>
            </div>
          </div>
        )}

        {/* Step 4: Select Doctor */}
        {step === 4 && (
          <div>
            <h3 className="text-lg font-semibold text-slate-900 mb-4">Select Doctor</h3>
            <Select
              label="Doctor"
              options={doctors.map((d) => ({ value: d.id, label: `${d.firstName} ${d.lastName}` }))}
              onChange={(v) => setFormData({ ...formData, doctorId: v })}
              value={formData.doctorId}
            />
            <div className="flex justify-between mt-6">
              <Button variant="secondary" onClick={() => setStep(3)}>Back</Button>
              <Button
                onClick={() => {
                  if (formData.doctorId) {
                    loadDoctors(formData.branchId, formData.departmentId);
                    handleNext({ doctorId: formData.doctorId });
                  }
                }}
                disabled={!formData.doctorId}
                variant="primary"
              >
                Next
              </Button>
            </div>
          </div>
        )}

        {/* Step 5: Select Appointment Type */}
        {step === 5 && (
          <div>
            <h3 className="text-lg font-semibold text-slate-900 mb-4">Select Appointment Type</h3>
            <Select
              label="Appointment Type"
              options={[
                { value: 'CONSULTATION', label: 'Consultation' },
                { value: 'FOLLOW_UP', label: 'Follow-up' },
                { value: 'EMERGENCY', label: 'Emergency' },
              ]}
              onChange={(v) => setFormData({ ...formData, appointmentType: v })}
              value={formData.appointmentType}
            />
            <div className="flex justify-between mt-6">
              <Button variant="secondary" onClick={() => setStep(4)}>Back</Button>
              <Button
                onClick={() => handleNext({ appointmentType: formData.appointmentType })}
                disabled={!formData.appointmentType}
                variant="primary"
              >
                Next
              </Button>
            </div>
          </div>
        )}

        {/* Step 6: Select Date */}
        {step === 6 && (
          <div>
            <h3 className="text-lg font-semibold text-slate-900 mb-4">Select Date</h3>
            <Input
              type="date"
              label="Date"
              onChange={(e) => setFormData({ ...formData, date: e.target.value })}
              value={formData.date}
              min={new Date().toISOString().split('T')[0]}
            />
            <div className="flex justify-between mt-6">
              <Button variant="secondary" onClick={() => setStep(5)}>Back</Button>
              <Button
                onClick={() => {
                  if (formData.date) {
                    handleNext({ date: formData.date });
                    loadAvailableSlots();
                  }
                }}
                disabled={!formData.date}
                variant="primary"
              >
                Next
              </Button>
            </div>
          </div>
        )}

        {/* Step 7: Select Slot */}
        {step === 7 && (
          <div>
            <h3 className="text-lg font-semibold text-slate-900 mb-4">Select Time Slot</h3>
            <p className="text-sm text-slate-500 mb-4">
              Available slots for {formData.date}:
            </p>
            <div className="grid grid-cols-2 md:grid-cols-4 gap-2 mb-6">
              {availableSlots.length === 0 ? (
                <p className="text-slate-500">No slots available for this date.</p>
              ) : (
                availableSlots.map((slot) => (
                  <Button
                    key={slot.id}
                    onClick={() => setFormData({ ...formData, slotId: slot.id })}
                    variant={formData.slotId === slot.id ? 'primary' : 'secondary'}
                    size="sm"
                  >
                    {slot.time}
                  </Button>
                ))
              )}
            </div>
            <div className="flex justify-between">
              <Button variant="secondary" onClick={() => setStep(6)}>Back</Button>
              <Button
                onClick={handleBook}
                disabled={loading || !formData.slotId}
                variant="primary"
              >
                {loading ? 'Booking...' : 'Book Appointment'}
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}