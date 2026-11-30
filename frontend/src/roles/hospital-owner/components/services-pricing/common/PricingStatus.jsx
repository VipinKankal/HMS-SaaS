export default function PricingStatus({ status, variant }) {
  const statusClass =
    variant === 'muted' ? 'status-muted' : `status-${status.toLowerCase().replace(/_/g, '-')}`;
  const label =
    status === 'PRICE_READY'
      ? 'Price ready'
      : status === 'PRICE_PENDING'
        ? 'Price pending'
        : status;

  return (
    <span className={`status-pill ${statusClass}`}>
      <i />
      {label}
    </span>
  );
}
