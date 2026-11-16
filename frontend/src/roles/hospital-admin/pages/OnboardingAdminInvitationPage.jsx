import './OnboardingAdminInvitationPage.css';

import { DashboardContent } from 'src/layouts/dashboard';
import { Card, Alert, Stack, Typography } from '@mui/material';

const ONBOARDING_BLOCKED_MESSAGE =
  'Hospital Admin onboarding is temporarily unavailable because the required backend workflow is not enabled.';

export default function OnboardingAdminInvitationPage() {
  return (
    <DashboardContent maxWidth="sm">
      <Card sx={{ p: 3 }}>
        <Stack spacing={2}>
          <Typography variant="h4">Hospital Admin Invitation</Typography>
          <Alert severity="warning">{ONBOARDING_BLOCKED_MESSAGE}</Alert>
          <Typography color="text.secondary">
            No local session, simulated login, or protected workspace access was created. Ask the Hospital Owner to
            retry after the backend invitation, replacement, or emergency-recovery contract is available.
          </Typography>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { ONBOARDING_BLOCKED_MESSAGE };
