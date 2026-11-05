const records = {
  'hospital-1': {
    code: 'CCH-001',
    state: 'Delhi',
    owner: 'Ananya Mehta',
    email: 'ananya@citycare.demo',
    contact: '+91 98100 10001',
    registered: '2026-08-14',
    status: 'ACTIVE',
    branches: [
      {
        id: 'branch-101',
        name: 'Main Branch',
        code: 'CCH-MAIN',
        type: 'Main',
        city: 'New Delhi',
        beds: 120,
        status: 'ACTIVE',
        plan: 'Professional',
        lifecycle: 'ACTIVE',
        admin: 'Dr. Rohan Verma',
        usage: '1,240 / 3,000',
      },
      {
        id: 'branch-102',
        name: 'East Branch',
        code: 'CCH-EAST',
        type: 'Additional',
        city: 'New Delhi',
        beds: 60,
        status: 'SETUP_PENDING',
        plan: 'Starter',
        lifecycle: 'ACTIVE_PENDING_START',
        admin: 'Not assigned',
        usage: '0 / 1,000',
      },
    ],
  },
};

function getHospitalRecord(hospital) {
  const fallback = {
    code: `HMS-${hospital.id.split('-').pop().padStart(3, '0')}`,
    state: 'Maharashtra',
    owner: 'Hospital Owner',
    email: 'owner@hospital.demo',
    contact: '+91 98000 00000',
    registered: '2026-09-01',
    status: hospital.status === 'active' ? 'ACTIVE' : 'SETUP_PENDING',
    branches: [
      {
        id: `${hospital.id}-main`,
        name: 'Main Branch',
        code: 'BR-001',
        type: 'Main',
        city: hospital.company,
        beds: 50,
        status: hospital.status === 'active' ? 'ACTIVE' : 'SETUP_PENDING',
        plan: 'Not Assigned',
        lifecycle: 'PENDING_PREREQUISITES',
        admin: 'Not assigned',
        usage: '—',
      },
    ],
  };
  return records[hospital.id] || fallback;
}

export { getHospitalRecord };
