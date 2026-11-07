import './PatientRegistration.css';

import { useState } from 'react';
import toast from 'react-hot-toast';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Checkbox, MenuItem, TextField, FormControlLabel } from '@mui/material';

import { today } from '../../mock/seed';
import { ageFromDob } from '../../utils/display';
import { useDemo } from '../../context/DemoContext';
import { Page, Panel } from '../../components/Shared';
import PrintDialog from '../../components/PrintDialog';
import BookingDialog from '../../components/BookingDialog';
import PaymentDialog from '../../components/PaymentDialog';
import { registrationSchema } from '../../schemas/registration';

const defaults = {
  name: '',
  gender: '',
  dob: '',
  unknownDob: false,
  age: '',
  bloodGroup: '',
  mobile: '',
  alternateMobile: '',
  email: '',
  address: '',
  aadhaar: '',
  emergencyName: '',
  emergencyMobile: '',
  relationship: '',
};
export default function PatientRegistration() {
  const { state, act } = useDemo();
  const {
    register,
    handleSubmit,
    watch,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(registrationSchema), defaultValues: defaults });
  const values = watch();
  const [documents, setDocuments] = useState([]);
  const [patient, setPatient] = useState(null);
  const [booking, setBooking] = useState(false);
  const [payment, setPayment] = useState(null);
  const [appointment, setAppointment] = useState(null);
  const [print, setPrint] = useState(null);
  const [showAadhaar, setShowAadhaar] = useState(false);
  const matches = state.patients
    .filter(
      (p) =>
        (values.mobile.length >= 7 && p.mobile.includes(values.mobile)) ||
        (values.name.length >= 4 && p.name.toLowerCase().includes(values.name.toLowerCase()))
    )
    .slice(0, 5);
  const field = (name, label, extra = {}) => (
    <TextField
      label={label}
      size="small"
      {...register(name)}
      error={!!errors[name]}
      helperText={errors[name]?.message}
      {...extra}
    />
  );
  const select = (name, label, options) =>
    field(name, label, {
      select: true,
      value: values[name],
      children: options.map((v) => (
        <MenuItem key={v} value={v}>
          {v}
        </MenuItem>
      )),
    });
  async function upload(files) {
    try {
      const incoming = await Promise.all(
        Array.from(files).map(
          (file) =>
            new Promise((resolve, reject) => {
              if (
                file.size > 500 * 1024 ||
                !['application/pdf', 'image/jpeg', 'image/png'].includes(file.type)
              ) {
                reject(new Error('Only PDF/JPEG/PNG up to 500 KB per file'));
                return;
              }
              const reader = new FileReader();
              reader.onload = () =>
                resolve({ name: file.name, size: file.size, url: reader.result });
              reader.onerror = () => reject(new Error('Unable to read document'));
              reader.readAsDataURL(file);
            })
        )
      );
      if (documents.length + incoming.length > 3) throw new Error('Maximum three documents');
      setDocuments((d) => [...d, ...incoming]);
    } catch (error) {
      toast.error(error.message);
    }
  }
  return (
    <Page
      title="Patient registration"
      subtitle="New patients only. Register once, then continue to an appointment."
    >
      <div className="rx-workflow-strip">
        {[
          'Register patient',
          'Select doctor & slot',
          'Record payment',
          'Generate token & print',
        ].map((step, i) => (
          <div key={step} className={(patient ? 1 : 0) >= i ? 'active' : ''}>
            <b>{i + 1}</b>
            {step}
          </div>
        ))}
      </div>
      {patient && (
        <Alert severity="success" sx={{ mb: 3 }}>
          Registered {patient.name} • {patient.id}.{' '}
          <Button onClick={() => setBooking(true)}>Continue to appointment</Button>
          <Button
            onClick={() => {
              setPatient(null);
              setAppointment(null);
            }}
          >
            Register another patient
          </Button>
        </Alert>
      )}
      <Panel
        title="Patient information"
        subtitle="Fields are validated before saving. Same-mobile patients are never merged."
      >
        <form
          className="rx-panel-body"
          onSubmit={handleSubmit(async (data) => {
            const result = await act('register', {
              ...data,
              dob: data.unknownDob ? '' : data.dob,
              age: data.unknownDob ? data.age : ageFromDob(data.dob),
              aadhaar: data.aadhaar ? `XXXX XXXX ${data.aadhaar.slice(-4)}` : '',
              documents,
            });
            if (result.ok) {
              setPatient(result.result);
              setBooking(true);
              reset(defaults);
              setDocuments([]);
            }
          })}
        >
          <div className="rx-form-grid">
            {field('name', 'Full name *')}
            {select('gender', 'Gender *', ['Male', 'Female', 'Other'])}
            {field('dob', 'Date of birth *', {
              type: 'date',
              disabled: values.unknownDob,
              slotProps: { inputLabel: { shrink: true }, htmlInput: { max: today() } },
            })}
            <div>
              <FormControlLabel
                control={<Checkbox {...register('unknownDob')} checked={values.unknownDob} />}
                label="Unknown date of birth"
              />
              {values.unknownDob ? (
                field('age', 'Estimated age *', { type: 'number' })
              ) : (
                <p className="rx-muted">
                  Auto-calculated age: {ageFromDob(values.dob) || '—'} years
                </p>
              )}
            </div>
            {select('bloodGroup', 'Blood group', [
              'Unknown',
              'A+',
              'A-',
              'B+',
              'B-',
              'AB+',
              'AB-',
              'O+',
              'O-',
            ])}
            {field('mobile', 'Primary mobile *')}
            {field('alternateMobile', 'Alternate mobile')}
            {field('email', 'Email', { type: 'email' })}
            <div className="rx-full">
              {field('address', 'Address *', { fullWidth: true, multiline: true, rows: 2 })}
            </div>
            {field('aadhaar', 'Aadhaar (optional; only masked value saved)', {
              type: showAadhaar ? 'text' : 'password',
              autoComplete: 'off',
            })}
            <FormControlLabel
              control={
                <Checkbox
                  checked={showAadhaar}
                  onChange={(e) => setShowAadhaar(e.target.checked)}
                />
              }
              label="Show entered Aadhaar"
            />
            {field('emergencyName', 'Emergency contact name *')}
            {field('emergencyMobile', 'Emergency contact mobile *')}
            {select('relationship', 'Relationship *', [
              'Spouse',
              'Parent',
              'Child',
              'Sibling',
              'Friend',
              'Other',
            ])}
          </div>
          {matches.length > 0 && (
            <Alert severity="warning" sx={{ my: 2 }}>
              Possible duplicate / family members:{' '}
              {matches.map((p) => `${p.name} (${p.id})`).join(', ')}. Verify identity; registering
              creates a separate patient record.
            </Alert>
          )}
          <h3>Documents</h3>
          <p className="rx-muted">PDF, JPEG or PNG • up to 500 KB each • maximum 3 files</p>
          <Button component="label" variant="outlined" sx={{ my: 2 }}>
            Upload documents
            <input
              hidden
              type="file"
              accept="application/pdf,image/jpeg,image/png"
              multiple
              onChange={(e) => {
                upload(e.target.files);
                e.target.value = '';
              }}
            />
          </Button>
          {documents.map((d, i) => (
            <div key={i} className="rx-flex">
              {d.name}
              <Button onClick={() => setDocuments((list) => list.filter((_, n) => n !== i))}>
                Remove
              </Button>
            </div>
          ))}
          <div className="rx-registration-submit">
            <Button
              type="button"
              onClick={() => {
                reset(defaults);
                setDocuments([]);
              }}
            >
              Clear form
            </Button>
            <Button variant="contained" type="submit" disabled={isSubmitting || !!patient}>
              Register & continue
            </Button>
          </div>
        </form>
      </Panel>
      {booking && patient && (
        <BookingDialog
          patientId={patient.id}
          onClose={() => setBooking(false)}
          onBooked={(a) => {
            setAppointment(a);
            if (a.fee > 0) setPayment(a);
          }}
        />
      )}
      {payment && <PaymentDialog target={payment} onClose={() => setPayment(null)} />}
      {appointment && (
        <Panel title={`Appointment ${appointment.id}`}>
          <div className="rx-panel-body rx-flex">
            <Button
              onClick={() => setPayment(state.appointments.find((a) => a.id === appointment.id))}
            >
              Record payment
            </Button>
            <Button
              variant="contained"
              onClick={async () => {
                const response = await act('appointment', { id: appointment.id, status: 'Checked-in' });
                if (response.ok) setPrint(response.result);
              }}
            >
              Check in, generate token & print
            </Button>
            <p>Token check-in is available on the appointment date after payment clears.</p>
          </div>
        </Panel>
      )}
      {print && <PrintDialog record={print} kind="token" onClose={() => setPrint(null)} />}
    </Page>
  );
}
