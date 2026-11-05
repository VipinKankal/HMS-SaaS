import { requireAdmin } from './adminService.js';
import { demoUuid } from '../../../utils/demo-uuid.js';
import { demoBranch, demoSession } from '../demo-data/seedDemo.js';
import { readDemo, persistDemo } from '../mock-services/mockStorage.js';

function authorize(context, permission) {
  requireAdmin(context.session, context.branch);
  if (!context.session.permissions?.includes(permission))
    throw new Error('Demo permission denied.');
}
export function demoSnapshot(context, permission = 'USER_VIEW') {
  authorize(context, permission);
  return readDemo();
}
export function recordAuditExport(context, filters = {}) {
  authorize(context, 'STAFF_AUDIT_EXPORT');
  const data = readDemo();
  data.audit.unshift({
    id: demoUuid(), organizationId: data.organizationId, branchId: data.branchId,
    actor: `${demoSession.user.firstName} ${demoSession.user.lastName}`,
    action: 'STAFF_AUDIT_EXPORTED', entityId: null, oldValues: null,
    newValues: { format: 'CSV', filters }, reason: 'Authorized audit export.',
    timestamp: new Date().toISOString(), outcome: 'SUCCESS', relatedPath: '/hospital-admin/audit',
  });
  persistDemo(data);
}
export function appendDemoEvent(data, action, entityId, oldValues, newValues, reason, path) {
  const timestamp = new Date().toISOString();
  data.audit.unshift({
    id: demoUuid(),
    organizationId: data.organizationId,
    branchId: data.branchId,
    actor: demoSession.user.firstName + ' ' + demoSession.user.lastName,
    action,
    entityId,
    oldValues,
    newValues,
    reason,
    timestamp,
    outcome: 'SUCCESS',
    relatedPath: path,
  });
  data.notifications.unshift({
    id: demoUuid(),
    organizationId: data.organizationId,
    branchId: data.branchId,
    title: action.replaceAll('_', ' '),
    body: reason,
    eventType: action,
    priority: 'MEDIUM',
    createdAt: timestamp,
    readAt: null,
    relatedPath: path,
  });
}
export function changeDepartment(context, staffId, values) {
  authorize(context, 'USER_UPDATE');
  const data = readDemo();
  const person = data.staff.find((row) => row.id === staffId);
  const department = data.departments.find(
    (row) => row.id === values.departmentId && row.status === 'ACTIVE'
  );
  if (!person || !person.branchIds?.includes(demoBranch.id) || !department)
    throw new Error('Select staff and department in this branch.');
  if (
    !values.reason?.trim() ||
    !values.workUnit?.trim() ||
    !/^\d{4}-\d{2}-\d{2}$/.test(values.effectiveDate)
  )
    throw new Error('Work unit, valid effective date and reason are required.');
  const today = new Date().toLocaleDateString('en-CA');
  const validDate = new Date(values.effectiveDate + 'T12:00:00');
  if (
    !Number.isFinite(validDate.getTime()) ||
    validDate.toLocaleDateString('en-CA') !== values.effectiveDate ||
    values.effectiveDate < today
  )
    throw new Error('Choose today or a valid future effective date.');
  if (person.pendingDepartmentChange)
    throw new Error('A future department change is already pending.');
  if (person.departmentId === department.id && person.workUnit === values.workUnit)
    throw new Error('Choose a different department or work unit.');
  const previous = {
    departmentId: person.departmentId,
    department: person.departmentNames,
    workUnit: person.workUnit,
  };
  const next = {
    departmentId: department.id,
    department: department.name,
    workUnit: values.workUnit,
    effectiveDate: values.effectiveDate,
  };
  if (values.effectiveDate === today) {
    person.departmentId = department.id;
    person.departmentNames = department.name;
    person.workUnit = values.workUnit;
  } else person.pendingDepartmentChange = next;
  person.updatedAt = new Date().toISOString();
  person.departmentHistory = [
    ...(person.departmentHistory || []),
    {
      previous,
      next,
      reason: values.reason,
      status: values.effectiveDate === today ? 'APPLIED' : 'SCHEDULED',
      changedAt: person.updatedAt,
    },
  ];
  appendDemoEvent(
    data,
    'STAFF_DEPARTMENT_CHANGED',
    person.id,
    previous,
    next,
    values.reason,
    '/hospital-admin/staff/' + person.id
  );
  persistDemo(data);
  return person;
}
export function markActionReviewed(context, taskId) {
  authorize(context, 'USER_UPDATE');
  const data = readDemo();
  data.reviewedActions = { ...data.reviewedActions, [taskId]: new Date().toISOString() };
  appendDemoEvent(
    data,
    'ACTION_REVIEWED',
    taskId,
    null,
    { reviewed: true },
    'Reviewed; unresolved conditions remain pending.',
    '/hospital-admin/action-center'
  );
  persistDemo(data);
}
