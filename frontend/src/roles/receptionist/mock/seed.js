export const today = () => new Date().toLocaleDateString('en-CA');
export const departments = [
  'General Medicine',
  'Orthopedics',
  'Pediatrics',
  'Cardiology',
  'Gynecology',
  'Dermatology',
  'ENT',
  'Neurology',
];
export function createSeed() {
  const names = [
    'Aarav Sharma',
    'Ananya Patel',
    'Rohan Deshmukh',
    'Priya Singh',
    'Arjun Nair',
    'Sneha Joshi',
    'Vikram Rao',
    'Meera Iyer',
    'Kabir Khan',
    'Kavya Reddy',
    'Aditya Gupta',
    'Pooja Kulkarni',
    'Rahul Verma',
    'Ishita Shah',
    'Sanjay Mehta',
    'Neha Yadav',
  ];
  const doctors = Array.from({ length: 15 }, (_, i) => ({
    id: `DR-${i + 1}`,
    name: `Dr. ${names[(i + 3) % names.length]}`,
    department: departments[i % 8],
    room: `${101 + i}`,
    fee: 500 + (i % 5) * 100,
    capacity: 24,
    available: i !== 4,
    shift: '09:00–17:00',
  }));
  const patients = Array.from({ length: 160 }, (_, i) => ({
    id: `PT-${1001 + i}`,
    name: `${names[i % 16]}${i >= 16 ? ` ${['Kumar', 'Devi', 'Prakash', 'Bala', 'Suresh', 'Raj', 'Mohan', 'Chandra', 'Anil'][Math.floor(i / 16) - 1]}` : ''}`,
    gender: i % 2 ? 'Female' : 'Male',
    dob: `${1960 + (i % 49)}-05-14`,
    age: 2026 - (1960 + (i % 49)),
    mobile: `98${String(10000000 + i)}`,
    bloodGroup: ['O+', 'B+', 'A+', 'AB+'][i % 4],
    address: `${i + 1}, Shanti Nagar, Pune, Maharashtra`,
    email: `patient${i + 1}@example.com`,
    documents: [],
    registeredAt: today(),
    advice: i % 4 === 0 ? 'Doctor-advised observation and inpatient care' : '',
  }));
  patients.forEach((p, i) => {
    if (p.advice) p.adviceDoctorId = doctors[Math.floor(i / 4) % 15].id;
  });
  const appointments = Array.from({ length: 120 }, (_, i) => ({
    id: `AP-${1001 + i}`,
    patientId: patients[i].id,
    doctorId: doctors[i % 15].id,
    date: today(),
    time: `${String(9 + Math.floor(i / 15)).padStart(2, '0')}:00`,
    type: ['Walk-in', 'Repeat visit', 'Follow-up', 'Referral'][i % 4],
    status: i < 15 ? 'Serving' : i < 60 ? 'Checked-in' : i < 90 ? 'Booked' : 'Completed',
    token: `T-${String(i + 1).padStart(3, '0')}`,
    fee: doctors[i % 15].fee,
    paid: doctors[i % 15].fee,
    timeline: [{ text: 'Appointment confirmed and paid', at: new Date().toISOString() }],
  }));
  appointments.forEach((a) => {
    if (!doctors.find((d) => d.id === a.doctorId).available && a.status !== 'Completed') {
      a.status = 'Booked';
      a.token = '';
    }
  });
  const beds = Array.from({ length: 40 }, (_, i) => ({
    id: `BED-${i + 1}`,
    ward: ['General', 'Private', 'ICU'][i % 3],
    status:
      i < 15
        ? 'Occupied'
        : i === 38
          ? 'Maintenance'
          : i === 37
            ? 'Reserved'
            : i === 36
              ? 'Blocked'
              : 'Available',
  }));
  const ipd = Array.from({ length: 15 }, (_, i) => ({
    id: `IPD-${1001 + i}`,
    patientId: patients[i * 4].id,
    doctorId: doctors[i % 15].id,
    bedId: beds[i].id,
    status: 'Admitted',
    clinical: i < 5,
    clearance: false,
    handover: false,
    summary: 'Stable recovery. Continue prescribed medicines; review after seven days.',
    total: 12000 + i * 500,
    paid: 5000,
    timeline: [{ text: 'Admission approved; bed assigned', at: new Date().toISOString() }],
  }));
  const payments = appointments.map((a, i) => ({
    id: `PAY-${1001 + i}`,
    targetId: a.id,
    patientId: a.patientId,
    amount: a.paid,
    method: ['Cash', 'UPI', 'Card'][i % 3],
    reference: i % 3 ? `DEMO${1000 + i}` : '',
    at: new Date().toISOString(),
    status: 'Paid',
  }));
  ipd.forEach((x, i) =>
    payments.push({
      id: `PAY-${1121 + i}`,
      targetId: x.id,
      patientId: x.patientId,
      amount: 5000,
      method: 'UPI',
      reference: `DEP${i + 1}`,
      at: new Date().toISOString(),
      status: 'Deposit',
    })
  );
  return {
    version: 2,
    patients,
    doctors,
    appointments,
    beds,
    ipd,
    payments,
    requests: [
      {
        id: 'REQ-1001',
        patientId: patients[100].id,
        doctorId: patients[100].adviceDoctorId,
        ward: 'General',
        reason: patients[100].advice,
        attendant: 'Ramesh Sharma',
        mobile: '9876543210',
        deposit: 3000,
        status: 'Pending Approval',
        timeline: [{ text: 'Admission request submitted', at: new Date().toISOString() }],
      },
    ],
    followups: patients.slice(0, 20).map((p, i) => ({
      id: `FU-${i + 1}`,
      patientId: p.id,
      doctorId: doctors[i % 15].id,
      due: today(),
      eligibility: i % 2 ? 'Paid' : 'Free',
      status: i > 16 ? 'Missed' : 'Due',
      reminder: 'Not sent',
      advice: 'Review symptoms and reports after seven days',
    })),
    tasks: [
      { id: 'TASK-1', text: 'Verify insurance document for morning admissions', status: 'Pending' },
    ],
    handovers: [],
    corrections: [],
    notifications: [
      {
        id: 'N-1',
        text: 'Morning shift ready. Review five discharge approvals.',
        read: false,
        at: new Date().toISOString(),
      },
    ],
    audit: [
      { id: 'AUD-1', text: 'Demo shift opened', actor: 'System', at: new Date().toISOString() },
    ],
    profile: { name: 'Anjali Desai', email: 'anjali.desai@citycare.example', mobile: '9876501234' },
  };
}
