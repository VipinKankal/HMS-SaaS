import './PlanRecommendationsPage.css';

import { BranchWorkflowShell } from 'src/roles/super-admin/components/branch-workflow/BranchWorkflowShell';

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
