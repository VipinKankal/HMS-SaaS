export function createHospitalAdminDemoData(organizationId, now = Date.now()) {
  const date = (days) => new Date(now + days * 86400000).toISOString();
  const active = (branchId, branchName, name, email) => ({
    organizationId,
    branchId,
    branchName,
    admin: { name, email, accountStatus: 'ACTIVE', firstLoginAt: date(-25) },
    invitation: {
      id: `demo-invite-${branchId}`,
      status: 'ACCEPTED',
      sentAt: date(-30),
      expiresAt: date(-23),
      resendEligibleAt: date(-30),
      resendCount: 0,
    },
    invitationEligible: false,
    eligibilityReason: 'This branch already has an active Hospital Admin.',
  });
  return [
    active('demo-main', 'Main Branch', 'Dr. Meera Kulkarni', 'meera@aarogya.example'),
    active('demo-east', 'East Branch', 'Rahul Shah', 'rahul@aarogya.example'),
    {
      organizationId,
      branchId: 'demo-west',
      branchName: 'West Branch',
      admin: {
        name: 'Priya Joshi',
        email: 'priya@aarogya.example',
        accountStatus: 'INVITED',
        firstLoginAt: null,
      },
      invitation: {
        id: 'demo-invite-west',
        status: 'PENDING',
        sentAt: date(-2),
        expiresAt: date(5),
        resendEligibleAt: date(-2),
        resendCount: 0,
      },
      invitationEligible: false,
      eligibilityReason: 'An invitation is already pending for this branch.',
    },
    {
      organizationId,
      branchId: 'demo-north',
      branchName: 'North Branch',
      admin: null,
      invitation: null,
      invitationEligible: true,
      eligibilityReason: null,
    },
  ];
}
