import '../styles/AppointmentManagement.css';

import { useMemo, useState, useEffect } from 'react';
import { Plus, Check, Clock3, Search, AlertCircle, CalendarDays } from 'lucide-react';

import PopupFilterMenu from '../../../../../components/common/PopupFilterMenu';
import { formatBookingDateTime } from '../services/appointmentMappers';
import {
  cancelAppointment,
  checkInAppointment,
  confirmAppointment,
  fetchAppointmentList,
} from '../services/appointmentApi';

function formatTime(value) {
  if (!value) return '—';
  return new Date(value).toLocaleTimeString('en-IN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: true,
  });
}

function canCheckIn(status) {
  return ['BOOKED', 'SCHEDULED', 'CONFIRMED'].includes(String(status).toUpperCase());
}

function canCancel(status) {
  return ['BOOKED', 'SCHEDULED', 'CONFIRMED', 'CHECKED_IN', 'WAITING'].includes(
    String(status).toUpperCase()
  );
}

export function AppointmentManagement({ onBook, onToast }) {
  const [appointments, setAppointments] = useState([]);
  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [submittingId, setSubmittingId] = useState('');
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    fetchAppointmentList({ size: 100 })
      .then((page) => {
        if (active) setAppointments(page?.content ?? page ?? []);
      })
      .catch((failure) => {
        if (active) setError(failure.message || 'Appointments could not be loaded.');
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [reloadKey]);

  const filtered = useMemo(() => {
    const term = query.trim().toLowerCase();
    return appointments.filter((appointment) => {
      const matchesQuery = [
        appointment.appointmentNumber,
        appointment.patientName,
        appointment.patientMrn,
        appointment.doctorDisplayName,
        appointment.departmentName,
      ]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
        .includes(term);
      return matchesQuery && (!statusFilter || appointment.status === statusFilter);
    });
  }, [appointments, query, statusFilter]);

  async function performAction(appointment, action) {
    setSubmittingId(appointment.id);
    setError('');
    try {
      if (action === 'confirm') await confirmAppointment(appointment.id);
      if (action === 'check-in') await checkInAppointment(appointment.id);
      if (action === 'cancel') await cancelAppointment(appointment.id);
      onToast?.(`Appointment ${action === 'check-in' ? 'checked in' : action === 'cancel' ? 'cancelled' : 'confirmed'}.`);
      setReloadKey((key) => key + 1);
    } catch (failure) {
      setError(failure.message || `Appointment could not be ${action === 'cancel' ? 'cancelled' : action === 'check-in' ? 'checked in' : 'confirmed'}.`);
    } finally {
      setSubmittingId('');
    }
  }

  return (
    <section className="appointments-page" aria-labelledby="appointments-title">
      <header className="welcome-row patient-welcome">
        <div>
          <div className="eyebrow">APPOINTMENT MANAGEMENT <span className="live-dot" /> LIVE SCHEDULE</div>
          <h1 id="appointments-title">Appointments</h1>
          <p className="welcome-sub">Review and update hospital appointments.</p>
        </div>
        <button type="button" className="primary-action" onClick={onBook}><Plus size={16} /> Book appointment</button>
      </header>

      <section className="appointment-metrics" aria-label="Appointment counts">
        <article><span className="appointment-metric-icon"><CalendarDays size={17} /></span><div><span>Appointments</span><strong>{appointments.length}</strong></div></article>
        <article><span className="appointment-metric-icon"><Clock3 size={17} /></span><div><span>Scheduled</span><strong>{appointments.filter((row) => canCheckIn(row.status)).length}</strong></div></article>
        <article><span className="appointment-metric-icon"><Check size={17} /></span><div><span>Checked in</span><strong>{appointments.filter((row) => String(row.status).toUpperCase() === 'CHECKED_IN').length}</strong></div></article>
      </section>

      {error && <div className="appointment-error" role="alert"><AlertCircle size={16} />{error}<button type="button" onClick={() => setReloadKey((key) => key + 1)}>Retry</button></div>}
      <section className="appointments-panel">
        <div className="table-controls">
          <label className="search-box"><Search size={15} /><input aria-label="Search appointments" value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search patient, appointment, or doctor" /></label>
          <PopupFilterMenu
            ariaLabel="Appointment status"
            className="appointment-filter-menu"
            label="Status"
            onChange={setStatusFilter}
            options={[
              { value: '', label: 'All statuses' },
              ...[...new Set(appointments.map((row) => row.status).filter(Boolean))].map((status) => ({
                value: status,
                label: status,
              })),
            ]}
            value={statusFilter}
          />
        </div>
        {loading ? <p className="appointment-empty" role="status">Loading appointments…</p> : (
          <div className="appointment-table-wrap"><table className="appointment-table"><thead><tr><th>TIME</th><th>APPOINTMENT</th><th>PATIENT</th><th>DOCTOR</th><th>DEPARTMENT</th><th>STATUS</th><th>ACTIONS</th></tr></thead><tbody>
            {filtered.map((appointment) => (
              <tr key={appointment.id}>
                <td>{formatTime(appointment.scheduledStartAt)}</td>
                <td>
                  <strong>{appointment.appointmentNumber || appointment.id}</strong>
                  {appointment.bookedAt && (
                    <small className="appointment-booking-time">
                      Booked {formatBookingDateTime(appointment.bookedAt)}
                    </small>
                  )}
                </td>
                <td>{appointment.patientName || appointment.patientMrn || appointment.patientId}</td>
                <td>{appointment.doctorDisplayName || '—'}</td>
                <td>{appointment.departmentName || '—'}</td>
                <td>{appointment.status || '—'}</td>
                <td><div className="appointment-row-actions">
                  {['BOOKED', 'SCHEDULED'].includes(String(appointment.status).toUpperCase()) && <button type="button" disabled={submittingId === appointment.id} onClick={() => void performAction(appointment, 'confirm')}>Confirm</button>}
                  {canCheckIn(appointment.status) && <button type="button" disabled={submittingId === appointment.id} onClick={() => void performAction(appointment, 'check-in')}>Check in</button>}
                  {canCancel(appointment.status) && <button type="button" disabled={submittingId === appointment.id} onClick={() => void performAction(appointment, 'cancel')}>Cancel</button>}
                </div></td>
              </tr>
            ))}
            {!filtered.length && <tr><td colSpan="7" className="appointment-empty">No appointments match this view.</td></tr>}
          </tbody></table></div>
        )}
      </section>
    </section>
  );
}
