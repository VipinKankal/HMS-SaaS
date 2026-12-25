export const patients = [{
  id: 'PT-20481',
  name: 'R. Sharma',
  age: 45,
  sex: 'M'
}, {
  id: 'PT-19307',
  name: 'M. Iyer',
  age: 28,
  sex: 'F'
}, {
  id: 'PT-22714',
  name: 'A. Khan',
  age: 51,
  sex: 'M'
}, {
  id: 'PT-18862',
  name: 'S. Patel',
  age: 36,
  sex: 'F'
}, {
  id: 'PT-21409',
  name: 'N. Das',
  age: 63,
  sex: 'F'
}, {
  id: 'PT-17653',
  name: 'G. Gupta',
  age: 42,
  sex: 'M'
}];

export const testMaster = [{
  name: 'Complete Blood Count',
  sample: 'EDTA',
  department: 'Hematology'
}, {
  name: 'CBC',
  sample: 'EDTA',
  department: 'Hematology'
}, {
  name: 'Lipid Profile',
  sample: 'SST',
  department: 'Biochemistry'
}, {
  name: 'HbA1c',
  sample: 'EDTA',
  department: 'Biochemistry'
}, {
  name: 'LFT',
  sample: 'SST',
  department: 'Biochemistry'
}, {
  name: 'KFT',
  sample: 'Serum',
  department: 'Biochemistry'
}, {
  name: 'TSH',
  sample: 'SST',
  department: 'Immunology'
}, {
  name: 'PT/INR',
  sample: 'Citrate',
  department: 'Coagulation'
}, {
  name: 'Electrolytes',
  sample: 'Heparin',
  department: 'Biochemistry'
}];

export const sampleTypes = ['EDTA', 'SST', 'Serum', 'Citrate', 'Heparin'];

export const localDateTimeValue = () => {
  const date = new Date();
  const pad = value => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
};

export const seed = () => {
  const today = new Date().toISOString().slice(0, 10);
  const pending = patients.map((patient, index) => {
    const test = testMaster[index % testMaster.length];
    const accession = `ACC-${1042 - index}`;
    return {
      accession,
      patientId: patient.id,
      patient: patient.name,
      age: patient.age,
      sex: patient.sex,
      tests: test.name,
      container: test.sample,
      priority: ['STAT', 'Urgent', 'Routine'][index % 3],
      department: test.department,
      collector: 'Unassigned',
      status: 'Pending',
      collectionSite: 'Outpatient',
      barcode: accession,
      collectedAt: `${today}T09:${String(15 - index).padStart(2, '0')}`
    };
  });
  const collected = patients.slice(0, 3).map((patient, index) => {
    const accession = `ACC-${1019 - index}`;
    const test = testMaster[(index + 2) % testMaster.length];
    return {
      accession,
      patientId: patient.id,
      patient: patient.name,
      age: patient.age,
      sex: patient.sex,
      tests: test.name,
      container: test.sample,
      priority: 'Routine',
      department: test.department,
      collector: 'P. Nair',
      status: 'Collected',
      collectionSite: 'Outpatient',
      barcode: accession,
      collectedAt: `${today}T08:42`
    };
  });
  const rejected = {
    ...pending[4],
    accession: 'ACC-0961',
    barcode: 'ACC-0961',
    status: 'Rejected',
    collector: 'P. Nair',
    rejectionReason: 'Hemolyzed'
  };
  return [...pending, ...collected, rejected];
};

export const nextAccessionNumber = (rows) => Math.max(1043, ...rows.map((row) => Number(row.accession.replace('ACC-', '')) || 0)) + 1
