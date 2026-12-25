export const initialKftAnalytes = [{
  id: 'bun',
  name: 'BUN',
  code: 'BUN',
  unit: 'mg/dL',
  type: 'Analyzer',
  low: '7',
  high: '20',
  age: 'Adult',
  sex: 'All',
  critical: '<3, >100',
  precision: 1,
  value: '18',
  flag: 'Normal'
}, {
  id: 'urea',
  name: 'Serum Urea',
  code: 'UREA',
  unit: 'mg/dL',
  type: 'Analyzer',
  low: '15',
  high: '40',
  age: 'Adult',
  sex: 'All',
  critical: '<5, >200',
  precision: 1,
  value: '38',
  flag: 'Normal'
}, {
  id: 'creatinine',
  name: 'Serum Creatinine',
  code: 'CREA',
  unit: 'mg/dL',
  type: 'Analyzer',
  low: '0.6',
  high: '1.2',
  age: 'Adult',
  sex: 'All',
  critical: '<0.3, >10',
  precision: 2,
  value: '1.4',
  flag: 'High'
}, {
  id: 'egfr',
  name: 'eGFR',
  code: 'EGFR',
  unit: 'mL/min/1.73m²',
  type: 'Calculated',
  low: '60',
  high: '120',
  age: 'Adult',
  sex: 'All',
  critical: '<15',
  precision: 0,
  value: '58',
  flag: 'Low'
}, {
  id: 'egfr-category',
  name: 'eGFR Category',
  code: 'EGFRC',
  unit: '—',
  type: 'Interpretation',
  low: '—',
  high: '—',
  age: 'Adult',
  sex: 'All',
  critical: '—',
  precision: 0,
  value: 'G3a · DEMO',
  flag: 'Normal'
}, {
  id: 'calcium',
  name: 'Serum Calcium',
  code: 'CA',
  unit: 'mg/dL',
  type: 'Analyzer',
  low: '8.5',
  high: '10.5',
  age: 'Adult',
  sex: 'All',
  critical: '<6.0, >13.0',
  precision: 1,
  value: '9.2',
  flag: 'Normal'
}, {
  id: 'potassium',
  name: 'Serum Potassium',
  code: 'K',
  unit: 'mmol/L',
  type: 'Analyzer',
  low: '3.5',
  high: '5.1',
  age: 'Adult',
  sex: 'All',
  critical: '<2.5, >6.5',
  precision: 1,
  value: '4.6',
  flag: 'Normal'
}, {
  id: 'sodium',
  name: 'Serum Sodium',
  code: 'NA',
  unit: 'mmol/L',
  type: 'Analyzer',
  low: '135',
  high: '145',
  age: 'Adult',
  sex: 'All',
  critical: '<120, >160',
  precision: 0,
  value: '139',
  flag: 'Normal'
}, {
  id: 'uric-acid',
  name: 'Serum Uric Acid',
  code: 'URIC',
  unit: 'mg/dL',
  type: 'Manual',
  low: '3.5',
  high: '7.2',
  age: 'Adult',
  sex: 'All',
  critical: '<2, >12',
  precision: 1,
  value: '6.8',
  flag: 'Normal'
}, {
  id: 'urea-creatinine-ratio',
  name: 'Urea / Creatinine Ratio',
  code: 'UCR',
  unit: 'ratio',
  type: 'Calculated',
  low: '10',
  high: '40',
  age: 'Adult',
  sex: 'All',
  critical: '—',
  precision: 1,
  value: '27.1',
  flag: 'Normal'
}, {
  id: 'bun-creatinine-ratio',
  name: 'BUN / Creatinine Ratio',
  code: 'BCR',
  unit: 'ratio',
  type: 'Calculated',
  low: '10',
  high: '20',
  age: 'Adult',
  sex: 'All',
  critical: '—',
  precision: 1,
  value: '12.9',
  flag: 'Normal'
}];
export const predefinedFormulas = [{
  name: 'MCV',
  formula: '(Hematocrit × 10) / RBC',
  inputs: 'Hematocrit, RBC',
  unit: 'fL'
}, {
  name: 'MCH',
  formula: '(Hemoglobin × 10) / RBC',
  inputs: 'Hemoglobin, RBC',
  unit: 'pg'
}, {
  name: 'MCHC',
  formula: '(Hemoglobin × 100) / Hematocrit',
  inputs: 'Hemoglobin, Hematocrit',
  unit: 'g/dL'
}, {
  name: 'BMI',
  formula: 'Weight / (Height × Height)',
  inputs: 'Weight, Height',
  unit: 'kg/m²'
}, {
  name: 'eGFR',
  formula: 'Demo formula preview · not executed',
  inputs: 'Creatinine, Age, Sex',
  unit: 'mL/min/1.73m²'
}, {
  name: 'LDL',
  formula: 'Total Cholesterol − HDL − (Triglycerides / 5)',
  inputs: 'Total Cholesterol, HDL, Triglycerides',
  unit: 'mg/dL'
}];
export const initialInstrumentMappings = [{
  analyzerCode: 'BUN',
  analyteId: 'bun'
}, {
  analyzerCode: 'CREA',
  analyteId: 'creatinine'
}, {
  analyzerCode: 'CA',
  analyteId: 'calcium'
}, {
  analyzerCode: 'NA',
  analyteId: 'sodium'
}, {
  analyzerCode: 'K',
  analyteId: 'potassium'
}];