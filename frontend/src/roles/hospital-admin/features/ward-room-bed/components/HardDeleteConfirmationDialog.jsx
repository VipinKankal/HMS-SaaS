'use client';

import { WorkflowDialog } from './WorkflowDialog';

export default function HardDeleteConfirmationDialog(props) {
  return <WorkflowDialog {...props} action="hard-delete" />;
}
