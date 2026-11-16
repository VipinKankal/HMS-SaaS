// Read-only projection. The SUPER_ADMIN route must enforce authentication in the app.
// Never expose Owner/Admin-targeted onboarding notifications in the platform inbox.
export function projectSuperAdminPhase6Inbox(state) {
  const hospitals = new Map((state?.hospitals || []).map((hospital) => [hospital.id, hospital]));
  return (state?.notifications || []).filter((item) => {
    if (item.recipient !== 'SUPER_ADMIN' || item.recipientId !== 'SUPER_ADMIN' || item.cleared) return false;
    const hospital = hospitals.get(item.hospitalId);
    return hospital?.organizationId === item.organizationId &&
      hospital.registeredBranches?.some((branch) => branch.branchId === item.branchId);
  }).map((item) => ({
    ...item,
    source: 'Hospital Onboarding & Emergency Alerts',
    priority: item.eventType?.startsWith('EMERGENCY_VACANCY') ? 'Critical' : 'Normal',
    route: item.relatedPath || '/super-admin/hospitals',
    message: item.message || item.body || item.title,
  }));
}
