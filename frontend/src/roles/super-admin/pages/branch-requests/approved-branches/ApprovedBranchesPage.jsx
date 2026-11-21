import './ApprovedBranchesPage.css';

import { BranchWorkflowShell } from '../../../components/branch-workflow/BranchWorkflowShell';

function ApprovedBranchesPage() {
  return (
    <BranchWorkflowShell
      active="approved"
      title="Approved Branches"
      description="Authorize eligible branches and follow the payment-to-activation workflow."
    />
  );
}

export { ApprovedBranchesPage };
