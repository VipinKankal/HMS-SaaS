export const subscriptionStatusLabels = {
  ACTIVE: 'Active',
  PENDING_ACTIVATION: 'Pending Activation',
  PENDING_SETUP: 'Pending Setup',
  EXPIRED: 'Expired',
  PENDING: 'Pending',
  TRIAL: 'Trial',
  PAUSED: 'Paused',
  CANCELLED: 'Cancelled',
};
export const subscriptionStatusColor = (status) =>
  ({
    ACTIVE: 'success',
    PENDING_ACTIVATION: 'warning',
    PENDING_SETUP: 'default',
    EXPIRED: 'error',
  })[status] || 'default';
const finite = (value) => typeof value === 'number' && Number.isFinite(value) && value >= 0;
export function visitUsage(record) {
  const used = finite(record.visitsUsed) ? record.visitsUsed : null;
  if (record.unlimited === true)
    return {
      used,
      limit: 'Unlimited',
      remaining: 'Unlimited',
      percentage: null,
      progress: 0,
      label: 'Unlimited',
    };
  if (!finite(record.visitLimit))
    return {
      used,
      limit: 'Not available',
      remaining: 'Not available',
      percentage: null,
      progress: 0,
      label: 'Usage unavailable',
    };
  const percentage =
    used !== null && record.visitLimit > 0 ? (used / record.visitLimit) * 100 : null;
  return {
    used,
    limit: record.visitLimit,
    remaining: used === null ? 'Not available' : Math.max(0, record.visitLimit - used),
    percentage,
    progress: percentage === null ? 0 : Math.min(100, percentage),
    label:
      record.visitLimit === 0
        ? 'No visits included'
        : percentage === null
          ? 'Usage unavailable'
          : `${Math.round(percentage * 10) / 10}% used`,
  };
}
export function expiryInfo(record, now = Date.now(), threshold = 30) {
  const expiry = Date.parse(record.expiresAt);
  if (!record.startsAt || !Number.isFinite(Date.parse(record.startsAt)) || !Number.isFinite(expiry))
    return { days: null, severity: 'Not Started', color: 'default', alert: false };
  const days = Math.ceil((expiry - now) / 86400000);
  const expired = record.status === 'EXPIRED' || expiry <= now;
  const soon = !expired && record.status === 'ACTIVE' && days <= threshold;
  return {
    days,
    severity: expired ? 'Expired' : soon ? 'Expiring Soon' : 'Normal',
    color: expired ? 'error' : soon ? 'warning' : 'success',
    alert: expired || soon,
  };
}
export function subscriptionMetrics(records, now, threshold) {
  return {
    total: records.length,
    active: records.filter((record) => record.status === 'ACTIVE').length,
    pendingActivation: records.filter((record) => record.status === 'PENDING_ACTIVATION').length,
    pendingSetup: records.filter((record) => record.status === 'PENDING_SETUP').length,
    expiringSoon: records.filter(
      (record) =>
        record.status === 'ACTIVE' &&
        expiryInfo(record, now, threshold).severity === 'Expiring Soon'
    ).length,
  };
}
export function filterSubscriptions(records, search, status) {
  return records.filter(
    (record) =>
      record.branchName.toLowerCase().includes(search.trim().toLowerCase()) &&
      (status === 'ALL' || record.status === status)
  );
}
export const displayDate = (value, fallback = 'Not Started') =>
  value && Number.isFinite(Date.parse(value))
    ? new Date(value).toLocaleDateString('en-IN', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
      })
    : fallback;
