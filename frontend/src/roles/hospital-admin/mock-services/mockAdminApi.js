import { staffName } from '../services/staffName.js';
import { demoUuid } from '../../../utils/demo-uuid.js';
import { readDemo, persistDemo } from './mockStorage.js';
import { demoRoles, demoBranch, demoSession, demoOrganization } from '../demo-data/seedDemo.js';

const collections = {
  '/api/v1/lab-test-masters': 'laboratory',
  '/api/v1/radiology/procedures': 'radiology',
  '/api/v1/wards': 'wards',
  '/api/v1/rooms': 'rooms',
  '/api/v1/beds': 'beds',
  '/api/v1/hospital-admin/ipd-packages': 'ipd-packages',
};
const now = () => new Date().toISOString();
const id = () => demoUuid();
function required(record, message = 'Demo record not found.') {
  if (!record) throw new Error(message);
  return record;
}
function scoped(row) {
  if (
    (row.organizationId && row.organizationId !== demoOrganization.id) ||
    (row.branchId && row.branchId !== demoBranch.id)
  )
    throw new Error('Demo branch access denied.');
  return row;
}
function page(rows, params) {
  const index = Math.max(0, Number(params.page) || 0),
    size = Math.min(100, Math.max(1, Number(params.size) || 20));
  return {
    content: rows.slice(index * size, (index + 1) * size),
    page: index,
    size,
    totalElements: rows.length,
    totalPages: Math.ceil(rows.length / size),
  };
}
function event(data, action, module, entityId, relatedPath, oldValues, newValues) {
  data.audit.unshift({
    id: id(),
    organizationId: demoOrganization.id,
    branchId: demoBranch.id,
    userId: demoSession.user.id,
    actor: 'Priya Deshmukh',
    action,
    module,
    entityId,
    relatedPath,
    entityType: module,
    timestamp: now(),
    outcome: 'SUCCESS',
    oldValues: oldValues ?? null,
    newValues: newValues ?? null,
  });
  data.notifications.unshift({
    id: id(),
    organizationId: demoOrganization.id,
    branchId: demoBranch.id,
    title: action.replaceAll('_', ' '),
    body: 'A local demo change was saved. No backend action was performed.',
    eventType: action,
    status: 'DELIVERED',
    readAt: null,
    createdAt: now(),
    relatedPath,
  });
}
function summary(data, staffId) {
  const staff = required(data.staff.find((row) => row.id === staffId) || data.admin);
  const checklist = data.checklists[staff.id];
  const documents = data.documents.filter((row) => row.staffId === staff.id);
  return {
    ...staff,
    roles: (staff.roleCodes || []).map((code) => ({
      code,
      name: demoRoles.find((row) => row.code === code)?.name || code,
    })),
    branches: [{ branchId: demoBranch.id, code: demoBranch.code, name: demoBranch.name }],
    departments: data.departments
      .filter((row) => row.id === staff.departmentId)
      .map((row) => ({ departmentId: row.id, name: row.name, code: row.code })),
    personalInformation: {
      gender: data.professional[staffId]?.gender,
      dateOfBirth: data.professional[staffId]?.dateOfBirth,
      emergencyContact: staff.emergencyContact,
      joiningDate: staff.joiningDate,
      workUnit: staff.workUnit,
      reportingManager: staff.reportingManager,
      notes: staff.notes,
    },
    onboarding: checklist ?? { completionPercent: 100, checkpoints: [] },
    documents: {
      total: documents.length,
      verified: documents.filter((row) => row.verificationStatus === 'VERIFIED').length,
      pendingVerification: documents.filter((row) => row.verificationStatus === 'UNVERIFIED')
        .length,
      expired: documents.filter((row) => row.expired).length,
    },
  };
}
function findStaff(data, staffId) {
  return required(
    data.staff.find((row) => row.id === staffId) || (data.admin.id === staffId ? data.admin : null),
    'Staff not found in this demo branch.'
  );
}
function definitionTimes(definition, date) {
  const endDate = new Date(`${date}T12:00:00`);
  if (definition.crossesMidnight) endDate.setDate(endDate.getDate() + 1);
  return {
    startAt: `${date}T${definition.startTime}:00+05:30`,
    endAt: `${endDate.toLocaleDateString('en-CA')}T${definition.endTime}:00+05:30`,
  };
}
function dashboard(data) {
  const staff = data.staff;
  const assigned = new Set(
    data.shifts.filter((row) => row.status !== 'CANCELLED').map((row) => row.userId)
  );
  return {
    organizationId: demoOrganization.id,
    branchIds: [demoBranch.id],
    totalStaff: staff.length,
    activeStaff: staff.filter((row) => row.employmentStatus === 'ACTIVE').length,
    activeLoginAccounts: staff.filter((row) => row.accountStatus === 'ACTIVE').length,
    pendingInvitations: data.invitations.filter((row) => ['SENT', 'PENDING'].includes(row.status))
      .length,
    acceptedInvitations: data.invitations.filter((row) => row.status === 'ACCEPTED').length,
    cancelledInvitations: data.invitations.filter((row) => row.status === 'REVOKED').length,
    expiredInvitations: data.invitations.filter((row) => row.status === 'EXPIRED').length,
    failedInvitations: data.invitations.filter((row) => row.status === 'FAILED').length,
    pendingDocumentVerifications: data.documents.filter(
      (row) => row.verificationStatus === 'UNVERIFIED'
    ).length,
    incompleteOnboarding: Object.values(data.checklists).filter(
      (row) => row.completionPercent < 100
    ).length,
    expiringDocuments: data.documents.filter((row) => row.expiringSoon && !row.expired).length,
    staffWithoutShifts: staff.filter((row) => !assigned.has(row.id)).length,
    recentAccessChanges: data.audit.filter((row) => row.module === 'STAFF_ACCESS').length,
    roleDistribution: demoRoles.map((role) => ({
      roleCode: role.code,
      count: staff.filter((row) => row.roleCodes.includes(role.code)).length,
    })),
    shiftDistribution: data.definitions.map((shift) => ({
      shiftCode: shift.code,
      shiftName: shift.name,
      count: data.shifts.filter(
        (row) => row.shiftDefinitionId === shift.id && row.status !== 'CANCELLED'
      ).length,
    })),
    recentActivity: data.audit.slice(0, 8),
    onboardingProgress: staff.map((row) => ({
      staffId: row.id,
      staffName: staffName(row),
      role: row.roleCodes[0],
      completionPercent: data.checklists[row.id]?.completionPercent ?? 0,
      status: row.onboardingStatus,
    })),
    documentAlerts: data.documents
      .filter((row) => row.expiringSoon || row.expired)
      .map((row) => ({ ...row, contentBase64: undefined })),
    dutyOverview: data.shifts.filter((row) => row.status !== 'CANCELLED'),
  };
}
export function createDemoApi(storage) {
  async function request({ method = 'get', url, data: payload = {}, params = {} }) {
    const methodName = method.toLowerCase();
    if (!url?.startsWith('/api/v1/')) throw new Error('Only local demo operations are supported.');
    const data = readDemo(storage);
    const mutating = methodName !== 'get';
    let result;
    const parts = url.split('/').filter(Boolean);
    const staffBase = '/api/v1/staff';
    if (url === `${staffBase}/dashboard` && methodName === 'get') result = dashboard(data);
    else if (url === `${staffBase}/directory` && methodName === 'get') {
      let rows = data.staff.filter(
        (row) =>
          (!params.branchId || row.branchIds.includes(params.branchId)) &&
          (!params.roleCode || row.roleCodes.includes(params.roleCode)) &&
          (!params.accountStatus || row.accountStatus === params.accountStatus) &&
          (!params.query ||
            `${staffName(row)} ${row.email} ${row.employeeCode}`
              .toLowerCase()
              .includes(params.query.toLowerCase()))
      );
      rows = rows.map((row) => ({
        ...row,
        invitationId: data.invitations.find((invitation) => invitation.userId === row.id)?.id,
      }));
      result = page(rows, params);
    } else if (url === `${staffBase}/roles/options` && methodName === 'get') result = demoRoles;
    else if (url === `${staffBase}/onboarding` && methodName === 'post') {
      const previous = data.requests[payload.requestKey];
      if (previous) {
        if (previous.fingerprint !== JSON.stringify(payload))
          throw new Error('This demo request has changed. Reload the form.');
        return { data: { success: true, data: previous.result } };
      }
      if (!demoRoles.some((row) => row.code === payload.roleCode))
        throw new Error('Select an approved staff role.');
      if (payload.branchId !== demoBranch.id) throw new Error('Demo branch access denied.');
      if (data.staff.some((row) => row.email.toLowerCase() === payload.email?.toLowerCase()))
        throw new Error('A demo staff account with this email already exists.');
      const staffId = id(),
        invitationId = id();
      const department = data.departments.find((row) => row.id === payload.departmentId);
      if (payload.departmentId && !department)
        throw new Error('Department is outside the demo branch.');
      const staff = {
        id: staffId,
        organizationId: demoOrganization.id,
        branchId: demoBranch.id,
        employeeCode: `EMP-${String(data.staff.length + 1).padStart(4, '0')}`,
        firstName: payload.firstName,
        middleName: payload.middleName,
        lastName: payload.lastName,
        email: payload.email,
        phone: payload.phone,
        roleCodes: [payload.roleCode],
        branchIds: [demoBranch.id],
        departmentId: payload.departmentId,
        departmentNames: department?.name || '',
        employmentStatus: 'ACTIVE',
        accountStatus: 'PENDING_ACTIVATION',
        invitationStatus: 'SENT',
        onboardingStatus: 'IN_PROGRESS',
        credentialStatus: 'PENDING',
        joiningDate: payload.professionalDetails?.joiningDate,
        workUnit: payload.demoDetails?.workUnit || '',
        emergencyContact: payload.demoDetails?.emergencyContact || '',
        reportingManager: payload.demoDetails?.reportingManager || '',
        notes: payload.demoDetails?.notes || '',
        photo: payload.demoDetails?.photo || null,
        createdAt: now(),
        updatedAt: now(),
        lastLoginAt: null,
      };
      data.staff.push(staff);
      data.professional[staffId] = {
        ...payload.professionalDetails,
        licenseExpiry: payload.demoDetails?.licenseExpiry || null,
        deskAssignmentDate: payload.demoDetails?.deskDate || null,
        appointmentDeskAssignment: payload.demoDetails?.appointmentDeskAssignment || null,
        billingAssignment: payload.demoDetails?.billingAssignment || null,
      };
      data.invitations.push({
        id: invitationId,
        organizationId: demoOrganization.id,
        branchId: demoBranch.id,
        userId: staffId,
        staffName: staffName(staff),
        email: staff.email,
        roleCode: payload.roleCode,
        status: 'SENT',
        resendCount: 0,
        lastSentAt: now(),
        expiresAt: new Date(Date.now() + 7 * 86400000).toISOString(),
        createdAt: now(),
        updatedAt: now(),
      });
      data.checklists[staffId] = {
        staffId,
        organizationId: demoOrganization.id,
        branchId: demoBranch.id,
        completionPercent: 20,
        checkpoints: [
          { key: 'IDENTITY', label: 'Identity Information', completed: true, derived: true },
          { key: 'INVITATION', label: 'Invitation Accepted', completed: false, derived: true },
          { key: 'DOCUMENTS', label: 'Required Documents', completed: false, derived: true },
          { key: 'SHIFT', label: 'Duty Assignment', completed: false, derived: true },
          { key: 'ORIENTATION', label: 'Staff Orientation', completed: false, derived: false },
        ],
        updatedAt: now(),
      };
      if (payload.shiftDefinitionId)
        assignShift(data, {
          userId: staffId,
          shiftDefinitionId: payload.shiftDefinitionId,
          shiftDate:
            payload.professionalDetails?.joiningDate || new Date().toLocaleDateString('en-CA'),
          notes: 'Preferred shift from demo onboarding',
        });
      if (payload.demoDetails?.certificate) {
        const certificate = payload.demoDetails.certificate;
        data.documents.push({
          metadataId: id(),
          documentId: id(),
          staffId,
          organizationId: demoOrganization.id,
          branchId: demoBranch.id,
          category: 'PROFESSIONAL_CERTIFICATE',
          title: 'Professional Certificate',
          ...certificate,
          verificationStatus: 'UNVERIFIED',
          expiresAt: payload.demoDetails.licenseExpiry
            ? new Date(`${payload.demoDetails.licenseExpiry}T23:59:59`).toISOString()
            : null,
          createdAt: now(),
          updatedAt: now(),
        });
      }
      result = {
        staffId,
        organizationId: demoOrganization.id,
        branchId: demoBranch.id,
        email: staff.email,
        roleCode: payload.roleCode,
        accountStatus: staff.accountStatus,
        invitationId,
        invitationStatus: 'SENT',
      };
      data.requests[payload.requestKey] = { fingerprint: JSON.stringify(payload), result };
      event(data, 'STAFF_INVITED', 'STAFF', staffId, `/hospital-admin/staff/${staffId}`);
    } else if (url === `${staffBase}/invitations` && methodName === 'get')
      result = page(
        data.invitations.filter((row) => !params.status || row.status === params.status),
        params
      );
    else if (url.startsWith(`${staffBase}/invitations/`)) {
      const invitation = required(data.invitations.find((row) => row.id === parts[4]));
      scoped(invitation);
      if (methodName === 'get') result = invitation;
      else {
        if (!['SENT', 'PENDING', 'EXPIRED', 'FAILED'].includes(invitation.status))
          throw new Error('This invitation cannot be changed in its current state.');
        if (parts[5] === 'resend') {
          if (
            invitation.resendCount >= 10 ||
            Date.now() - Date.parse(invitation.lastSentAt) < 30000
          )
            throw new Error('Please wait before resending this demo invitation.');
          invitation.resendCount += 1;
          invitation.status = 'SENT';
          invitation.lastSentAt = now();
          invitation.expiresAt = new Date(Date.now() + 7 * 86400000).toISOString();
        } else if (parts[5] === 'revoke') {
          if (!['PENDING', 'SENT'].includes(invitation.status))
            throw new Error('Only pending invitations can be cancelled.');
          invitation.status = 'REVOKED';
          invitation.revokedAt = now();
        } else throw new Error('Unsupported demo invitation action.');
        invitation.updatedAt = now();
        findStaff(data, invitation.userId).invitationStatus = invitation.status;
        event(
          data,
          `INVITATION_${invitation.status}`,
          'STAFF_INVITATION',
          invitation.userId,
          `/hospital-admin/invitations/${invitation.id}`
        );
        result = invitation;
      }
    } else if (url === `${staffBase}/shifts/definitions`) {
      if (methodName === 'get') result = data.definitions;
      else {
        if (data.definitions.some((row) => row.code === payload.code))
          throw new Error('Shift code already exists.');
        const shift = {
          id: id(),
          ...payload,
          branchId: demoBranch.id,
          status: 'ACTIVE',
          createdAt: now(),
          updatedAt: now(),
        };
        data.definitions.push(shift);
        event(data, 'SHIFT_DEFINITION_CREATED', 'STAFF_SHIFT', shift.id, '/hospital-admin/shifts');
        result = shift;
      }
    } else if (url === `${staffBase}/shifts/week-schedule` && methodName === 'get') {
      const start = params.weekStart;
      if (!start || !Number.isFinite(Date.parse(start)))
        throw new Error('Select a valid week start.');
      const end = new Date(`${start}T12:00:00`);
      end.setDate(end.getDate() + 6);
      result = {
        branchId: demoBranch.id,
        weekStart: start,
        weekEnd: end.toLocaleDateString('en-CA'),
        shifts: data.shifts.filter(
          (row) => row.shiftDate >= start && row.shiftDate <= end.toLocaleDateString('en-CA')
        ),
      };
    } else if (url.startsWith(`${staffBase}/shifts/assignments`)) {
      if (parts[6] === 'cancel') {
        const shift = required(data.shifts.find((row) => row.id === parts[5]));
        shift.status = 'CANCELLED';
        shift.updatedAt = now();
        result = shift;
      } else result = assignShift(data, payload, parts[5]);
      event(
        data,
        'STAFF_SHIFT_UPDATED',
        'STAFF_SHIFT',
        result.userId,
        `/hospital-admin/shifts/${result.id}?weekStart=${result.shiftDate}`
      );
    } else if (url === `${staffBase}/documents`) {
      if (methodName === 'get')
        result = data.documents
          .filter((row) => row.staffId === params.staffId)
          .map(({ contentBase64, ...row }) => row);
      else {
        findStaff(data, payload.staffId);
        if (!['application/pdf', 'image/png', 'image/jpeg'].includes(payload.mimeType))
          throw new Error('Choose a PDF, PNG or JPEG.');
        const row = {
          metadataId: id(),
          documentId: id(),
          ...payload,
          organizationId: demoOrganization.id,
          branchId: demoBranch.id,
          verificationStatus: 'UNVERIFIED',
          fileSize: Math.floor((payload.contentBase64.length * 3) / 4),
          createdAt: now(),
          updatedAt: now(),
          issueDate: payload.issueDate || null,
          expiresAt: payload.expiresAt || null,
        };
        if (row.fileSize > 5 * 1024 * 1024) throw new Error('Maximum demo file size is 5 MB.');
        if (payload.replacesMetadataId) {
          const original = required(
            data.documents.find(
              (entry) =>
                entry.metadataId === payload.replacesMetadataId && entry.staffId === payload.staffId
            ),
            'Original demo document not found for this staff member.'
          );
          original.replacedBy = row.metadataId;
          original.replacedAt = now();
        }
        data.documents.push(row);
        event(
          data,
          'STAFF_DOCUMENT_UPLOADED',
          'STAFF_DOCUMENT',
          row.staffId,
          `/hospital-admin/documents/${row.metadataId}`
        );
        result = { ...row, contentBase64: undefined };
      }
    } else if (url.startsWith(`${staffBase}/documents/`)) {
      const document = required(data.documents.find((row) => row.metadataId === parts[4]));
      if (parts[5] !== 'verify') throw new Error('Unsupported demo document action.');
      document.verificationStatus = payload.verificationStatus;
      document.remarks = payload.remarks || '';
      document.expiresAt = payload.expiresAt;
      document.expired = !!payload.expiresAt && Date.parse(payload.expiresAt) < Date.now();
      document.expiringSoon =
        !!payload.expiresAt &&
        !document.expired &&
        Date.parse(payload.expiresAt) < Date.now() + 30 * 86400000;
      document.updatedAt = now();
      event(
        data,
        'STAFF_DOCUMENT_REVIEWED',
        'STAFF_DOCUMENT',
        document.staffId,
        `/hospital-admin/documents/${document.metadataId}`
      );
      result = { ...document, contentBase64: undefined };
    } else if (url === `${staffBase}/audit` || url === '/api/v1/audit-logs') {
      result = page(
        data.audit.filter(
          (row) =>
            (!params.from || row.timestamp.slice(0, 10) >= params.from) &&
            (!params.to || row.timestamp.slice(0, 10) <= params.to)
        ),
        params
      );
    } else if (url.startsWith(`${staffBase}/`)) {
      const staffId = parts[3],
        staff = findStaff(data, staffId);
      if (parts[4] === 'profile') {
        if (methodName === 'get') result = summary(data, staffId);
        else {
          if (
            payload.email &&
            data.staff.some((row) => row.id !== staffId && row.email === payload.email)
          )
            throw new Error('This email is already used.');
          const before = {
            firstName: staff.firstName,
            lastName: staff.lastName,
            email: staff.email,
          };
          Object.assign(staff, payload, { updatedAt: now() });
          const department = data.departments.find((row) => row.id === payload.departmentId);
          if (department) staff.departmentNames = department.name;
          event(
            data,
            'STAFF_PROFILE_UPDATED',
            'STAFF',
            staffId,
            `/hospital-admin/staff/${staffId}`,
            before,
            { firstName: staff.firstName, lastName: staff.lastName, email: staff.email }
          );
          result = summary(data, staffId);
        }
      } else if (parts[4] === 'professional-details')
        result = data.professional[staffId] || {
          designation: 'Hospital Administrator',
          qualification: 'MBA Hospital Management',
        };
      else if (parts[4] === 'checklist') {
        const checklist = required(
          data.checklists[staffId] ||
            (staffId === demoSession.user.id
              ? { staffId, completionPercent: 100, checkpoints: [], updatedAt: staff.updatedAt }
              : null),
          'Demo checklist not found.'
        );
        if (methodName !== 'get') {
          const checkpoint = required(
            checklist.checkpoints.find((row) => row.key === payload.task)
          );
          if (checkpoint.derived)
            throw new Error('This checkpoint is derived from linked demo records.');
          checkpoint.completed = payload.completed;
          checkpoint.completedAt = payload.completed
            ? payload.completedAt
              ? new Date(`${payload.completedAt}T12:00:00`).toISOString()
              : now()
            : null;
          checkpoint.remarks = payload.remarks || '';
          checklist.completionPercent = Math.round(
            (checklist.checkpoints.filter((row) => row.completed).length /
              checklist.checkpoints.length) *
              100
          );
          checklist.updatedAt = now();
          staff.onboardingStatus =
            checklist.completionPercent === 100 ? 'COMPLETED' : 'IN_PROGRESS';
          event(
            data,
            'ONBOARDING_CHECKLIST_UPDATED',
            'STAFF_CHECKLIST',
            staffId,
            `/hospital-admin/checklists/${staffId}`
          );
        }
        result = checklist;
      } else if (parts[4] === 'access') {
        if (methodName !== 'get') {
          if (staff.id === demoSession.user.id)
            throw new Error('The demo administrator cannot change their own login access.');
          if (
            payload.status === 'ACTIVE' &&
            (!['SUSPENDED', 'DISABLED'].includes(staff.accountStatus) ||
              staff.invitationStatus !== 'ACCEPTED')
          )
            throw new Error('Only an accepted, suspended or disabled account can be enabled.');
          if (!['ACTIVE', 'SUSPENDED', 'DISABLED'].includes(payload.status))
            throw new Error('Invalid demo access action.');
          const previous = staff.accountStatus;
          staff.accountStatus = payload.status;
          staff.updatedAt = now();
          event(
            data,
            'STAFF_ACCOUNT_STATUS_CHANGED',
            'STAFF_ACCESS',
            staffId,
            `/hospital-admin/access/${staffId}`,
            { accountStatus: previous },
            { accountStatus: staff.accountStatus, reason: payload.reason }
          );
        }
        result = {
          staffId,
          employmentStatus: staff.employmentStatus,
          accountStatus: staff.accountStatus,
          locked: false,
          activeSessions: staff.accountStatus === 'ACTIVE' ? 1 : 0,
          mfaEnabled: false,
          lastLoginAt: staff.lastLoginAt,
          updatedAt: staff.updatedAt,
        };
      } else if (parts[4] === 'role') {
        if (!demoRoles.some((row) => row.code === payload.roleCode))
          throw new Error('Unsupported staff role.');
        if (staffId === demoSession.user.id)
          throw new Error('Administrator role cannot be changed in the staff demo.');
        const before = staff.roleCodes;
        staff.roleCodes = [payload.roleCode];
        staff.updatedAt = now();
        event(
          data,
          'STAFF_ROLE_CHANGED',
          'STAFF',
          staffId,
          `/hospital-admin/staff/${staffId}`,
          { roles: before },
          { roles: staff.roleCodes }
        );
        result = demoRoles;
      } else throw new Error('Unsupported local staff action.');
    } else if (url === '/api/v1/departments') result = page(data.departments, params);
    else if (url === '/api/v1/laboratory/catalog/options')
      result = { categories: data.categories, sampleTypes: data.sampleTypes, billingUnits: [] };
    else if (url === '/api/v1/radiology/modalities') result = data.modalities;
    else if (url === '/api/v1/beds/options')
      result = {
        bedTypes: ['STANDARD', 'ICU', 'HDU', 'PEDIATRIC', 'ISOLATION', 'ELECTRIC'].map((code) => ({
          code,
          label: code,
        })),
        initialStatuses: ['AVAILABLE', 'MAINTENANCE'].map((code) => ({ code, label: code })),
        equipment: [
          'OXYGEN',
          'PATIENT_MONITOR',
          'VENTILATOR',
          'ELECTRIC_BED',
          'ISOLATION_SUPPORT',
        ].map((code) => ({ code, label: code })),
      };
    else if (url.startsWith('/api/v1/notifications')) {
      const notificationId = parts[3],
        action = parts[4];
      if (notificationId === 'unread-count')
        result = {
          count: data.notifications.filter((row) => !row.readAt && !row.clearedAt).length,
        };
      else if (methodName === 'get')
        result = notificationId
          ? required(data.notifications.find((row) => row.id === notificationId))
          : page(
              data.notifications.filter((row) => !row.clearedAt),
              params
            );
      else if (notificationId === 'read-all') {
        data.notifications.forEach((row) => {
          row.readAt = now();
        });
        result = null;
      } else if (notificationId === 'clear-all') {
        data.notifications.forEach((row) => {
          row.clearedAt = now();
        });
        result = null;
      } else {
        const row = required(data.notifications.find((entry) => entry.id === notificationId));
        if (action === 'read') row.readAt = now();
        else if (action === 'unread') row.readAt = null;
        else if (action === 'clear') row.clearedAt = now();
        else throw new Error('Unsupported demo notification action.');
        result = row;
      }
    } else if (url === '/api/v1/auth/change-password') {
      if (!payload.currentPassword || payload.newPassword?.length < 8)
        throw new Error('Complete the demo password fields.');
      event(
        data,
        'DEMO_PASSWORD_SIMULATION',
        'SECURITY',
        demoSession.user.id,
        '/hospital-admin/profile'
      );
      result = { simulated: true };
    } else if (url.startsWith('/api/v1/documents/') && url.endsWith('/download')) {
      const document = required(data.documents.find((row) => row.documentId === parts[3]));
      result = {
        documentId: document.documentId,
        fileName: document.fileName,
        mimeType: document.mimeType,
        contentBase64: document.contentBase64,
      };
    } else {
      const base = Object.keys(collections).find((key) => url === key || url.startsWith(`${key}/`));
      if (!base) throw new Error('This operation is not available in the local demo.');
      result = catalogOperation(
        data,
        collections[base],
        url.slice(base.length).split('/').filter(Boolean),
        methodName,
        payload,
        params
      );
    }
    if (mutating) persistDemo(data, storage);
    return { data: { success: true, data: structuredClone(result) } };
  }
  return {
    defaults: { baseURL: '' },
    request,
    get: (url, config = {}) => request({ url, method: 'get', ...config }),
    post: (url, data, config = {}) => request({ url, method: 'post', data, ...config }),
  };
}
function assignShift(data, payload, existingId) {
  const person = findStaff(
    data,
    payload.userId || required(data.shifts.find((row) => row.id === existingId)).userId
  );
  const definition = required(
    data.definitions.find((row) => row.id === payload.shiftDefinitionId && row.status === 'ACTIVE')
  );
  if (!/^\d{4}-\d{2}-\d{2}$/.test(payload.shiftDate || ''))
    throw new Error('Choose a valid duty date.');
  const times = definitionTimes(definition, payload.shiftDate);
  if (
    data.shifts.some(
      (row) =>
        row.id !== existingId &&
        row.userId === person.id &&
        row.status !== 'CANCELLED' &&
        Date.parse(row.startAt) < Date.parse(times.endAt) &&
        Date.parse(row.endAt) > Date.parse(times.startAt)
    )
  )
    throw new Error('This staff member already has an overlapping demo shift.');
  const value = {
    id: existingId || id(),
    organizationId: demoOrganization.id,
    branchId: demoBranch.id,
    userId: person.id,
    staffName: staffName(person),
    roleCodes: person.roleCodes,
    departmentNames: person.departmentNames,
    workUnit: person.workUnit,
    shiftDefinitionId: definition.id,
    shiftName: definition.name,
    shiftCode: definition.code,
    shiftDate: payload.shiftDate,
    ...times,
    status: 'ASSIGNED',
    notes: payload.notes || '',
    createdAt: now(),
    updatedAt: now(),
  };
  if (existingId) data.shifts[data.shifts.findIndex((row) => row.id === existingId)] = value;
  else data.shifts.push(value);
  const check = data.checklists[person.id]?.checkpoints.find((row) => row.key === 'SHIFT');
  if (check) check.completed = true;
  return value;
}
function catalogOperation(data, kind, parts, method, payload, params) {
  const rows = data.catalogs[kind];
  const record = parts[0] ? required(rows.find((row) => row.id === parts[0])) : null;
  if (record) scoped(record);
  if (method === 'get') {
    const decorate = (row) => ({
      ...row,
      branchName: demoBranch.name,
      categoryName: data.categories.find((entry) => entry.id === row.categoryId)?.name,
      sampleTypeName: data.sampleTypes.find((entry) => entry.id === row.sampleTypeId)?.name,
      modalityName: data.modalities.find((entry) => entry.id === row.modalityId)?.name,
      wardName: data.catalogs.wards.find((entry) => entry.id === row.wardId)?.name,
      roomName: data.catalogs.rooms.find((entry) => entry.id === row.roomId)?.roomNumber,
      bedCount: data.catalogs.beds.filter((bed) => bed.roomId === row.id && bed.active).length,
      hasOperationalBeds: data.catalogs.beds.some(
        (bed) =>
          ['OCCUPIED', 'RESERVED', 'CLEANING'].includes(bed.status) &&
          (kind === 'wards' ? bed.wardId === row.id : bed.roomId === row.id)
      ),
    });
    if (parts[1] === 'versions') return data.packageVersions[record.id] || [];
    return (
      (record ? decorate(record) : null) ||
      page(
        rows
          .map(decorate)
          .filter(
            (row) =>
              (!params.wardId || row.wardId === params.wardId) &&
              (!params.roomId || row.roomId === params.roomId)
          ),
        params
      )
    );
  }
  if ('price' in payload) throw new Error('Owner pricing is outside the Hospital Admin demo.');
  if (parts[1] === 'status') {
    const status = payload.status || params.status;
    if (!['ACTIVE', 'INACTIVE'].includes(status)) throw new Error('Invalid catalog availability.');
    if (kind === 'ipd-packages' && status === 'ACTIVE')
      throw new Error('Package activation is not simulated from this catalog.');
    const previous = record.status;
    record.status = status;
    record.updatedAt = now();
    event(
      data,
      'CATALOG_AVAILABILITY_CHANGED',
      'CATALOG',
      record.id,
      `/hospital-admin/catalogs/${kind}/${record.id}`,
      { status: previous },
      { status }
    );
    return record;
  }
  if (record && payload.expectedUpdatedAt && payload.expectedUpdatedAt !== record.updatedAt)
    throw new Error('This catalog record changed. Refresh before editing.');
  if (
    rows.some(
      (row) =>
        row.id !== record?.id &&
        ((payload.code && row.code === payload.code) ||
          (payload.roomNumber &&
            row.roomNumber === payload.roomNumber &&
            row.wardId === payload.wardId) ||
          (payload.bedNumber &&
            row.bedNumber === payload.bedNumber &&
            row.roomId === payload.roomId))
    )
  )
    throw new Error('A demo record with this code or number already exists.');
  if (kind === 'rooms') {
    required(
      data.catalogs.wards.find((row) => row.id === payload.wardId && row.status === 'ACTIVE'),
      'Select an active parent ward.'
    );
    if (payload.capacity == null) payload.capacity = record?.capacity ?? 4;
    if (!Number.isInteger(payload.capacity) || payload.capacity < 1)
      throw new Error('Room capacity is required.');
  }
  if (kind === 'beds') {
    const room = required(
      data.catalogs.rooms.find((row) => row.id === payload.roomId && row.status === 'ACTIVE'),
      'Select an active parent room.'
    );
    if (
      !record &&
      rows.filter((row) => row.roomId === room.id && row.active).length >= room.capacity
    )
      throw new Error('The selected demo room has reached capacity.');
    payload.wardId = room.wardId;
    if (record && record.status !== payload.status)
      throw new Error('Catalog editing cannot change clinical occupancy.');
  }
  if (record && payload.status === 'INACTIVE' && ['wards', 'rooms'].includes(kind)) {
    const occupied = data.catalogs.beds.some(
      (bed) =>
        ['OCCUPIED', 'RESERVED', 'CLEANING'].includes(bed.status) &&
        (kind === 'wards' ? bed.wardId === record.id : bed.roomId === record.id)
    );
    if (occupied) throw new Error('This hierarchy contains occupied, reserved or cleaning beds.');
  }
  if (kind === 'ipd-packages') {
    if (!payload.includedServices?.length) throw new Error('Select at least one included service.');
    payload.includedServices = payload.includedServices.map((item) => {
      const service = required(
        data.catalogs[item.serviceType === 'LAB' ? 'laboratory' : 'radiology'].find(
          (row) => row.id === item.serviceId
        ),
        'Included service is not in the demo catalog.'
      );
      return { ...item, serviceName: service.name, active: service.status === 'ACTIVE' };
    });
    if (payload.status === 'ACTIVE' && !record)
      throw new Error('Creating a definition cannot activate a package.');
  }
  const next = {
    ...record,
    ...payload,
    id: record?.id || id(),
    organizationId: demoOrganization.id,
    branchId: demoBranch.id,
    createdAt: record?.createdAt || now(),
    updatedAt: now(),
  };
  delete next.expectedUpdatedAt;
  if (kind === 'ipd-packages') {
    next.currentVersion = (record?.currentVersion || 0) + 1;
    next.pricingStatus = 'PRICING_REQUIRED';
    next.departmentName = data.departments.find((row) => row.id === next.departmentId)?.name;
    data.packageVersions[next.id] ??= [];
    data.packageVersions[next.id].push(structuredClone(next));
  } else if (['laboratory', 'radiology'].includes(kind)) next.pricingStatus = 'PRICING_REQUIRED';
  if (record) rows[rows.findIndex((row) => row.id === record.id)] = next;
  else rows.push(next);
  event(
    data,
    record ? 'CATALOG_METADATA_UPDATED' : 'CATALOG_CREATED',
    'CATALOG',
    next.id,
    `/hospital-admin/catalogs/${kind}/${next.id}`
  );
  return next;
}
