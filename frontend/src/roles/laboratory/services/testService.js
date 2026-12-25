export const initialTests = [{
  code: 'KFT001',
  name: 'Kidney Function Test',
  department: 'Biochemistry',
  sample: 'Serum',
  tat: '4 Hours',
  active: true,
  method: 'Enzymatic / ISE',
  price: '850',
  version: 1
}, {
  code: 'CBC',
  name: 'Complete Blood Count',
  department: 'Hematology',
  sample: 'EDTA',
  tat: '2h',
  active: true,
  method: 'Impedance',
  price: '450',
  version: 3
}, {
  code: 'LFT',
  name: 'Liver Function Test',
  department: 'Biochemistry',
  sample: 'SST',
  tat: '4h',
  active: true,
  method: 'Photometry',
  price: '650',
  version: 2
}, {
  code: 'HBA1C',
  name: 'HbA1c',
  department: 'Biochemistry',
  sample: 'EDTA',
  tat: '6h',
  active: true,
  method: 'HPLC',
  price: '500',
  version: 1
}, {
  code: 'LIPID',
  name: 'Lipid Profile',
  department: 'Biochemistry',
  sample: 'SST',
  tat: '4h',
  active: true,
  method: 'Enzymatic',
  price: '700',
  version: 4
}, {
  code: 'TSH',
  name: 'Thyroid Stimulating Hormone',
  department: 'Immunology',
  sample: 'SST',
  tat: '8h',
  active: false,
  method: 'CLIA',
  price: '550',
  version: 2
}];

export const initialSampleTypes = [{
  name: 'EDTA',
  active: true
}, {
  name: 'SST',
  active: true
}, {
  name: 'Heparin',
  active: true
}, {
  name: 'Citrate',
  active: true
}, {
  name: 'Other',
  active: true,
  system: true
}];

export const referenceAnalytes = [{
  name: 'Hemoglobin',
  unit: 'g/dL',
  low: '13',
  high: '17',
  sex: 'Male',
  critical: '<7, >20'
}, {
  name: 'Hemoglobin',
  unit: 'g/dL',
  low: '12',
  high: '15',
  sex: 'Female',
  critical: '<7, >20'
}, {
  name: 'WBC',
  unit: '10³/µL',
  low: '4',
  high: '11',
  sex: 'All',
  critical: '<2, >30'
}, {
  name: 'Platelets',
  unit: '10³/µL',
  low: '150',
  high: '400',
  sex: 'All',
  critical: '<50, >1000'
}];
