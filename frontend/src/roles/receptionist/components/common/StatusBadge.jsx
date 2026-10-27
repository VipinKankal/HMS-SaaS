import Badge from '../ui/Badge.jsx'

function getVariant(status = '') {
  const value = String(status).toLowerCase()
  if (value.includes('cancel') || value.includes('reject') || value.includes('overdue')) return 'danger'
  if (value.includes('active') || value.includes('complete') || value === 'paid') return 'success'
  if (value.includes('pending') || value.includes('unverified') || value.includes('unpaid') || value.includes('follow-up')) return 'warning'
  if (value.includes('booked') || value.includes('scheduled') || value.includes('checked in')) return 'primary'
  return 'neutral'
}

export default function StatusBadge({ status, className = '' }) {
  return <Badge className={className} variant={getVariant(status)}>{status || 'Not provided'}</Badge>
}

export { StatusBadge }
