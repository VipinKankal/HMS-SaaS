export const demoId = (value) => `50000000-0000-4000-8000-${String(value).padStart(12, '0')}`;
export const demoBranch = { id: demoId(2), name: 'Central Branch, Pune', code: 'AAR-CENTRAL' };
export const demoOrganization = { id: demoId(1), name: 'Aarogya Multispeciality Hospital' };
export const demoRoles = [
  { code: 'DOCTOR', name: 'Doctor' },
  { code: 'RECEPTIONIST', name: 'Receptionist' },
  { code: 'LABORATORY_STAFF', name: 'Laboratory Staff' },
  { code: 'RADIOLOGY_STAFF', name: 'Radiology Staff' },
];
export const demoSession = {
  user: {
    id: demoId(3),
    firstName: 'Priya',
    lastName: 'Deshmukh',
    email: 'priya.admin@example.test',
    organizationId: demoOrganization.id,
  },
  organization: demoOrganization,
  branches: [demoBranch],
  roles: ['HOSPITAL_ADMIN'],
  permissions: [
    'USER_VIEW',
    'USER_CREATE',
    'USER_UPDATE',
    'USER_DISABLE',
    'STAFF_AUDIT_VIEW',
    'STAFF_AUDIT_EXPORT',
    'DOCUMENT_VIEW',
    'DOCUMENT_UPLOAD',
    'AUDIT_VIEW',
  ],
};
const iso = (date) => date.toISOString();
export function seedDemo() {
  const now = new Date();
  const offset = (days) => iso(new Date(now.getTime() + days * 86400000));
  const monday = new Date(now);
  monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7));
  const dutyDate = monday.toLocaleDateString('en-CA');
  const scoped = { organizationId: demoOrganization.id, branchId: demoBranch.id };
  const departments = [
    'General Medicine',
    'Cardiology',
    'Front Office',
    'Finance',
    'Laboratory',
    'Radiology',
  ].map((name, index) => ({
    id: demoId(10 + index),
    ...scoped,
    name,
    code: `DEP-${index + 1}`,
    status: 'ACTIVE',
  }));
  const definitions = [
    {
      id: demoId(20),
      ...scoped,
      code: 'MORNING',
      name: 'Morning Shift',
      startTime: '08:00',
      endTime: '16:00',
      crossesMidnight: false,
      status: 'ACTIVE',
    },
    {
      id: demoId(21),
      ...scoped,
      code: 'EVENING',
      name: 'Evening Shift',
      startTime: '16:00',
      endTime: '23:00',
      crossesMidnight: false,
      status: 'ACTIVE',
    },
    {
      id: demoId(22),
      ...scoped,
      code: 'NIGHT',
      name: 'Night Shift',
      startTime: '23:00',
      endTime: '08:00',
      crossesMidnight: true,
      status: 'ACTIVE',
    },
  ];
  const names = [
    ['Meera', 'Kulkarni'],
    ['Rohan', 'Patil'],
    ['Neha', 'Shah'],
    ['Amit', 'Joshi'],
    ['Kavita', 'Rao'],
    ['Sameer', 'Desai'],
    ['Pooja', 'Nair'],
    ['Vikram', 'Shinde'],
    ['Ananya', 'Iyer'],
    ['Suresh', 'Kadam'],
  ];
  const staff = names.map(([firstName, lastName], index) => ({
    id: demoId(100 + index),
    ...scoped,
    employeeCode: `EMP-${String(index + 1).padStart(4, '0')}`,
    firstName,
    lastName,
    email: `${firstName.toLowerCase()}.${lastName.toLowerCase()}@example.test`,
    phone: `+91987654${String(3200 + index)}`,
    roleCodes: [demoRoles[index % demoRoles.length].code],
    branchIds: [demoBranch.id],
    departmentId: departments[[1, 2, 3, 4][index % 4]].id,
    departmentNames: departments[[1, 2, 3, 4][index % 4]].name,
    employmentStatus: index === 8 ? 'INACTIVE' : 'ACTIVE',
    accountStatus:
      index < 6
        ? 'ACTIVE'
        : index < 8
          ? 'PENDING_ACTIVATION'
          : index === 8
            ? 'DISABLED'
            : 'SUSPENDED',
    onboardingStatus: index < 5 ? 'COMPLETED' : index < 8 ? 'IN_PROGRESS' : 'PENDING',
    invitationStatus: index < 6 ? 'ACCEPTED' : index === 7 ? 'EXPIRED' : 'SENT',
    credentialStatus: index < 6 ? 'VERIFIED' : 'PENDING',
    createdAt: offset(-45 + index * 3),
    updatedAt: offset(-index),
    joiningDate: offset(-40 + index).slice(0, 10),
    lastLoginAt: index < 6 ? offset(-index) : null,
    workUnit: index % 2 ? 'Outpatient Wing' : 'Main Building',
    reportingManager: demoId(3),
    emergencyContact: `+91987655${String(3200 + index)}`,
    notes: 'Synthetic staff record for Hospital Admin demo.',
  }));
  const professional = Object.fromEntries(
    staff.map((person, index) => [
      person.id,
      {
        gender: index % 2 ? 'MALE' : 'FEMALE',
        dateOfBirth: `198${index % 10}-06-15`,
        qualification:
          index % 5 === 0
            ? 'MBBS, MD'
            : index % 5 === 4
              ? 'MBBS, DMRD'
              : index % 5 === 3
                ? 'B.Sc. Medical Laboratory Technology'
                : 'B.Com',
        designation:
          index % 5 === 0
            ? 'Consultant'
            : index % 5 === 4
              ? 'Consultant Radiologist'
              : 'Senior Executive',
        employmentType: 'FULL_TIME',
        joiningDate: person.joiningDate,
        specialization:
          index % 5 === 0 ? 'Cardiology' : index % 5 === 4 ? 'Diagnostic Radiology' : null,
        registrationNumber: [0, 4].includes(index % 5) ? `MH-DEMO-${1000 + index}` : null,
        medicalCouncil: [0, 4].includes(index % 5) ? 'Maharashtra Medical Council' : null,
        registrationJurisdiction: [0, 4].includes(index % 5) ? 'Maharashtra' : null,
        experienceYears: 5 + index,
        assignedDesk: index % 5 === 1 ? 'OPD Reception Counter 1' : null,
        laboratorySection: index % 5 === 3 ? 'Clinical Pathology' : null,
        imagingExpertise: index % 5 === 4 ? 'CT, MRI' : null,
      },
    ])
  );
  const invitations = staff.map((person, index) => ({
    id: demoId(200 + index),
    ...scoped,
    userId: person.id,
    staffName: `${person.firstName} ${person.lastName}`,
    email: person.email,
    roleCode: person.roleCodes[0],
    status: person.invitationStatus,
    resendCount: 0,
    lastSentAt: offset(-7),
    expiresAt: offset(index === 7 ? -1 : 5),
    acceptedAt: person.invitationStatus === 'ACCEPTED' ? offset(-10) : null,
    createdAt: person.createdAt,
    updatedAt: person.updatedAt,
  }));
  const checklists = Object.fromEntries(
    staff.map((person, index) => [
      person.id,
      {
        staffId: person.id,
        ...scoped,
        completionPercent: index < 5 ? 100 : index < 8 ? 60 : 20,
        updatedAt: offset(-index),
        checkpoints: [
          ['IDENTITY', 'Identity Information'],
          ['INVITATION', 'Invitation Accepted'],
          ['DOCUMENTS', 'Required Documents'],
          ['SHIFT', 'Duty Assignment'],
          ['ORIENTATION', 'Staff Orientation'],
        ].map(([key, label], position) => ({
          key,
          label,
          completed: index < 5 || position < (index < 8 ? 3 : 1),
          derived: key !== 'ORIENTATION',
          completedAt: index < 5 ? offset(-3) : null,
        })),
      },
    ])
  );
  const shifts = staff.slice(0, 6).map((person, index) => ({
    id: demoId(300 + index),
    ...scoped,
    userId: person.id,
    staffName: `${person.firstName} ${person.lastName}`,
    roleCodes: person.roleCodes,
    departmentNames: person.departmentNames,
    workUnit: person.workUnit,
    shiftDefinitionId: definitions[index % 2].id,
    shiftCode: definitions[index % 2].code,
    shiftName: definitions[index % 2].name,
    shiftDate: dutyDate,
    startAt: `${dutyDate}T${definitions[index % 2].startTime}:00+05:30`,
    endAt: `${dutyDate}T${definitions[index % 2].endTime}:00+05:30`,
    status: 'ASSIGNED',
    notes: 'Demo duty roster',
    createdAt: offset(-3),
    updatedAt: offset(-3),
  }));
  const documents = staff.slice(0, 7).map((person, index) => ({
    metadataId: demoId(400 + index),
    documentId: demoId(420 + index),
    staffId: person.id,
    ...scoped,
    category: index % 5 === 0 ? 'MEDICAL_REGISTRATION' : 'QUALIFICATION',
    title: index % 5 === 0 ? 'Medical Registration Certificate' : 'Qualification Certificate',
    fileName: 'demo-certificate.txt',
    mimeType: 'text/plain',
    fileSize: 82,
    contentBase64: btoa(
      'HMS SaaS DEMO DOCUMENT\nSynthetic certificate for frontend testing. Not a valid credential.'
    ),
    verificationStatus: index < 4 ? 'VERIFIED' : index === 6 ? 'REJECTED' : 'UNVERIFIED',
    issueDate: offset(-90).slice(0, 10),
    expiresAt: offset(index === 0 ? 15 : index === 6 ? -2 : 180),
    expired: index === 6,
    expiringSoon: index === 0,
    createdAt: offset(-25),
    updatedAt: offset(-4),
  }));
  const categories = [
    { id: demoId(30), name: 'Hematology' },
    { id: demoId(31), name: 'Biochemistry' },
  ];
  const sampleTypes = [
    { id: demoId(32), name: 'Blood' },
    { id: demoId(33), name: 'Urine' },
  ];
  const modalities = [
    { id: demoId(34), name: 'X-Ray' },
    { id: demoId(35), name: 'MRI' },
    { id: demoId(36), name: 'CT' },
  ];
  const laboratory = [
    ['Complete Blood Count', 'CBC'],
    ['Fasting Blood Glucose', 'FBS'],
    ['Liver Function Test', 'LFT'],
    ['Kidney Function Test', 'KFT'],
    ['Lipid Profile', 'LIPID'],
    ['Urine Routine', 'URINE'],
  ].map(([name, code], index) => ({
    id: demoId(500 + index),
    ...scoped,
    name,
    code,
    categoryId: categories[index % 2].id,
    sampleTypeId: sampleTypes[index === 5 ? 1 : 0].id,
    measurementUnits: 'mg/dL',
    referenceRangeConfig: 'According to age-specific laboratory protocol',
    turnaroundMinutes: 120 + index * 30,
    preparationInstructions: index === 1 ? 'Fast for 8 hours' : 'No specific preparation',
    collectionMethod: 'Standard specimen collection',
    resultFormat: 'STRUCTURED',
    status: index === 5 ? 'INACTIVE' : 'ACTIVE',
    pricingStatus: 'PRICING_REQUIRED',
    createdAt: offset(-30),
    updatedAt: offset(-index),
  }));
  const radiology = [
    ['Chest X-Ray', 'CXR'],
    ['MRI Brain', 'MRI-BRAIN'],
    ['CT Abdomen', 'CT-ABD'],
  ].map(([name, code], index) => ({
    id: demoId(600 + index),
    ...scoped,
    name,
    code,
    modalityId: modalities[index].id,
    bodyPart: index === 0 ? 'Chest' : index === 1 ? 'Brain' : 'Abdomen',
    durationMinutes: 15 + index * 15,
    description: 'Synthetic diagnostic service definition',
    patientPreparation: 'Follow radiology department instructions',
    contrastRequirement: index === 2 ? 'REQUIRED' : 'NOT_REQUIRED',
    reportingDepartment: 'Radiology',
    internalNotes: 'Demo metadata only',
    status: 'ACTIVE',
    pricingStatus: 'PRICING_REQUIRED',
    createdAt: offset(-25),
    updatedAt: offset(-index),
  }));
  const wards = [
    {
      id: demoId(700),
      ...scoped,
      name: 'General Medicine Ward',
      code: 'WARD-GM',
      wardType: 'GENERAL',
      description: 'General inpatient care',
      status: 'ACTIVE',
      building: 'Main Building',
      floor: 2,
      genderPolicy: 'ANY',
    },
    {
      id: demoId(701),
      ...scoped,
      name: 'Intensive Care Unit',
      code: 'WARD-ICU',
      wardType: 'ICU',
      description: 'Critical care',
      status: 'ACTIVE',
      building: 'Clinical Block',
      floor: 1,
      genderPolicy: 'ANY',
    },
  ].map((row) => ({ ...row, createdAt: offset(-40), updatedAt: offset(-7) }));
  const rooms = [
    {
      id: demoId(710),
      ...scoped,
      wardId: wards[0].id,
      roomNumber: '201',
      roomType: 'GENERAL',
      location: 'Second Floor',
      capacity: 4,
      status: 'ACTIVE',
      notes: 'General ward room',
    },
    {
      id: demoId(711),
      ...scoped,
      wardId: wards[1].id,
      roomNumber: 'ICU-101',
      roomType: 'ICU',
      location: 'First Floor',
      capacity: 3,
      status: 'ACTIVE',
      notes: 'Intensive care room',
    },
  ].map((row) => ({ ...row, createdAt: offset(-35), updatedAt: offset(-5) }));
  const beds = Array.from({ length: 7 }, (_, index) => ({
    id: demoId(720 + index),
    ...scoped,
    roomId: rooms[index < 4 ? 0 : 1].id,
    wardId: wards[index < 4 ? 0 : 1].id,
    bedNumber: `B-${index + 1}`,
    bedType: index < 4 ? 'STANDARD' : 'ICU',
    status: [
      'AVAILABLE',
      'OCCUPIED',
      'CLEANING',
      'MAINTENANCE',
      'AVAILABLE',
      'OCCUPIED',
      'RESERVED',
    ][index],
    active: true,
    equipment: index < 4 ? [] : ['OXYGEN', 'PATIENT_MONITOR'],
    notes: 'Demo inventory record',
    createdAt: offset(-30),
    updatedAt: offset(-2),
  }));
  const packages = [
    {
      id: demoId(800),
      ...scoped,
      name: 'Executive Health Screening',
      code: 'PKG-EXEC',
      category: 'Preventive Care',
      departmentId: departments[0].id,
      departmentName: departments[0].name,
      description: 'Demo preventive care definition',
      includedDays: 1,
      roomCategory: 'Outpatient',
      coverageStartRule: 'On registration',
      clinicalEligibilityNotes: 'Adults with a clinician referral',
      exclusions: 'Emergency treatment and medicines',
      status: 'DRAFT',
      currentVersion: 1,
      pricingStatus: 'PRICING_REQUIRED',
      includedServices: [
        {
          serviceType: 'LAB',
          serviceId: laboratory[0].id,
          serviceName: laboratory[0].name,
          quantity: 1,
          coverageNotes: 'One test',
          active: true,
        },
      ],
      createdAt: offset(-10),
      updatedAt: offset(-3),
      internalNotes: 'Definition only. Owner pricing is separate.',
    },
  ];
  const audit = staff.slice(0, 5).map((person, index) => ({
    id: demoId(900 + index),
    ...scoped,
    userId: demoId(3),
    actor: 'Priya Deshmukh',
    action: index === 0 ? 'STAFF_ACCOUNT_STATUS_CHANGED' : 'STAFF_PROFILE_UPDATED',
    module: index === 0 ? 'STAFF_ACCESS' : 'STAFF',
    entityType: 'Staff',
    entityId: person.id,
    timestamp: offset(-index),
    outcome: 'SUCCESS',
    oldValues: null,
    newValues: 'Demo seed event',
  }));
  const notifications = [
    {
      id: demoId(950),
      ...scoped,
      title: 'Pending staff invitations',
      body: 'Two synthetic staff invitations require follow-up.',
      eventType: 'STAFF_INVITATION_PENDING',
      status: 'DELIVERED',
      readAt: null,
      createdAt: offset(-1),
      relatedPath: '/hospital-admin/invitations',
    },
    {
      id: demoId(951),
      ...scoped,
      title: 'Document expiry reminder',
      body: 'A demo professional certificate expires in 15 days.',
      eventType: 'STAFF_DOCUMENT_EXPIRING',
      status: 'DELIVERED',
      readAt: null,
      createdAt: offset(-2),
      relatedPath: '/hospital-admin/documents',
    },
  ];
  return {
    version: 1,
    organizationId: demoOrganization.id,
    branchId: demoBranch.id,
    departments,
    definitions,
    staff,
    professional,
    invitations,
    checklists,
    shifts,
    documents,
    categories,
    sampleTypes,
    modalities,
    catalogs: { laboratory, radiology, wards, rooms, beds, 'ipd-packages': packages },
    packageVersions: { [packages[0].id]: [structuredClone(packages[0])] },
    audit,
    notifications,
    requests: {},
    admin: {
      id: demoId(3),
      ...scoped,
      firstName: 'Priya',
      lastName: 'Deshmukh',
      email: 'priya.admin@example.test',
      phone: '+919876540001',
      employeeCode: 'ADM-0001',
      accountStatus: 'ACTIVE',
      employmentStatus: 'ACTIVE',
      roleCodes: ['HOSPITAL_ADMIN'],
      departmentNames: 'Administration',
      branchIds: [demoBranch.id],
      createdAt: offset(-100),
      lastLoginAt: offset(0),
    },
  };
}
