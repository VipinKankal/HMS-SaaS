export function ProfileCompletion({ completion }) {
  if (!completion) return null;
  return (
    <div className={`profile-completion-summary ${completion.isComplete ? 'is-complete' : ''}`}>
      <div className="profile-completion-copy">
        <div>
          <strong>Profile completion</strong>
          <span>{completion.isComplete ? 'Complete' : `Missing: ${completion.missingFields.join(', ') || 'optional details'}`}</span>
        </div>
        <div className="profile-completion-percent">{completion.percentage}%</div>
        <div className="profile-progress-track"><span style={{ width: `${completion.percentage}%` }} /></div>
      </div>
    </div>
  );
}
