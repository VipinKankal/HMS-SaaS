const ownerPath = (path) => typeof path === 'string' && path.startsWith('/hospital-owner/');

const typeRoutes = {
  PLAN_RECOMMENDATION: '/hospital-owner/alerts',
  HANDOVER: '/hospital-owner/branches',
  SUBSCRIPTION_EXPIRY: '/hospital-owner/subscriptions',
  CRITICAL_OPERATIONAL_ALERT: '/hospital-owner/operations',
};

const targetFor = (notification, path) => {
  const type = notification.metadata?.type || notification.eventType || '';
  const section = type.includes('RECOMMENDATION') ? 'recommendation'
    : type.includes('SITE_VISIT') ? 'site-visit'
      : type.includes('INSPECTION') ? 'inspection'
        : type.includes('EMERGENCY') ? 'emergency-recovery'
          : type.includes('HANDOVER') ? 'handover' : type.includes('SUBSCRIPTION') ? 'subscription' : 'details';
  const params = new URLSearchParams({ notificationId: notification.id, section, sourceRecordId: notification.metadata?.requestId || notification.referenceId || notification.id });
  if (notification.branchId) params.set('branchId', notification.branchId);
  return `${path}?${params.toString()}`;
};

export function resolveOwnerNotificationRoute(notification, { organizationId, branchIds = [] } = {}) {
  if (!notification || notification.recipient && notification.recipient !== 'HOSPITAL_OWNER')
    return { valid: false, path: '/hospital-owner/alerts', reason: 'This notification is unavailable for the current Owner.' };
  if (organizationId && notification.organizationId && notification.organizationId !== organizationId)
    return { valid: false, path: '/hospital-owner/alerts', reason: 'This notification belongs to a different organization.' };
  if (notification.branchId && branchIds.length && !branchIds.includes(notification.branchId))
    return { valid: false, path: '/hospital-owner/alerts', reason: 'The related branch is no longer available.' };
  const path = ownerPath(notification.relatedPath) ? notification.relatedPath : typeRoutes[notification.metadata?.type || notification.eventType];
  return path
    ? { valid: true, path: targetFor(notification, path), reason: '' }
    : { valid: false, path: '/hospital-owner/alerts', reason: 'The related demo record is stale or no longer available.' };
}
