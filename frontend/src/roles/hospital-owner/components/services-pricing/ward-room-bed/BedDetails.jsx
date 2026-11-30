export default function BedDetails({ bed }) {
  return (
    <div className="detail-grid">
      {bed.availability && (
        <div className="detail-item">
          <span>Bed availability</span>
          <b>{bed.availability}</b>
        </div>
      )}
      <div className="detail-item">
        <span>Bed configuration</span>
        <b>{bed.configuration || 'Not specified'}</b>
      </div>
    </div>
  );
}
