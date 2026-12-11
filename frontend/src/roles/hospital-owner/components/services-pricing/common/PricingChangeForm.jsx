export default function PricingChangeForm({
  price,
  followUpPrice,
  followUpValidityDays,
  effective,
  effectiveTo,
  followUpEffective,
  followUpEffectiveTo,
  reason,
  unit,
  onPriceChange,
  onFollowUpPriceChange,
  onFollowUpValidityDaysChange,
  onEffectiveChange,
  onEffectiveToChange,
  onFollowUpEffectiveChange,
  onFollowUpEffectiveToChange,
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
        <>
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
        <label>
          Follow-up validity (calendar days)
          <input
            type="number"
            min="0"
            max="3650"
            step="1"
            value={followUpValidityDays ?? ''}
            onChange={(event) => onFollowUpValidityDaysChange?.(event.target.value)}
            required
          />
        </label>
        <label>
          Follow-up effective from
          <input
            type={effectiveType}
            value={followUpEffective ?? ''}
            onChange={(event) => onFollowUpEffectiveChange?.(event.target.value)}
            required
          />
        </label>
        <label>
          Follow-up effective to (optional)
          <input
            type={effectiveType}
            value={followUpEffectiveTo ?? ''}
            min={followUpEffective ?? ''}
            onChange={(event) => onFollowUpEffectiveToChange?.(event.target.value)}
          />
        </label>
        </>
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
      {followUpPrice !== undefined && (
        <label>
          New consultation effective to (optional)
          <input
            type={effectiveType}
            value={effectiveTo ?? ''}
            min={effective ?? ''}
            onChange={(event) => onEffectiveToChange?.(event.target.value)}
          />
        </label>
      )}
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
