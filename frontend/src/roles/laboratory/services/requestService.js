export const patientRequests = [{
  id: 'LAB-28491',
  patientId: 'PT-20481',
  patient: 'R. Sharma',
  initials: 'RS',
  age: 45,
  sex: 'M',
  test: 'Complete Blood Count',
  department: 'Hematology',
  priority: 'STAT',
  requestedAt: '9:05 AM'
}, {
  id: 'LAB-28490',
  patientId: 'PT-18862',
  patient: 'S. Patel',
  initials: 'SP',
  age: 36,
  sex: 'F',
  test: 'Lipid Profile',
  department: 'Biochemistry',
  priority: 'Routine',
  requestedAt: '8:52 AM'
}, {
  id: 'LAB-28489',
  patientId: 'PT-21409',
  patient: 'N. Das',
  initials: 'ND',
  age: 63,
  sex: 'F',
  test: 'HbA1c',
  department: 'Biochemistry',
  priority: 'Urgent',
  requestedAt: '8:40 AM'
}, {
  id: 'LAB-28488',
  patientId: 'PT-17653',
  patient: 'G. Gupta',
  initials: 'GG',
  age: 42,
  sex: 'M',
  test: 'LFT',
  department: 'Biochemistry',
  priority: 'Routine',
  requestedAt: '8:26 AM'
}, {
  id: 'LAB-28487',
  patientId: 'PT-19307',
  patient: 'M. Iyer',
  initials: 'MI',
  age: 28,
  sex: 'F',
  test: 'TSH',
  department: 'Immunology',
  priority: 'Routine',
  requestedAt: '8:12 AM'
}];

export function getPatientRequests() {
  return patientRequests;
}

export function findPatientRequest(id) {
  return patientRequests.find((request) => request.id === id) ?? null;
}
