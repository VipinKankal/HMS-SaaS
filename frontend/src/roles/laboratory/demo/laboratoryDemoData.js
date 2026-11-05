const patients = [
  { id: 'P000123', name: 'Rajesh Kumar', age: 42, gender: 'Male', phone: '+91 98765 43210', doctor: 'Dr. Mehta' },
  { id: 'P000124', name: 'Anjali Sharma', age: 36, gender: 'Female', phone: '+91 98110 22334', doctor: 'Dr. Priya Rao' },
  { id: 'P000125', name: 'Suresh Yadav', age: 58, gender: 'Male', phone: '+91 98200 77881', doctor: 'Dr. Mehta' },
  { id: 'P000126', name: 'Neha Patel', age: 29, gender: 'Female', phone: '+91 98980 11550', doctor: 'Dr. Arjun Shah' },
  { id: 'P000127', name: 'Vikram Singh', age: 47, gender: 'Male', phone: '+91 97654 22019', doctor: 'Dr. Mehta' },
];

const templateDefinitions = [
  ['CBC', 'Complete Blood Count', 'Hematology', [['Hemoglobin', 'g/dL', '13-17'], ['WBC', '10^3/µL', '4-11'], ['RBC', '10^6/µL', '4.5-5.9'], ['Platelets', '10^3/µL', '150-450'], ['Hematocrit', '%', '40-50'], ['MCV', 'fL', '80-100'], ['MCH', 'pg', '27-33'], ['MCHC', 'g/dL', '32-36']]],
  ['LFT', 'Liver Function Test', 'Biochemistry', [['Total Bilirubin', 'mg/dL', '0.2-1.2'], ['Direct Bilirubin', 'mg/dL', '0-0.3'], ['ALT', 'U/L', '7-56'], ['AST', 'U/L', '10-40'], ['ALP', 'U/L', '44-147'], ['Albumin', 'g/dL', '3.5-5.5']]],
  ['KFT', 'Kidney Function Test', 'Biochemistry', [['Creatinine', 'mg/dL', '0.6-1.3'], ['Blood Urea', 'mg/dL', '7-20'], ['Sodium', 'mmol/L', '135-145'], ['Potassium', 'mmol/L', '3.5-5.1'], ['Uric Acid', 'mg/dL', '3.5-7.2']]],
  ['LIPID', 'Lipid Profile', 'Biochemistry', [['Total Cholesterol', 'mg/dL', '<200'], ['LDL', 'mg/dL', '<100'], ['HDL', 'mg/dL', '>40'], ['Triglycerides', 'mg/dL', '<150']]],
  ['THYROID', 'Thyroid Profile', 'Endocrinology', [['TSH', 'µIU/mL', '0.4-4'], ['T3', 'ng/mL', '0.8-2'], ['T4', 'µg/dL', '5-12']]],
  ['HBA1C', 'HbA1c', 'Diabetes', [['HbA1c', '%', '4-5.6']]],
  ['CRP', 'C-Reactive Protein', 'Immunology', [['CRP', 'mg/L', '<10']]],
  ['ESR', 'ESR', 'Hematology', [['ESR', 'mm/hr', '0-20']]],
  ['GLUCOSE', 'Blood Glucose', 'Biochemistry', [['Fasting Glucose', 'mg/dL', '70-100'], ['Postprandial Glucose', 'mg/dL', '<140']]],
  ['URINE', 'Urine Routine', 'Clinical Pathology', [['Colour', '', 'Pale yellow'], ['Protein', '', 'Negative'], ['Glucose', '', 'Negative'], ['RBC', '/HPF', '0-2']]],
  ['ELECTROLYTES', 'Electrolytes', 'Biochemistry', [['Sodium', 'mmol/L', '135-145'], ['Potassium', 'mmol/L', '3.5-5.1'], ['Chloride', 'mmol/L', '98-107']]],
  ['CALCIUM', 'Calcium Profile', 'Biochemistry', [['Calcium', 'mg/dL', '8.5-10.5'], ['Phosphorus', 'mg/dL', '2.5-4.5']]],
].map(([code, name, category, parameters], index) => ({ id: `TPL-${String(index + 1).padStart(3, '0')}`, code, name, category, parameters: parameters.map(([label, unit, range]) => ({ label, unit, range, required: true })) }));

