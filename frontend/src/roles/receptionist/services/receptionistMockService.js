import { today, createSeed } from '../mock/seed.js';
import { validDate, validSlot } from '../utils/validation.js';
import { isDemoDataReset } from '../../../services/demoDataReset.js';

const KEY = 'city-care-receptionist-v2';
const emptyDemoState = (value) =>
  Array.isArray(value)
    ? []
    : value && typeof value === 'object'
      ? Object.fromEntries(Object.entries(value).map(([key, entry]) => [key, emptyDemoState(entry)]))
      : value;
const allowed = [
  'register',
  'book',
  'appointment',
  'payment',
  'requestAdmission',
  'checkout',
  'handover',
  'correction',
  'task',
  'shift',
  'reminder',
  'read',
  'profile',
  'print',
];
const assert = (ok, message) => {
  if (!ok) throw new Error(message);
};
export function createMockService(storage = globalThis.localStorage) {
  let state;
  try {
    state = JSON.parse(storage?.getItem(KEY) || 'null');
  } catch {
    state = null;
  }
  if (state?.version !== 2) state = isDemoDataReset(storage) ? emptyDemoState(createSeed()) : createSeed();
  const listeners = new Set();
  const publish = (next) => {
    storage?.setItem(KEY, JSON.stringify(next));
    state = next;
    listeners.forEach((fn) => fn());
  };
  const id = (prefix, rows) =>
    `${prefix}-${Math.max(1000, ...rows.map((r) => Number(r.id.split('-').at(-1)) || 0)) + 1}`;
  const event = (s, text, actor) => {
    const row = { id: id('AUD', s.audit), text, actor, at: new Date().toISOString() };
    s.audit.unshift(row);
    s.notifications.unshift({ ...row, id: id('N', s.notifications), read: false });
  };
  const timeline = (row, text) => {
    row.timeline ||= [];
    row.timeline.push({ text, at: new Date().toISOString() });
  };
  function run(action, data = {}, actor = 'Receptionist') {
    const simulator = actor === 'Demo Simulator';
    assert(
      simulator ? action.startsWith('simulate:') : allowed.includes(action),
      'Role does not permit this operation'
    );
    const s = structuredClone(state);
    const patient = s.patients.find((p) => p.id === data.patientId);
    const doctor = s.doctors.find((d) => d.id === data.doctorId);
    const a = s.appointments.find((r) => r.id === data.id);
    const ipd = s.ipd.find((r) => r.id === data.id);
    let result;
    switch (action) {
      case 'register': {
        assert(
          data.name?.trim().length >= 3 && /^[6-9]\d{9}$/.test(data.mobile),
          'Enter full name and valid Indian mobile'
        );
        assert(
          ['Male', 'Female', 'Other'].includes(data.gender) &&
            (data.dob ||
              (data.age !== '' &&
                Number.isInteger(Number(data.age)) &&
                Number(data.age) >= 0 &&
                Number(data.age) <= 120)),
          'DOB or estimated age is required'
        );
        assert(
          !data.dob || (validDate(data.dob) && data.dob <= today() && data.dob >= '1906-01-01'),
          'DOB must be a valid past date'
        );
        assert(
          !data.alternateMobile || /^[6-9]\d{9}$/.test(data.alternateMobile),
          'Invalid alternate mobile'
        );
        assert(!data.email || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(data.email), 'Invalid email');
        assert(
          data.address?.trim().length >= 5 &&
            data.emergencyName?.trim().length >= 3 &&
            /^[6-9]\d{9}$/.test(data.emergencyMobile) &&
            data.relationship,
          'Address and emergency contact details required'
        );
        assert(
          !data.aadhaar || /^XXXX XXXX \d{4}$/.test(data.aadhaar),
          'Only masked Aadhaar may be saved'
        );
        result = {
          ...data,
          id: id('PT', s.patients),
          registeredAt: today(),
          documents: data.documents || [],
        };
        s.patients.push(result);
        break;
      }
      case 'book': {
        assert(patient && doctor?.available, 'Select an existing patient and available doctor');
        assert(
          ['Walk-in', 'Repeat visit', 'Follow-up', 'Referral'].includes(data.type),
          'Choose visit type'
        );
        assert(
          validDate(data.date) && data.date >= today() && validSlot(data.time),
          'Choose a future date and slot within 09:00–17:00'
        );
        const booked = s.appointments.filter(
          (r) => r.doctorId === doctor.id && r.date === data.date && r.status !== 'Cancelled'
        );
        assert(
          booked.length < doctor.capacity && !booked.some((r) => r.time === data.time),
          'Slot conflict or daily capacity reached'
        );
        const followup = s.followups.find(
          (f) =>
            f.id === data.followupId &&
            f.patientId === patient.id &&
            f.doctorId === doctor.id &&
            f.status !== 'Booked'
        );
        assert(
          !data.followupId || (followup && data.type === 'Follow-up'),
          'Follow-up must match patient, advising doctor and visit type'
        );
        result = {
          ...data,
          id: id('AP', s.appointments),
          fee: followup?.eligibility === 'Free' ? 0 : doctor.fee,
          paid: 0,
          token: '',
          status: 'Booked',
          timeline: [],
        };
        timeline(result, 'Appointment confirmed');
        s.appointments.push(result);
        if (followup) followup.status = 'Booked';
        break;
      }
      case 'appointment': {
        assert(
          a && !['Cancelled', 'Completed', 'Serving'].includes(a.status),
          'Appointment cannot be changed in this status'
        );
        if (data.status === 'Rescheduled') {
          const d = s.doctors.find((r) => r.id === a.doctorId);
          assert(
            d.available && validDate(data.date) && data.date >= today() && validSlot(data.time),
            'Invalid date, slot or unavailable doctor'
          );
          assert(
            !s.appointments.some(
              (r) =>
                r.id !== a.id &&
                r.doctorId === a.doctorId &&
                r.date === data.date &&
                r.time === data.time &&
                r.status !== 'Cancelled'
            ),
            'Slot is already booked'
          );
          assert(
            s.appointments.filter(
              (r) =>
                r.id !== a.id &&
                r.doctorId === a.doctorId &&
                r.date === data.date &&
                r.status !== 'Cancelled'
            ).length < d.capacity,
            'Daily capacity reached'
          );
          a.date = data.date;
          a.time = data.time;
          a.status = 'Booked';
          a.token = '';
        } else {
          assert(
            ['Cancelled', 'Checked-in', 'Late', 'Missed'].includes(data.status),
            'Invalid status'
          );
          if (['Checked-in', 'Late'].includes(data.status)) {
            assert(
              a.date === today() && s.doctors.find((r) => r.id === a.doctorId).available,
              'Check-in requires today and an available doctor'
            );
            assert(a.paid >= a.fee, 'Clear consultation payment before check-in');
            a.token ||= `T-${String(Math.max(0, ...s.appointments.map((r) => Number(r.token?.slice(2)) || 0)) + 1).padStart(3, '0')}`;
          }
          a.status = data.status;
        }
        timeline(a, data.status);
        result = a;
        break;
      }
      case 'payment': {
        const target =
          s.appointments.find((r) => r.id === data.targetId) ||
          s.ipd.find((r) => r.id === data.targetId);
        assert(
          target && !['Cancelled', 'Checked out'].includes(target.status),
          'This record cannot receive payment'
        );
        const amount = Number(data.amount);
        const balance = (target.total ?? target.fee) - target.paid;
        assert(
          Number.isFinite(amount) &&
            amount > 0 &&
            amount <= balance &&
            /^\d+(\.\d{1,2})?$/.test(String(data.amount)),
          'Enter an amount within the outstanding balance (maximum two decimals)'
        );
        assert(
          ['Cash', 'UPI', 'Card', 'Bank Transfer', 'Advance adjustment'].includes(data.method),
          'Select payment method'
        );
        assert(
          data.method === 'Cash' || data.reference?.trim(),
          'Transaction or advance reference required'
        );
        if (data.method === 'Advance adjustment') {
          const credit =
            s.payments
              .filter(
                (r) =>
                  r.patientId === target.patientId &&
                  r.targetId !== target.id &&
                  s.appointments.some((x) => x.id === r.targetId && x.status === 'Cancelled')
              )
              .reduce((sum, r) => sum + r.amount, 0) -
            s.payments
              .filter((r) => r.patientId === target.patientId && r.method === 'Advance adjustment')
              .reduce((sum, r) => sum + r.amount, 0);
          assert(amount <= credit, 'Insufficient cancelled-appointment credit');
        }
        target.paid = Math.round((target.paid + amount) * 100) / 100;
        result = {
          ...data,
          id: id('PAY', s.payments),
          patientId: target.patientId,
          amount,
          at: new Date().toISOString(),
          status: target.paid >= (target.total ?? target.fee) ? 'Paid' : 'Partial',
        };
        s.payments.unshift(result);
        timeline(target, `Payment ₹${amount} received`);
        break;
      }
      case 'requestAdmission':
        assert(
          patient?.advice &&
            doctor &&
            doctor.id === patient.adviceDoctorId &&
            data.reason?.trim() &&
            data.attendant?.trim() &&
            /^[6-9]\d{9}$/.test(data.mobile),
          'Matching doctor admission advice, reason and attendant details required'
        );
        assert(
          ['General', 'Private', 'ICU'].includes(data.ward) && Number(data.deposit) >= 0,
          'Select ward and valid proposed deposit'
        );
        assert(
          !s.ipd.some((r) => r.patientId === patient.id && r.status === 'Admitted') &&
            !s.requests.some((r) => r.patientId === patient.id && r.status === 'Pending Approval'),
          'Patient already admitted or awaiting approval'
        );
        result = { ...data, id: id('REQ', s.requests), status: 'Pending Approval', timeline: [] };
        timeline(result, 'Request submitted; awaiting authorized approval');
        s.requests.push(result);
        break;
      case 'checkout':
        assert(
          ipd?.status === 'Admitted' &&
            ipd.clinical &&
            ipd.clearance &&
            ipd.paid >= ipd.total &&
            ipd.handover,
          'Clinical approval, payment, authorized billing clearance and handover required'
        );
        ipd.status = 'Checked out';
        s.beds.find((b) => b.id === ipd.bedId).status = 'Cleaning Pending';
        timeline(ipd, 'Checkout completed; bed cleaning pending');
        break;
      case 'handover':
        assert(
          ipd?.clinical && ipd.clearance && ipd.paid >= ipd.total && ipd.status === 'Admitted',
          'Complete discharge clearances first'
        );
        ipd.handover = true;
        timeline(ipd, 'Documents and medicines handed over');
        break;
      case 'correction':
        assert(
          data.reason?.trim().length >= 5 && (patient || s.payments.some((p) => p.id === data.id)),
          'Select record and describe correction'
        );
        s.corrections.push({
          ...data,
          recordId: data.id,
          id: id('COR', s.corrections),
          status: 'Pending Review',
        });
        break;
      case 'task':
        if (data.id) {
          const task = s.tasks.find((t) => t.id === data.id);
          assert(task, 'Task missing');
          task.status = 'Completed';
        } else {
          assert(data.text?.trim(), 'Task description required');
          s.tasks.push({ id: id('TASK', s.tasks), text: data.text, status: 'Pending' });
        }
        break;
      case 'shift':
        assert(data.text?.trim().length >= 5, 'Enter handover details');
        s.handovers.unshift({
          ...data,
          id: id('SHIFT', s.handovers),
          at: new Date().toISOString(),
        });
        break;
      case 'reminder': {
        const f = s.followups.find((r) => r.id === data.id);
        assert(f, 'Follow-up missing');
        f.reminder = 'Demo reminder recorded';
        break;
      }
      case 'read':
        s.notifications.forEach((n) => {
          if (!data.id || n.id === data.id) n.read = true;
        });
        break;
      case 'profile':
        assert(
          data.name?.trim().length >= 3 &&
            /.+@.+\..+/.test(data.email) &&
            /^[6-9]\d{9}$/.test(data.mobile),
          'Valid profile details required'
        );
        s.profile = data;
        break;
      case 'print':
        assert(
          s.appointments.some((r) => r.id === data.id && r.token && r.status !== 'Cancelled') ||
            s.payments.some((r) => r.id === data.id),
          'Printable active token or receipt missing'
        );
        break;
      case 'simulate:admission': {
        const request = s.requests.find((r) => r.id === data.id);
        assert(request?.status === 'Pending Approval', 'Pending request required');
        const bed = s.beds.find((b) => b.status === 'Available' && b.ward === request.ward);
        assert(bed, 'No available bed in requested ward');
        bed.status = 'Occupied';
        request.status = 'Confirmed';
        result = {
          id: id('IPD', s.ipd),
          patientId: request.patientId,
          doctorId: request.doctorId,
          bedId: bed.id,
          status: 'Admitted',
          clinical: false,
          clearance: false,
          handover: false,
          total: 15000,
          paid: 0,
          summary: 'Discharge summary pending doctor approval.',
          timeline: [],
        };
        timeline(result, 'Authorized admission and bed assignment');
        timeline(request, `Confirmed: ${result.id}, ${bed.id}`);
        s.ipd.push(result);
        break;
      }
      case 'simulate:clinical':
        assert(ipd?.status === 'Admitted', 'Active admission required');
        ipd.clinical = true;
        ipd.summary = 'Clinically stable. Medicines and follow-up advice reviewed by doctor.';
        timeline(ipd, 'Doctor approved discharge');
        break;
      case 'simulate:clearance':
        assert(
          ipd?.status === 'Admitted' && ipd.clinical && ipd.paid >= ipd.total,
          'Clinical approval and payment clear required'
        );
        ipd.clearance = true;
        timeline(ipd, 'Authorized billing clearance');
        break;
      case 'simulate:release': {
        const bed = s.beds.find((b) => b.id === data.id);
        assert(bed?.status === 'Cleaning Pending', 'Bed must await cleaning');
        bed.status = 'Available';
        break;
      }
      case 'simulate:queue': {
        const d = s.doctors.find((r) => r.id === data.id);
        assert(d?.available, 'Doctor unavailable');
        const rows = s.appointments.filter((r) => r.doctorId === d.id && r.date === today());
        const current = rows.find((r) => r.status === 'Serving');
        if (current) {
          current.status = 'Completed';
          timeline(current, 'Doctor completed consultation');
        }
        const next = rows.find((r) => ['Checked-in', 'Late'].includes(r.status));
        assert(current || next, 'No eligible checked-in patients');
        if (next) {
          next.status = 'Serving';
          timeline(next, 'Doctor called token');
        }
        break;
      }
      case 'simulate:availability': {
        const d = s.doctors.find((r) => r.id === data.id);
        assert(d, 'Doctor missing');
        d.available = !d.available;
        break;
      }
      default:
        throw new Error('Unknown operation');
    }
    const labels = {
      register: 'Patient registered',
      book: 'Appointment confirmed',
      appointment: `Appointment ${data.status || 'updated'}`,
      payment: `Billing payment received: ₹${data.amount || 0} (${data.method || ''})`,
      requestAdmission: 'Admission request awaiting approval',
      checkout: 'Discharge checkout complete; cleaning pending',
      handover: 'Discharge documents handed over',
      correction: 'Correction / refund request submitted',
      task: 'Front desk task updated',
      shift: 'Shift handover saved',
      reminder: 'Follow-up demo reminder recorded',
      profile: 'Receptionist profile updated',
      print: 'Token / receipt print or reprint requested',
      'simulate:admission': 'Authorized demo admission confirmed and bed assigned',
      'simulate:clinical': 'Doctor discharge approval received',
      'simulate:clearance': 'Authorized billing clearance received',
      'simulate:release': 'Housekeeping completed; bed available',
      'simulate:queue': 'Doctor queue event received',
      'simulate:availability': `Doctor ${s.doctors.find((d) => d.id === data.id)?.available ? 'available' : 'unavailable — review appointments'}`,
    };
    if (action !== 'read')
      event(
        s,
        `${labels[action] || action} • ${result?.id || data.id || data.targetId || data.patientId || 'updated'}`,
        actor
      );
    publish(s);
    return result;
  }
  return {
    getSnapshot: () => state,
    subscribe: (fn) => {
      listeners.add(fn);
      return () => listeners.delete(fn);
    },
    act: (action, data) => run(action, data),
    simulate: (action, data) => run(`simulate:${action}`, data, 'Demo Simulator'),
    reset: () => publish(createSeed()),
    clear: () => publish(emptyDemoState(createSeed())),
  };
}
