export default function PricingChangeForm({
  price,
  followUpPrice,
  effective,
  reason,
  unit,
  onPriceChange,
  onFollowUpPriceChange,
  onEffectiveChange,
  onReasonChange,
  requiredReason = false,
  effectiveType = 'date',
  minPrice = 1,
}) {
  return (
    <div className="form-grid">
      <label>
        New price ({unit || 'price'})
        <div className="money-input">
          <span>₹</span>
          <input
            type="number"
            min={minPrice}
            value={price}
            onChange={(event) => onPriceChange(event.target.value)}
            placeholder="Enter amount"
          />
        </div>
      </label>
      {followUpPrice !== undefined && (
        <label>
          Follow-up fee
          <div className="money-input">
            <span>₹</span>
            <input
              type="number"
              min={minPrice}
              value={followUpPrice}
              onChange={(event) => onFollowUpPriceChange?.(event.target.value)}
              placeholder="Enter follow-up amount"
            />
          </div>
        </label>
      )}
      <label>
        Effective from
        <input
          type={effectiveType}
          value={effective}
          onChange={(event) => onEffectiveChange(event.target.value)}
          required
        />
      </label>
      <label className="form-wide">
        Reason for change{' '}
        <span className="optional">{requiredReason ? 'Required' : 'Optional'}</span>
        <textarea
          value={reason}
          onChange={(event) => onReasonChange(event.target.value)}
          placeholder="Add a reason for this change..."
          rows={3}
          maxLength={requiredReason ? 500 : undefined}
          required={requiredReason}
        />
      </label>
      <div className="form-info">
        Every change creates a new price version. Historical bills remain unchanged.
      </div>
    </div>
  );
}