const labOrders = [
  { id: 'LAB-1042', patientId: 'P000123', test: 'Complete Blood Count', templateCode: 'CBC', doctor: 'Dr. Mehta', priority: 'Urgent', category: 'Hematology', date: '2026-11-01' },
  { id: 'LAB-1043', patientId: 'P000124', test: 'Liver Function Test', templateCode: 'LFT', doctor: 'Dr. Priya Rao', priority: 'Routine', category: 'Biochemistry', date: '2026-11-01' },
  { id: 'LAB-1044', patientId: 'P000125', test: 'Kidney Function Test', templateCode: 'KFT', doctor: 'Dr. Mehta', priority: 'Urgent', category: 'Biochemistry', date: '2026-11-01' },
  { id: 'LAB-1045', patientId: 'P000126', test: 'Thyroid Profile', templateCode: 'THYROID', doctor: 'Dr. Arjun Shah', priority: 'Routine', category: 'Endocrinology', date: '2026-11-01' },
  { id: 'LAB-1046', patientId: 'P000127', test: 'HbA1c', templateCode: 'HBA1C', doctor: 'Dr. Mehta', priority: 'Routine', category: 'Diabetes', date: '2026-10-31' },
];

const samples = labOrders.map((order, index) => ({ id: `SMP-${String(142 + index).padStart(5, '0')}`, orderId: order.id, patientId: order.patientId, specimen: index % 2 ? 'Serum' : 'EDTA Blood', status: index === 0 ? 'Processing' : index === 1 ? 'Received' : 'Pending Collection', collectedAt: index < 2 ? '2026-11-01 09:15' : null, collector: index < 2 ? 'Meena Joshi' : null, events: [{ label: 'Order created', time: '2026-11-01 08:30' }] }));

for (let index = patients.length; index < 20; index += 1) {
  const id = `P${String(123 + index).padStart(6, '0')}`;
  patients.push({ id, name: ['Amit Verma', 'Kavita Iyer', 'Mohit Gupta', 'Sunita Nair'][index % 4] + ` ${index}`, age: 24 + (index % 45), gender: index % 2 ? 'Female' : 'Male', phone: `+91 98${String(10000000 + index * 7919).slice(-8)}`, doctor: 'Dr. Mehta' });
}
for (let index = labOrders.length; index < 25; index += 1) {
  const patient = patients[index % patients.length];
  const template = templateDefinitions[index % templateDefinitions.length];
  labOrders.push({ id: `LAB-${1042 + index}`, patientId: patient.id, test: template.name, templateCode: template.code, doctor: patient.doctor, priority: index % 6 === 0 ? 'Urgent' : 'Routine', category: template.category, date: '2026-11-01' });
  samples.push({ id: `SMP-${String(142 + index).padStart(5, '0')}`, orderId: `LAB-${1042 + index}`, patientId: patient.id, specimen: index % 2 ? 'Serum' : 'EDTA Blood', status: 'Pending Collection', collectedAt: null, collector: null, events: [{ label: 'Order created', time: '2026-11-01 08:30' }] });
}

export const laboratoryDemoSeed = {
  patients,
  labOrders,
  samples,
  templates: templateDefinitions,
  drafts: [],
  submissions: [],
  reports: [],
  notifications: [
    { id: 'NTF-001', type: 'Urgent Lab Order', title: 'Urgent order received', message: 'LAB-1042 for Rajesh Kumar requires priority processing.', read: false, createdAt: '2026-11-01 08:32', orderId: 'LAB-1042' },
    { id: 'NTF-002', type: 'Sample Collection Pending', title: 'Collection pending', message: 'Sample collection is pending for LAB-1045.', read: false, createdAt: '2026-11-01 08:40', orderId: 'LAB-1045' },
    { id: 'NTF-003', type: 'Result Submitted', title: 'Demo result submitted', message: 'A submitted result is awaiting verification.', read: true, createdAt: '2026-10-31 17:20' },
  ],
};

export const findPatient = (id) => patients.find((patient) => patient.id === id);
export const findOrder = (id) => labOrders.find((order) => order.id === id);
