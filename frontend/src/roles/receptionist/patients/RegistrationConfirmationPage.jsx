import { Link, useLocation } from 'react-router-dom';
import { CheckCircle2, CircleAlert } from 'lucide-react';
import { ActionLink, Panel } from '../components/ReceptionistUi';

export default function RegistrationConfirmationPage() {
  const { state } = useLocation();
  const registration = state?.registration;

  if (!registration) {
    return <Panel className="p-5">
      <div className="flex items-start gap-3">
        <CircleAlert className="mt-0.5 text-slate-500" size={20}/>
        <div><h2 className="font-semibold text-slate-900">No recent registration in this session</h2><p className="mt-1 text-sm text-slate-600">Patient details are not kept in the URL. Register a patient to see its confirmation here.</p><ActionLink to="/receptionist/registration/new-patient" className="mt-4">New Patient Registration</ActionLink></div>
      </div>
    </Panel>;
  }

  return <Panel className="p-5">
    <div className="flex flex-wrap items-start justify-between gap-4">
      <div className="flex items-start gap-3"><CheckCircle2 className="mt-0.5 text-emerald-600" size={22}/><div><h2 className="font-semibold text-slate-900">Registration saved</h2><p className="mt-1 text-sm text-slate-600">Patient record was created successfully.</p></div></div>
      <span className="rounded-full bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-700">UHID: {registration.uhid || 'Assigned'}</span>
    </div>
    <dl className="mt-5 grid gap-4 rounded-lg bg-slate-50 p-4 text-sm sm:grid-cols-2">
      <div><dt className="text-xs text-slate-500">Patient</dt><dd className="mt-1 font-medium text-slate-900">{registration.patientName || 'Registered patient'}</dd></div>
      <div><dt className="text-xs text-slate-500">Registered</dt><dd className="mt-1 font-medium text-slate-900">{registration.registeredAt ? new Date(registration.registeredAt).toLocaleString() : 'Just now'}</dd></div>
      <div><dt className="text-xs text-slate-500">Family link</dt><dd className="mt-1 font-medium text-slate-900">{registration.familyLinkStatus || 'Not requested'}</dd></div>
      <div><dt className="text-xs text-slate-500">Document upload</dt><dd className="mt-1 font-medium text-slate-900">{registration.documentStatus === 'UPLOAD_FAILED' ? 'Patient saved; document upload failed' : registration.documentStatus || 'Not uploaded'}</dd></div>
    </dl>
    <div className="mt-5 flex flex-wrap gap-3">
      <ActionLink to="/receptionist/appointments/appointment-list">Book Appointment</ActionLink>
      {registration.patientId && <Link className="inline-flex items-center rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700" to="/receptionist/patients/patient-profile" state={{ patientId: registration.patientId }}>Patient Profile</Link>}
      <ActionLink to="/receptionist/registration/new-patient" className="bg-slate-700 hover:bg-slate-800">Register another patient</ActionLink>
    </div>
  </Panel>;
}
