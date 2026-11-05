export function demoSummary(module, rows, metrics) {
  const count = (predicate) => rows.filter(predicate).length;
  const total = [
    `Total ${module === 'directory' || module === 'onboarding' ? 'Staff' : 'Records'}`,
    rows.length,
  ];
  if (['directory', 'onboarding'].includes(module))
    return [
      total,
      ['Active Accounts', count((row) => row.accountStatus === 'ACTIVE')],
      [
        'Inactive / Suspended',
        count((row) => ['DISABLED', 'SUSPENDED'].includes(row.accountStatus)),
      ],
      ['Onboarding Pending', count((row) => row.onboardingStatus !== 'COMPLETED')],
    ];
  if (module === 'invitations')
    return [
      total,
      ['Pending', count((row) => ['PENDING', 'SENT'].includes(row.status))],
      ['Accepted', count((row) => row.status === 'ACCEPTED')],
      ['Expired', count((row) => row.status === 'EXPIRED')],
      ['Cancelled', count((row) => row.status === 'REVOKED')],
    ];
  if (module === 'access')
    return [
      ['Active Accounts', count((row) => row.accountStatus === 'ACTIVE')],
      ['Disabled Accounts', count((row) => row.accountStatus === 'DISABLED')],
      ['Pending Activation', count((row) => row.accountStatus === 'PENDING_ACTIVATION')],
      ['Recent Changes', metrics?.recentAccessChanges],
    ];
  if (module === 'shifts') {
    const assigned = new Set(
      rows.filter((row) => row.status !== 'CANCELLED').map((row) => row.userId)
    );
    let conflicts = 0;
    for (let i = 0; i < rows.length; i += 1)
      for (let j = i + 1; j < rows.length; j += 1)
        if (
          rows[i].userId === rows[j].userId &&
          rows[i].status !== 'CANCELLED' &&
          rows[j].status !== 'CANCELLED' &&
          Date.parse(rows[i].startAt) < Date.parse(rows[j].endAt) &&
          Date.parse(rows[i].endAt) > Date.parse(rows[j].startAt)
        )
          conflicts += 1;
    return [
      ['Assigned Staff (selected week)', assigned.size],
      [
        'Unassigned Staff (selected week)',
        metrics ? Math.max(0, metrics.totalStaff - assigned.size) : undefined,
      ],
      [
        'Upcoming Assignments',
        count((row) => row.status !== 'CANCELLED' && Date.parse(row.startAt) > Date.now()),
      ],
      ['Scheduling Conflicts', conflicts],
    ];
  }
  if (module === 'documents')
    return [
      total,
      ['Pending Verification', count((row) => row.verificationStatus === 'UNVERIFIED')],
      ['Verified', count((row) => row.verificationStatus === 'VERIFIED')],
      ['Expiring Soon', count((row) => row.expiringSoon && !row.expired)],
      ['Expired', count((row) => row.expired)],
    ];
  if (module === 'checklist')
    return [
      total,
      ['Completed', count((row) => row.completionPercent === 100)],
      ['In Progress', count((row) => row.completionPercent > 0 && row.completionPercent < 100)],
      ['Pending', count((row) => !row.completionPercent)],
    ];
  if (module === 'audit')
    return [
      ['Staff Changes', count((row) => row.module === 'STAFF')],
      ['Access Changes', count((row) => row.module === 'STAFF_ACCESS')],
      ['Invitation Events', count((row) => row.module === 'STAFF_INVITATION')],
      ['Document Events', count((row) => row.module === 'STAFF_DOCUMENT')],
    ];
  if (module === 'notifications')
    return [total, ['Unread', count((row) => !row.readAt)], ['Read', count((row) => !!row.readAt)]];
  return [total];
}
export function catalogSummary(kind, rows) {
  const count = (status) => rows.filter((row) => row.status === status).length;
  if (kind === 'beds')
    return [
      ['Total Beds', rows.length],
      ...['AVAILABLE', 'OCCUPIED', 'CLEANING', 'MAINTENANCE'].map((status) => [
        status.replaceAll('_', ' '),
        count(status),
      ]),
    ];
  if (kind === 'ipd-packages')
    return [
      ['Total Packages', rows.length],
      ['Configured / Draft', count('DRAFT')],
      ['Pending Pricing', rows.filter((row) => row.pricingStatus === 'PRICING_REQUIRED').length],
      ['Active Definitions', count('ACTIVE')],
    ];
  if (['wards', 'rooms'].includes(kind))
    return [
      ['Total Records', rows.length],
      ['Operational', count('ACTIVE')],
      ['Inactive', count('INACTIVE')],
    ];
  return [
    ['Total Records', rows.length],
    ['Available', count('ACTIVE')],
    ['Unavailable', count('INACTIVE')],
    [
      'Recently Updated (7 days)',
      rows.filter((row) => Date.parse(row.updatedAt) >= Date.now() - 7 * 86400000).length,
    ],
  ];
}
