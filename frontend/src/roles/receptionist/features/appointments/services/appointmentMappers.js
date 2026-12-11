import { colorFor, initialsOf } from '../../patients/services/patientMappers';

const GENDER_CODE_BY_LABEL = {
  Female: 'FEMALE',
  Male: 'MALE',
  'Non-binary': 'OTHER',
  'Prefer not to say': 'UNDISCLOSED',
};

function text(value) {
  return String(value ?? '').trim();
}

function shortId(id) {
  return id ? String(id).slice(0, 8).toUpperCase() : '';
}

function ageFromDob(dob) {
  if (!dob) return '—';
  const birth = new Date(dob);
  if (Number.isNaN(birth.getTime())) return '—';
  const today = new Date();
  let age = today.getFullYear() - birth.getFullYear();
  const m = today.getMonth() - birth.getMonth();
  if (m < 0 || (m === 0 && today.getDate() < birth.getDate())) age--;
  return age >= 0 ? `${age} years` : '—';
}

function formatCurrency(amount, currency = 'INR') {
  if (amount == null || amount === '') return '—';
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount);
}

function formatDateLabel(iso) {
  if (!iso) return '—';
  const date = new Date(iso);
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const compare = Number(new Date(date)) - Number(today);
  if (compare === 0) return `Today, ${date.toLocaleDateString('en-IN', { month: 'short', day: 'numeric' })}`;
  const tomorrow = new Date(today);
  tomorrow.setDate(tomorrow.getDate() + 1);
  if (Number(new Date(date)) - Number(tomorrow) === 0) return `Tomorrow, ${date.toLocaleDateString('en-IN', { month: 'short', day: 'numeric' })}`;
  const day = date.toLocaleDateString('en-IN', { weekday: 'short', month: 'short', day: 'numeric' });
  return `${day}`;
}

function formatSlotLabel(iso) {
  if (!iso) return '—';
  const date = new Date(iso);
  return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', hour12: true });
}

function formatBookingDateTime(iso) {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
}

function mapAppointmentStatus(rawStatus) {
  const labels = {
    BOOKED: 'Scheduled',
    SCHEDULED: 'Scheduled',
    CONFIRMED: 'Scheduled',
    CHECKED_IN: 'Checked in',
    WAITING: 'Checked in',
    IN_CONSULTATION: 'Checked in',
    COMPLETED: 'Completed',
    CANCELLED: 'Cancelled',
    NO_SHOW: 'No show',
  };
  return labels[rawStatus] || rawStatus;
}

function resolveAppointmentTypeId(types, kind) {
  if (!Array.isArray(types) || types.length === 0) return '';
  const norm = (t) => `${text(t.name)} ${text(t.code)}`.toLowerCase();
  if (kind === 'Follow-up') {
    return types.find((t) => /follow/.test(norm(t)))?.id ?? types[0]?.id ?? '';
  }
  return types.find((t) => !/follow/.test(norm(t)))?.id ?? types[0]?.id ?? '';
}

function mapDoctorLabel(doctor) {
  if (!doctor) return '—';
  const name = [doctor.firstName, doctor.middleName, doctor.lastName]
    .map(text)
    .filter(Boolean)
    .join(' ') || text(doctor.name) || 'Doctor';
  const detail = text(doctor.qualification);
  return detail ? `${name} · ${detail}` : name;
}

function buildDoctorOptions(doctors = []) {
  const counts = {};
  doctors.forEach((d) => {
    const label = mapDoctorLabel(d);
    counts[label] = (counts[label] ?? 0) + 1;
  });
  return doctors.map((d) => ({
    id: d.doctorId ?? d.id,
    label: counts[mapDoctorLabel(d)] > 1
      ? `${mapDoctorLabel(d)} · #${shortId(d.doctorId ?? d.id)}`
      : mapDoctorLabel(d),
    durationMinutes: text(d.consultationDurationMinutes) || 30,
  }));
}

function buildAppointmentPayload({
  patient,
  doctorId,
  departmentId,
  appointmentTypeId,
  appointmentDate,
  appointmentTime,
  consultationMode,
  reason,
  notes,
  paymentChoice = 'PAY_LATER',
  paymentMethodId,
  amountReceived,
}) {
  return {
    patientId: patient.backendId,
    doctorId,
    departmentId,
    appointmentTypeId,
    appointmentDate,
    appointmentTime,
    consultationMode: text(consultationMode),
    reason: text(reason) || null,
    notes: text(notes) || null,
    paymentChoice,
    paymentMethodId: paymentChoice === 'PAY_NOW' ? text(paymentMethodId) || null : null,
    amountReceived: paymentChoice === 'PAY_NOW' ? Number(amountReceived) : null,
  };
}

function combineNotes(existing, ...parts) {
  const nonEmpty = parts.filter((p) => text(p).length > 0);
  if (!existing && nonEmpty.length === 0) return null;
  const existingText = text(existing);
  const added = nonEmpty.join(' | ');
  return existingText ? `${existingText} | ${added}` : added;
}

function toUiAppointment(row = {}) {
  const name =
    [row.firstName, row.middleName, row.lastName].map(text).filter(Boolean).join(' ') ||
    'Unnamed patient';
  const active = text(row.status).toUpperCase() === 'ACTIVE';
  return {
    id: row.uhid || row.id,
    backendId: row.id,
    name,
    initials: initialsOf(name),
    time: '',
    visit: active ? 'Active patient' : 'Inactive patient',
    provider: text(row.phone) || 'No mobile on record',
    status: active ? 'Active' : 'Inactive',
    color: colorFor(name),
  };
}

function todayInputValue(today = new Date()) {
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
}

export {
  text,
  shortId,
  ageFromDob,
  combineNotes,
  formatCurrency,
  mapDoctorLabel,
  formatDateLabel,
  formatSlotLabel,
  todayInputValue,
  toUiAppointment,
  buildDoctorOptions,
  GENDER_CODE_BY_LABEL,
  mapAppointmentStatus,
  formatBookingDateTime,
  buildAppointmentPayload,
  resolveAppointmentTypeId,
};