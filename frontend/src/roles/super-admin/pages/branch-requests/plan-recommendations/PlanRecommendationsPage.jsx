import './PlanRecommendationsPage.css';

import { BranchWorkflowShell } from '../../../components/branch-workflow/BranchWorkflowShell';

function PlanRecommendationsPage() {
  return (
    <BranchWorkflowShell
      active="recommendations"
      title="Plan Recommendations"
      description="Use the existing plan catalog and send owner recommendations."
    />
  );
}

export { PlanRecommendationsPage };
