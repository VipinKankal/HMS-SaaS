import './SiteVisitsPage.css';

import { BranchWorkflowShell } from 'src/roles/super-admin/components/branch-workflow/BranchWorkflowShell';

function SiteVisitsPage() {
  return (
    <BranchWorkflowShell
      active="visits"
      title="Site Visits"
      description="Schedule and inspect branch locations before recommendation."
    />
  );
}

export { SiteVisitsPage };
