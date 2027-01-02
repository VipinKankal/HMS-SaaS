import './LabWorkflowTimeline.css';

const stages = ['BOOKED', 'SAMPLE_COLLECTED', 'RESULT_ENTERED', 'VERIFIED', 'FINALIZED'];

function normalizedStage(status) {
  const value = String(status || '').toUpperCase();
  if (value === 'CANCELLED') return value;
  if (value === 'REPORTED') return 'FINALIZED';
  if (value === 'ORDERED' || !stages.includes(value)) return 'BOOKED';
  return value;
}

export default function LabWorkflowTimeline({ status }) {
  const currentStage = normalizedStage(status);
  const currentIndex = stages.indexOf(currentStage);

  if (currentStage === 'CANCELLED') {
    return <p className="lab-workflow-cancelled" role="status">Lab order cancelled</p>;
  }

  return (
    <ol className="lab-workflow-timeline" aria-label="Laboratory workflow timeline">
      {stages.map((stage, index) => (
        <li
          key={stage}
          data-state={index < currentIndex ? 'complete' : index === currentIndex ? 'current' : 'upcoming'}
          aria-current={index === currentIndex ? 'step' : undefined}
        >
          {stage}
        </li>
      ))}
    </ol>
  );
}

export { normalizedStage as normalizeLabWorkflowStage };
