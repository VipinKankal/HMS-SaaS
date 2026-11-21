import './HospitalOwnerWorkspacePage.css';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Button from '@mui/material/Button';
import Typography from '@mui/material/Typography';
import { useLocation, useNavigate } from 'react-router-dom';

import { DashboardContent } from '../../../../layouts/dashboard';
import { HospitalLogoutDialog } from '../../../../components/HospitalLogoutDialog';

const pageDetails = {
  organization: ['My Organization', 'Hospital profile, registration and compliance information.'],
  branches: ['All Branches', 'Branch details, readiness and performance.'],
  'create-branch': [
    'Create New Branch',
    'Submit a branch request through the approved Owner workflow.',
  ],
  subscriptions: ['Subscriptions', 'Branch-wise subscription, visit usage and expiry details.'],
  admins: ['Hospital Admins', 'Branch-admin invitations and access status.'],
  reports: [
    'Reports & Analytics',
    'Organization, branch, revenue, patient and subscription analytics.',
  ],
  alerts: ['Alerts & Notifications', 'Pending owner actions and important hospital events.'],
};

function HospitalOwnerWorkspacePage() {
  const navigate = useNavigate();
  const key = useLocation().pathname.split('/').at(-1);
  if (key === 'logout') return <HospitalLogoutDialog role="HOSPITAL_OWNER" onCancel={() => navigate('/hospital-owner', { replace: true })} />;
  const [title, description] = pageDetails[key] ?? [
    'Hospital Owner',
    'This module is unavailable.',
  ];
  return (
    <DashboardContent>
      <Box className="owner-workspace-header">
        <Box>
          <Typography variant="h4">{title}</Typography>
          <Typography color="text.secondary">{description}</Typography>
        </Box>
      </Box>
      <Card className="owner-workspace-card">
        <Typography variant="h6">Live data unavailable</Typography>
        <Typography color="text.secondary">
          This module is being expanded to connect with owner backend capabilities.
        </Typography>
        <Typography variant="body2" color="text.secondary">
          No records or workflow state are fabricated here.
        </Typography>
        <Button onClick={() => navigate('/hospital-owner')}>Back to dashboard</Button>
      </Card>
    </DashboardContent>
  );
}

export { HospitalOwnerWorkspacePage };
