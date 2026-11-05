import { demoUuid } from 'src/utils/demo-uuid';

const key = 'hms-owner-notification-center-v4';
const empty = { version: 1, records: [] };
export const ownerNotificationTemplates = {
  NEW_BRANCH_REQUEST: { direction: 'OUTGOING', sourceRole: 'HOSPITAL_OWNER', recipientRole: 'SUPER_ADMIN', notificationType: 'ACTION_REQUIRED', severity: 'INFO', title: 'New Branch Request', message: 'A branch request is ready for review.', purpose: 'SUPER_ADMIN review is required.', action: 'Review branch request', next: 'Site visit decision', target: '/hospital-owner/create-branch', section: 'details' },
  SITE_VISIT_SCHEDULED: { direction: 'INCOMING', sourceRole: 'SUPER_ADMIN', recipientRole: 'HOSPITAL_OWNER', notificationType: 'INFORMATION', severity: 'INFO', title: 'Site Visit Scheduled', message: 'A site visit has been scheduled for this branch.', purpose: 'Keep the branch ready for inspection.', action: 'View site visit', next: 'Inspection report', target: '/hospital-owner/alerts', section: 'site-visit' },
  INSPECTION_REPORT_SUBMITTED: { direction: 'INCOMING', sourceRole: 'INSPECTION_WORKFLOW', recipientRole: 'HOSPITAL_OWNER', notificationType: 'INFORMATION', severity: 'INFO', title: 'Inspection Report Submitted', message: 'The inspection report is pending SUPER_ADMIN review.', purpose: 'Inspection progress update.', action: 'View inspection', next: 'Inspection review', target: '/hospital-owner/alerts', section: 'inspection' },
  PLAN_RECOMMENDATION_PUBLISHED: { direction: 'INCOMING', sourceRole: 'SUPER_ADMIN', recipientRole: 'HOSPITAL_OWNER', notificationType: 'DECISION_REQUIRED', severity: 'WARNING', title: 'Plan Recommendation Published', message: 'A plan recommendation is ready for your decision.', purpose: 'Owner confirmation is required.', action: 'Accept or Not Interested', next: 'SUPER_ADMIN authorization', target: '/hospital-owner/alerts', section: 'recommendation' },
  ADMIN_INVITATION_SENT: { direction: 'OUTGOING', sourceRole: 'HOSPITAL_OWNER', recipientRole: 'HOSPITAL_ADMIN', notificationType: 'ACTION_REQUIRED', severity: 'INFO', title: 'Admin Invitation Sent', message: 'Hospital Admin invitation prepared in demo.', purpose: 'Admin account setup.', action: 'Await invitation response', next: 'First authorized login', target: '/hospital-owner/admins', section: 'details' },
  NORMAL_HANDOVER: { direction: 'OUTGOING', sourceRole: 'HOSPITAL_OWNER', recipientRole: 'HOSPITAL_ADMIN', notificationType: 'ACTION_REQUIRED', severity: 'WARNING', title: 'Normal Handover Initiated', message: 'Admin handover is pending replacement login.', purpose: 'Track controlled access transfer.', action: 'View handover', next: 'Replacement first login', target: '/hospital-owner/branches', section: 'handover' },
  EMERGENCY_REPLACEMENT: { direction: 'OUTGOING', sourceRole: 'HOSPITAL_OWNER', recipientRole: 'SUPER_ADMIN', notificationType: 'CRITICAL', severity: 'ERROR', title: 'Emergency Replacement Initiated', message: 'Emergency Admin recovery is in progress.', purpose: 'Secure branch access recovery.', action: 'View recovery', next: 'Replacement invitation', target: '/hospital-owner/branches', section: 'emergency-recovery' },
  SUBSCRIPTION_EXPIRY: { direction: 'INCOMING', sourceRole: 'SUBSCRIPTION_SYSTEM', recipientRole: 'HOSPITAL_OWNER', notificationType: 'INFORMATION', severity: 'WARNING', title: 'Subscription Expiry Alert', message: 'This branch subscription is approaching expiry.', purpose: 'Read-only subscription visibility.', action: 'View subscription', next: 'SUPER_ADMIN renewal decision', target: '/hospital-owner/subscriptions', section: 'subscription' },
  PRICING_VERSION_EFFECTIVE: { direction: 'INCOMING', sourceRole: 'PRICING_SYSTEM', recipientRole: 'HOSPITAL_OWNER', notificationType: 'INFORMATION', severity: 'INFO', title: 'Pricing Version Effective', message: 'A pricing version is effective in demo.', purpose: 'Pricing history visibility.', action: 'View pricing history', next: 'No Owner action', target: '/hospital-owner/doctor-fees', section: 'details' },
  CRITICAL_OPERATIONAL_ALERT: { direction: 'INCOMING', sourceRole: 'CRITICAL_OPERATIONS', recipientRole: 'HOSPITAL_OWNER', notificationType: 'CRITICAL', severity: 'ERROR', title: 'Critical Operational Alert', message: 'A critical operational issue needs attention.', purpose: 'Operational awareness.', action: 'View monitoring', next: 'Authorized operational follow-up', target: '/hospital-owner/operations', section: 'details' },
};
const read = (storage = localStorage) => {
  try { const value = JSON.parse(storage.getItem(key) || 'null'); return Array.isArray(value?.records) ? value : empty; } catch { return empty; }
};
const write = (state, storage = localStorage) => storage.setItem(key, JSON.stringify(state));

