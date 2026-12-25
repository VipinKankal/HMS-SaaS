export const reportSeed = [{
  accession: 'ACC-1042',
  patient: 'R. Sharma',
  ageSex: '45/M',
  department: 'Hematology',
  collected: '09:15',
  status: 'Pending Verify',
  priority: 'STAT',
  critical: true,
  results: [{
    name: 'Hemoglobin',
    value: '13.2',
    unit: 'g/dL',
    range: '13–17',
    flag: 'Normal'
  }, {
    name: 'WBC',
    value: '11.8',
    unit: '10³/µL',
    range: '4–11',
    flag: 'High'
  }, {
    name: 'Platelets',
    value: '250',
    unit: '10³/µL',
    range: '150–400',
    flag: 'Normal'
  }]
}, {
  accession: 'ACC-1041',
  patient: 'M. Iyer',
  ageSex: '28/F',
  department: 'Biochemistry',
  collected: '09:02',
  status: 'Pending Verify',
  priority: 'Urgent',
  results: [{
    name: 'Total cholesterol',
    value: '186',
    unit: 'mg/dL',
    range: '<200',
    flag: 'Normal'
  }, {
    name: 'HDL',
    value: '52',
    unit: 'mg/dL',
    range: '40–100',
    flag: 'Normal'
  }, {
    name: 'LDL',
    value: '108',
    unit: 'mg/dL',
    range: '<100',
    flag: 'High'
  }]
}, {
  accession: 'ACC-1039',
  patient: 'A. Khan',
  ageSex: '51/M',
  department: 'Biochemistry',
  collected: '08:48',
  status: 'Pending Verify',
  priority: 'Routine',
  results: [{
    name: 'HbA1c',
    value: '6.1',
    unit: '%',
    range: '4.0–5.6',
    flag: 'High'
  }]
}, {
  accession: 'ACC-1038',
  patient: 'S. Gupta',
  ageSex: '36/F',
  department: 'Biochemistry',
  collected: '08:32',
  status: 'Verified',
  priority: 'Routine',
  results: [{
    name: 'Creatinine',
    value: '1.0',
    unit: 'mg/dL',
    range: '0.6–1.2',
    flag: 'Normal'
  }]
}, {
  accession: 'ACC-1037',
  patient: 'D. Wilson',
  ageSex: '42/F',
  department: 'Immunology',
  collected: '08:16',
  status: 'Released',
  priority: 'Routine',
  results: [{
    name: 'TSH',
    value: '2.1',
    unit: 'µIU/mL',
    range: '0.4–4.0',
    flag: 'Normal'
  }]
}, {
  accession: 'ACC-1036',
  patient: 'N. Das',
  ageSex: '59/M',
  department: 'Hematology',
  collected: 'Yesterday',
  status: 'Amended',
  priority: 'Routine',
  version: 'v1 → v2',
  results: [{
    name: 'Hemoglobin',
    value: '10.8',
    unit: 'g/dL',
    range: '13–17',
    flag: 'Low'
  }]
}];
