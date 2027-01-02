export const baseOrders = [{
  accession: 'ACC-1042',
  patient: 'R. Sharma',
  initials: 'RS',
  age: 45,
  sex: 'M',
  test: 'CBC',
  department: 'Hematology',
  sample: 'EDTA',
  collectedAt: '09:15 AM',
  collector: 'P. Nair',
  status: 'In progress'
}, {
  accession: 'ACC-1041',
  patient: 'M. Iyer',
  initials: 'MI',
  age: 28,
  sex: 'F',
  test: 'Lipid Profile',
  department: 'Biochemistry',
  sample: 'SST',
  collectedAt: '09:02 AM',
  collector: 'A. Das',
  status: 'In progress'
}, {
  accession: 'ACC-1039',
  patient: 'A. Khan',
  initials: 'AK',
  age: 51,
  sex: 'M',
  test: 'CBC',
  department: 'Hematology',
  sample: 'EDTA',
  collectedAt: '08:48 AM',
  collector: 'P. Nair',
  status: 'In progress'
}, {
  accession: 'ACC-1038',
  patient: 'S. Gupta',
  initials: 'SG',
  age: 36,
  sex: 'F',
  test: 'KFT',
  department: 'Biochemistry',
  sample: 'Heparin',
  collectedAt: '08:32 AM',
  collector: 'S. Roy',
  status: 'In progress'
}, {
  accession: 'ACC-1037',
  patient: 'D. Wilson',
  initials: 'DW',
  age: 42,
  sex: 'F',
  test: 'Thyroid Profile',
  department: 'Immunology',
  sample: 'SST',
  collectedAt: '08:16 AM',
  collector: 'A. Das',
  status: 'Completed'
}];

export const analytesByTest = {
  CBC: [{
    key: 'Hb',
    label: 'Hemoglobin',
    unit: 'g/dL',
    low: 13,
    high: 17,
    reference: '13–17',
    criticalLow: 7,
    criticalHigh: 20,
    deltaThreshold: 0.3
  }, {
    key: 'WBC',
    label: 'WBC',
    unit: '10³/µL',
    low: 4,
    high: 11,
    reference: '4–11',
    criticalLow: 1,
    criticalHigh: 50,
    deltaThreshold: 2
  }, {
    key: 'Plt',
    label: 'Platelets',
    unit: '10³/µL',
    low: 150,
    high: 400,
    reference: '150–400',
    criticalLow: 20,
    criticalHigh: 1000,
    deltaThreshold: 100
  }, {
    key: 'Hct',
    label: 'Hematocrit',
    unit: '%',
    low: 40,
    high: 50,
    reference: '40–50',
    criticalLow: 20,
    criticalHigh: 65
  }, {
    key: 'MCV',
    label: 'MCV',
    unit: 'fL',
    low: 80,
    high: 100,
    reference: '80–100',
    criticalLow: 50,
    criticalHigh: 120
  }, {
    key: 'MCHC',
    label: 'MCHC',
    unit: 'g/dL',
    low: 32,
    high: 36,
    reference: '32–36',
    calculated: 'MCHC',
    formula: 'Hemoglobin ÷ Hematocrit × 100'
  }],
  'Lipid Profile': [{
    key: 'Total Cholesterol',
    label: 'Total cholesterol',
    unit: 'mg/dL',
    low: 0,
    high: 200,
    reference: '< 200',
    criticalHigh: 500
  }, {
    key: 'HDL',
    label: 'HDL cholesterol',
    unit: 'mg/dL',
    low: 40,
    high: 100,
    reference: '40–100',
    criticalLow: 10
  }, {
    key: 'LDL',
    label: 'LDL cholesterol',
    unit: 'mg/dL',
    low: 0,
    high: 100,
    reference: '< 100',
    criticalHigh: 400
  }, {
    key: 'Triglycerides',
    label: 'Triglycerides',
    unit: 'mg/dL',
    low: 0,
    high: 150,
    reference: '< 150',
    criticalHigh: 1000
  }],
  KFT: [{
    key: 'Creatinine',
    label: 'Creatinine',
    unit: 'mg/dL',
    low: 0.6,
    high: 1.2,
    reference: '0.6–1.2',
    criticalHigh: 10
  }, {
    key: 'Urea',
    label: 'Urea',
    unit: 'mg/dL',
    low: 15,
    high: 45,
    reference: '15–45',
    criticalHigh: 200
  }, {
    key: 'eGFR',
    label: 'eGFR',
    unit: 'mL/min/1.73m²',
    low: 60,
    high: 120,
    reference: '≥ 60',
    criticalLow: 15,
    calculated: 'eGFR',
    formula: 'CKD-EPI 2021 creatinine equation'
  }],
  'Thyroid Profile': [{
    key: 'TSH',
    label: 'TSH',
    unit: 'µIU/mL',
    low: 0.4,
    high: 4,
    reference: '0.4–4.0',
    criticalLow: 0.01,
    criticalHigh: 100
  }, {
    key: 'Free T4',
    label: 'Free T4',
    unit: 'ng/dL',
    low: 0.8,
    high: 1.8,
    reference: '0.8–1.8',
    criticalLow: 0.2,
    criticalHigh: 6
  }]
};

