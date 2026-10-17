const lazyComponent = (load) => () => load().then(({ default: Component }) => ({ Component }));

const internalRoutes = [
  {
    path: 'dashboard',
    lazy: lazyComponent(() => import('../modules/Dashboard')),
    meta: { requiresAuth: true },
  },
  {
    path: 'patients',
    lazy: lazyComponent(() => import('../modules/PatientsList')),
    meta: { requiresAuth: true, permission: 'PATIENT_VIEW' },
  },
  {
    path: 'patients/register',
    lazy: lazyComponent(() => import('../modules/PatientRegistration')),
    meta: { requiresAuth: true, permission: 'PATIENT_CREATE' },
  },
  {
    path: 'patients/:uhid',
    lazy: lazyComponent(() => import('../modules/PatientProfile')),
    meta: { requiresAuth: true },
  },
  {
    path: 'doctors',
    lazy: lazyComponent(() => import('../modules/DoctorList')),
    meta: { requiresAuth: true, permission: 'DOCTOR_VIEW' },
  },
  {
    path: 'doctors/:id',
    lazy: lazyComponent(() => import('../modules/DoctorProfile')),
    meta: { requiresAuth: true },
  },
  {
    path: 'appointments',
    lazy: lazyComponent(() => import('../modules/AppointmentCalendar')),
    meta: { requiresAuth: true, permission: 'APPOINTMENT_VIEW' },
  },
  {
    path: 'appointments/book',
    lazy: lazyComponent(() => import('../modules/AppointmentBooking')),
    meta: { requiresAuth: true, permission: 'APPOINTMENT_CREATE' },
  },
  {
    path: 'appointments/:id',
    lazy: lazyComponent(() => import('../modules/AppointmentDetails')),
    meta: { requiresAuth: true },
  },
  {
    path: 'opd/queue',
    lazy: lazyComponent(() => import('../modules/OpdQueue')),
    meta: { requiresAuth: true, permission: 'OPD_VIEW' },
  },
  {
    path: 'opd/consultation',
    lazy: lazyComponent(() => import('../modules/ConsultationWorkspace')),
    meta: { requiresAuth: true, permission: 'OPD_VIEW' },
  },
  {
    path: 'clinical/notes',
    lazy: lazyComponent(() => import('../modules/ClinicalNotes')),
    meta: { requiresAuth: true, permission: 'CLINICAL_NOTES_VIEW' },
  },
  {
    path: 'diagnoses',
    lazy: lazyComponent(() => import('../modules/DiagnosisSearch')),
    meta: { requiresAuth: true, permission: 'CLINICAL_NOTES_VIEW' },
  },
  {
    path: 'prescriptions',
    lazy: lazyComponent(() => import('../modules/PrescriptionManager')),
    meta: { requiresAuth: true, permission: 'PRESCRIPTION_VIEW' },
  },
  {
    path: 'laboratory',
    lazy: lazyComponent(() => import('../modules/Laboratory')),
    meta: { requiresAuth: true, permission: 'LAB_VIEW' },
  },
  {
    path: 'radiology',
    lazy: lazyComponent(() => import('../modules/Radiology')),
    meta: { requiresAuth: true, permission: 'RADIOLOGY_VIEW' },
  },
  {
    path: 'dicom',
    lazy: lazyComponent(() => import('../modules/DicomViewer')),
    meta: { requiresAuth: true, permission: 'RADIOLOGY_VIEW' },
  },
  {
    path: 'ipd',
    lazy: lazyComponent(() => import('../modules/IpdDashboard')),
    meta: { requiresAuth: true, permission: 'IPD_VIEW' },
  },
  {
    path: 'beds',
    lazy: lazyComponent(() => import('../modules/BedManagement')),
    meta: { requiresAuth: true, permission: 'IPD_VIEW' },
  },
  {
    path: 'billing',
    lazy: lazyComponent(() => import('../modules/PatientBilling')),
    meta: { requiresAuth: true, permission: 'BILLING_VIEW' },
  },
  {
    path: 'payments',
    lazy: lazyComponent(() => import('../modules/Payments')),
    meta: { requiresAuth: true, permission: 'BILLING_PAY' },
  },
  {
    path: 'refunds',
    lazy: lazyComponent(() => import('../modules/Refunds')),
    meta: { requiresAuth: true, permission: 'BILLING_REFUND' },
  },
  {
    path: 'notifications',
    lazy: lazyComponent(() => import('../modules/NotificationCenter')),
    meta: { requiresAuth: true },
  },
  {
    path: 'documents',
    lazy: lazyComponent(() => import('../modules/DocumentManager')),
    meta: { requiresAuth: true, permission: 'DOCUMENT_VIEW' },
  },
  {
    path: 'reports',
    lazy: lazyComponent(() => import('../modules/HospitalReports')),
    meta: { requiresAuth: true, permission: 'REPORT_VIEW' },
  },
  {
    path: 'audit-logs',
    lazy: lazyComponent(() => import('../modules/AuditLogs')),
    meta: { requiresAuth: true, permission: 'AUDIT_VIEW' },
  },
  {
    path: 'users',
    lazy: lazyComponent(() => import('../modules/UserManagement')),
    meta: { requiresAuth: true, permission: 'USER_VIEW' },
  },
  {
    path: 'roles',
    lazy: lazyComponent(() => import('../modules/RoleManagement')),
    meta: { requiresAuth: true, permission: 'RBAC_MANAGE' },
  },
  {
    path: 'departments',
    lazy: lazyComponent(() => import('../modules/DepartmentList')),
    meta: { requiresAuth: true, permission: 'MASTER_VIEW' },
  },
  {
    path: 'settings',
    lazy: lazyComponent(() => import('../modules/Settings')),
    meta: { requiresAuth: true, permission: 'SETTINGS_VIEW' },
  },
  {
    path: 'organization',
    lazy: lazyComponent(() => import('../modules/Organization')),
    meta: { requiresAuth: true, permission: 'ORGANIZATION_VIEW' },
  },
  {
    path: 'branches',
    lazy: lazyComponent(() => import('../modules/BranchManagement')),
    meta: { requiresAuth: true, permission: 'BRANCH_VIEW' },
  },
  {
    path: 'saas/companies',
    lazy: lazyComponent(() => import('../modules/CompanyManagement')),
    meta: { requiresAuth: true, permission: 'SAAS_ADMIN' },
  },
  {
    path: 'saas/onboarding',
    lazy: lazyComponent(() => import('../modules/HospitalOnboarding')),
    meta: { requiresAuth: true },
  },
  {
    path: 'owner/dashboard',
    lazy: lazyComponent(() => import('../modules/OwnerDashboard')),
    meta: { requiresAuth: true, permission: 'ORGANIZATION_VIEW' },
  },
  {
    path: 'owner/invite-admin',
    lazy: lazyComponent(() => import('../modules/OwnerInviteAdmin')),
    meta: { requiresAuth: true, permission: 'ORGANIZATION_VIEW' },
  },
  {
    path: 'admin/dashboard',
    lazy: lazyComponent(() => import('../modules/HospitalAdminDashboard')),
    meta: { requiresAuth: true, permission: 'HOSPITAL_ADMIN_DASHBOARD' },
  },
  {
    path: 'saas/billing',
    lazy: lazyComponent(() => import('../modules/SaaSBilling')),
    meta: { requiresAuth: true, permission: 'SAAS_ADMIN' },
  },
  {
    path: 'feature-management',
    lazy: lazyComponent(() => import('../modules/FeatureManagement')),
    meta: { requiresAuth: true, permission: 'SAAS_ADMIN' },
  },
];

export default internalRoutes;
