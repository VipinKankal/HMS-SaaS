// Recalculate linked UI information from the local records; never activate accounts.
export function linkedDemo(data) {
  const current = Date.now();
  for (const document of data.documents) {
    document.expired = !!document.expiresAt && Date.parse(document.expiresAt) < current;
    document.expiringSoon =
      !!document.expiresAt &&
      !document.expired &&
      Date.parse(document.expiresAt) <= current + 30 * 86400000;
  }
  for (const person of data.staff) {
    const pending = person.pendingDepartmentChange;
    if (pending && pending.effectiveDate <= new Date().toLocaleDateString('en-CA')) {
      person.departmentId = pending.departmentId;
      person.departmentNames = pending.department;
      person.workUnit = pending.workUnit;
      const history = person.departmentHistory?.findLast((entry) => entry.status === 'SCHEDULED');
      if (history) history.status = 'APPLIED';
      person.pendingDepartmentChange = null;
    }
    const checklist = data.checklists[person.id];
    if (!checklist) continue;
    for (const item of checklist.checkpoints) {
      if (item.key === 'IDENTITY')
        item.completed = !!person.firstName && !!person.lastName && !!person.email;
      if (item.key === 'INVITATION')
        item.completed = data.invitations.some(
          (row) => row.userId === person.id && row.status === 'ACCEPTED'
        );
      if (item.key === 'DOCUMENTS')
        item.completed = data.documents.some(
          (row) =>
            row.staffId === person.id &&
            row.verificationStatus === 'VERIFIED' &&
            !row.expired &&
            !row.replacedBy
        );
      if (item.key === 'SHIFT')
        item.completed = data.shifts.some(
          (row) => row.userId === person.id && row.status !== 'CANCELLED'
        );
    }
    checklist.completionPercent = checklist.checkpoints.length
      ? Math.round(
          (checklist.checkpoints.filter((item) => item.completed).length /
            checklist.checkpoints.length) *
            100
        )
      : 0;
    person.onboardingStatus =
      checklist.completionPercent === 100
        ? 'COMPLETED'
        : checklist.completionPercent > 0
          ? 'IN_PROGRESS'
          : 'PENDING';
  }
  return data;
}
