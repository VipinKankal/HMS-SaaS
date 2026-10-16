const patientPortalRoutes = [
  {
    path: 'patient',
    component: import('../modules/patient_portal/PatientDashboard').then(mod => mod.PatientDashboard),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/appointments',
    component: import('../modules/patient_portal/PatientAppointments').then(mod => mod.PatientAppointments),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/visits',
    component: import('../modules/patient_portal/PatientVisits').then(mod => mod.PatientVisits),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/laboratory-reports',
    component: import('../modules/patient_portal/LaboratoryReportsPortal').then(mod => mod.LaboratoryReportsPortal),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/radiology-reports',
    component: import('../modules/patient_portal/RadiologyReportsPortal').then(mod => mod.RadiologyReportsPortal),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/prescriptions',
    component: import('../modules/patient_portal/PatientPrescriptions').then(mod => mod.PatientPrescriptions),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/billing',
    component: import('../modules/patient_portal/PatientBillingPortal').then(mod => mod.PatientBillingPortal),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/documents',
    component: import('../modules/patient_portal/PatientDocuments').then(mod => mod.PatientDocuments),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/notifications',
    component: import('../modules/patient_portal/PatientNotifications').then(mod => mod.PatientNotifications),
    meta: { requiresAuth: true, patientPortal: true },
  },
  {
    path: 'patient/profile',
    component: import('../modules/patient_portal/PatientProfilePortal').then(mod => mod.PatientProfilePortal),
    meta: { requiresAuth: true, patientPortal: true },
  },
];

export default patientPortalRoutes;