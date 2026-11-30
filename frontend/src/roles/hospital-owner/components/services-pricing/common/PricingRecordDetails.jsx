function Detail({ label, value }) {
  return (
    <div className="detail-item">
      <span>{label}</span>
      <b>{value}</b>
    </div>
  );
}

export default function PricingRecordDetails({
  record,
  branch,
  formatPrice,
  categoryLabel,
  children,
}) {
  const hasPublishedPrice = record.price != null && record.currentVersionId != null;
  const status =
    record.kind === 'IPD_BED'
      ? record.pricingReadiness === 'PRICE_READY'
        ? 'Price ready'
        : 'Price pending'
      : hasPublishedPrice
        ? 'Priced'
        : 'Unpriced';

  return (
    <div className="detail-grid">
      <Detail label="Branch" value={branch} />
      <Detail label={categoryLabel} value={record.category || 'Not available'} />
      {children}
      <Detail label="Pricing readiness" value={status} />
      <Detail label="Billing unit" value={record.unit || 'Not available'} />
      <Detail
        label="Current price"
        value={record.priceLabel || formatPrice(record.price, record)}
      />
      <Detail
        label="Price version"
        value={
          record.version || (record.currentVersionId ? 'Published version' : 'No version')
        }
      />
    </div>
  );
}
