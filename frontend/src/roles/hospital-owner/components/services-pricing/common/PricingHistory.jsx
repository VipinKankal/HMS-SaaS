import PricingStatus from './PricingStatus';

export default function PricingHistory({ entries, disclaimer }) {
  return (
    <div className="history-list">
      {entries.map((entry) => (
        <div className={`history-item ${entry.current ? 'history-current' : ''}`} key={entry.id}>
          <span className="history-marker" />
          <div>
            <div className="history-top">
              <b>{entry.version}</b>
              <PricingStatus status={entry.status} variant={entry.variant} />
            </div>
            <strong>{entry.price}</strong>
            <span>{entry.effectiveDate}</span>
            <p>{entry.reason}</p>
          </div>
        </div>
      ))}
      {disclaimer && <div className="history-disclaimer">{disclaimer}</div>}
    </div>
  );
}
