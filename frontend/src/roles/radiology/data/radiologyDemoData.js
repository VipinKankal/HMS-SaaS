export const radiologyPatients = [
  { id: 'P000123', name: 'Rajesh Kumar', age: 42, sex: 'Male', branch: 'Main Branch' },
  { id: 'P000124', name: 'Anjali Sharma', age: 36, sex: 'Female', branch: 'Main Branch' },
  { id: 'P000125', name: 'Suresh Yadav', age: 58, sex: 'Male', branch: 'Main Branch' },
  { id: 'P000126', name: 'Neha Patel', age: 29, sex: 'Female', branch: 'Main Branch' },
];
export const radiologyStudies = [
  { id: 'XR-1001', patientId: 'P000123', examination: 'Chest X-ray PA View', bodyPart: 'Chest', side: 'N/A', views: ['PA'], doctor: 'Dr. Mehta', priority: 'Urgent', status: 'Requested', reportStatus: 'Unreleased', attempt: 0, images: [] },
  { id: 'XR-1002', patientId: 'P000124', examination: 'Knee X-ray AP/Lateral', bodyPart: 'Knee', side: 'Right', views: ['AP', 'Lateral'], doctor: 'Dr. Priya Rao', priority: 'Routine', status: 'QC Pending', reportStatus: 'Unreleased', attempt: 1, images: [{ name: 'knee-ap.dcm', size: 4200000 }] },
  { id: 'XR-1003', patientId: 'P000125', examination: 'Lumbar Spine X-ray', bodyPart: 'Spine', side: 'N/A', views: ['AP', 'Lateral'], doctor: 'Dr. Mehta', priority: 'Urgent', status: 'QC Failed', reportStatus: 'Unreleased', attempt: 1, images: [{ name: 'spine.dcm', size: 3800000 }], qcReason: 'Missing lateral view' },
  { id: 'XR-1004', patientId: 'P000126', examination: 'Wrist X-ray AP/Oblique', bodyPart: 'Wrist', side: 'Left', views: ['AP', 'Oblique'], doctor: 'Dr. Arjun Shah', priority: 'Routine', status: 'Re-upload Required', reportStatus: 'Unreleased', attempt: 1, images: [] },
  { id: 'XR-1005', patientId: 'P000123', examination: 'Shoulder X-ray', bodyPart: 'Shoulder', side: 'Left', views: ['AP'], doctor: 'Dr. Mehta', priority: 'Routine', status: 'Images Shared', reportStatus: 'Released', attempt: 1, images: [{ name: 'shoulder.dcm', size: 5100000 }] },
  { id: 'XR-1006', patientId: 'P000124', examination: 'Pelvis X-ray', bodyPart: 'Pelvis', side: 'N/A', views: ['AP'], doctor: 'Dr. Priya Rao', priority: 'Routine', status: 'Completed', reportStatus: 'Released', attempt: 1, images: [{ name: 'pelvis.dcm', size: 6100000 }] },
];
export const radiologySeed = { studies: radiologyStudies, reports: [], notifications: [{ id: 'RN-001', title: 'Urgent request received', message: 'XR-1001 requires priority upload.', type: 'New urgent request', read: false, studyId: 'XR-1001' }, { id: 'RN-002', title: 'QC failed', message: 'XR-1003 requires re-upload.', type: 'Re-upload required', read: false, studyId: 'XR-1003' }], timeline: radiologyStudies.flatMap((study) => [{ id: `${study.id}-created`, studyId: study.id, action: 'Request created', actor: 'Radiology Desk', time: '01 Nov 2026 08:30' }]) };
export const patientFor = (id) => radiologyPatients.find((patient) => patient.id === id);
