import './ApprovedBranchesPage.css';

import { BranchWorkflowShell } from 'src/roles/super-admin/components/branch-workflow/BranchWorkflowShell';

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
