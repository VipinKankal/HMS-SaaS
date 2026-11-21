import './BranchRequestsPage.css';

import { BranchWorkflowShell } from '../../../components/branch-workflow/BranchWorkflowShell';

function BranchRequestsPage() {
  return (
    <BranchWorkflowShell
      active="requests"
      title="Branch Requests & Site Visits"
      description="Review owner-submitted requests and guide branch onboarding."
    />
  );
}

export { BranchRequestsPage };