export function addOwnerDemoNotification(values, storage = localStorage) {
  const direction = values.direction === 'OUTGOING' ? 'OUTGOING' : 'INCOMING';
  const notificationId = `OWNER-NOTIF-${demoUuid()}`;
  const record = {
    notificationId, id: notificationId, direction,
    actorRole: direction === 'INCOMING' ? values.sourceRole : 'HOSPITAL_OWNER', actorUserId: 'demo-owner',
    recipientRole: direction === 'OUTGOING' ? values.recipientRole : 'HOSPITAL_OWNER', recipientUserId: direction === 'OUTGOING' ? 'demo-recipient' : 'demo-owner',
    organizationId: values.organizationId || 'demo-aarogya-001', branchCode: values.branchCode || '', branchId: values.branchId || '',
    eventType: values.eventType || 'INFORMATION', sourceRecordId: values.sourceRecordId || '', notificationType: values.notificationType || 'INFORMATION',
    workflowStatus: values.workflowStatus || 'PENDING', inboxStatus: direction === 'INCOMING' ? 'UNREAD' : 'N/A', deliveryStatus: values.deliveryStatus || 'DEMO_ONLY',
    navigationTarget: values.navigationTarget || '/hospital-owner/alerts', relatedPath: values.navigationTarget || '/hospital-owner/alerts',
    title: values.title || values.eventType || 'Demo notification', body: values.message || 'Demo notification', purpose: values.purpose || '', permittedAction: values.action || '', nextStep: values.next || '', severity: values.severity || 'INFO', section: values.section || 'details', createdAt: values.createdAt || new Date().toISOString(), read: direction !== 'INCOMING', cleared: false,
  };
  const state = read(storage); write({ ...state, records: [record, ...state.records] }, storage); return record;
}
export function listOwnerDemoNotifications(storage = localStorage) { return read(storage).records; }
export function updateOwnerDemoNotification(id, action, storage = localStorage) { const state = read(storage); const records = state.records.map((record) => record.id !== id ? record : action === 'read' ? { ...record, read: true, inboxStatus: 'READ' } : action === 'clear' ? { ...record, cleared: true, inboxStatus: 'CLEARED' } : record); write({ ...state, records }, storage); return records; }
export function resetOwnerDemoNotifications(storage = localStorage) { storage.removeItem(key); }