export const startingValues = {
  'ACC-1042': {
    Hb: '13.2',
    WBC: '11.8',
    Plt: '250',
    Hct: '',
    MCV: ''
  },
  'ACC-1041': {
    'Total Cholesterol': '',
    HDL: '',
    LDL: '',
    Triglycerides: ''
  },
  'ACC-1039': {
    Hb: '',
    WBC: '',
    Plt: '',
    Hct: '',
    MCV: ''
  },
  'ACC-1038': {
    Creatinine: '',
    Urea: ''
  },
  'ACC-1037': {
    TSH: '2.1',
    'Free T4': '1.2'
  }
};

export const previousValues = {
  'ACC-1042': {
    Hb: {
      value: '12.8',
      date: 'Oct 18, 2025'
    },
    WBC: {
      value: '8.4',
      date: 'Oct 18, 2025'
    }
  },
  'ACC-1041': {
    'Total Cholesterol': {
      value: '182',
      date: 'Oct 02, 2025'
    }
  },
  'ACC-1038': {
    Creatinine: {
      value: '0.9',
      date: 'Aug 15, 2025'
    }
  }
};

export const analyzerResults = {
  'ACC-1042': {
    Hb: '13.2',
    WBC: '11.8',
    Plt: '250',
    Hct: '41.2',
    MCV: '89.5'
  },
  'ACC-1041': {
    'Total Cholesterol': '186',
    HDL: '52',
    LDL: '108',
    Triglycerides: '130'
  },
  'ACC-1039': {
    Hb: '12.1',
    WBC: '7.6',
    Plt: '310',
    Hct: '37.4',
    MCV: '86.2'
  },
  'ACC-1038': {
    Creatinine: '1.0',
    Urea: '34'
  }
};

export const departmentsForResults = ['Hematology', 'Biochemistry', 'Immunology'];

export function mapTemplateToResultAnalytes(template) {
  if (!Array.isArray(template?.analytes)) return [];
  return template.analytes.map((item, index) => {
    const numericLimit = value => value == null || value === '' || !Number.isFinite(Number(value))
      ? undefined
      : Number(value);
    const low = numericLimit(item.low);
    const high = numericLimit(item.high);
    return {
      key: item.code?.trim() || item.id || `analyte-${index + 1}`,
      label: item.name || `Analyte ${index + 1}`,
      unit: item.unit || '',
      low,
      high,
      reference: item.referenceRange || item.reference || (
        low !== undefined && high !== undefined ? `${low}–${high}` : ''
      ),
      criticalLow: item.criticalEnabled === false ? undefined : numericLimit(item.criticalLow),
      criticalHigh: item.criticalEnabled === false ? undefined : numericLimit(item.criticalHigh),
      criticalNote: item.critical || '',
      calculated: item.type === 'Calculated' ? item.name : undefined,
      formula: item.calculationRule || item.formula || '',
      resultType: item.type || 'Manual',
      disabled: Boolean(item.disabled),
      disabledReason: item.disabledReason || '',
      deltaThreshold: numericLimit(item.deltaThreshold),
    };
  });
}
