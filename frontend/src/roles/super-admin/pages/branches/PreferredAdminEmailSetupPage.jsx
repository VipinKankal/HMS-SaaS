import { useState } from 'react';
import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Alert from '@mui/material/Alert';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Checkbox from '@mui/material/Checkbox';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { useParams, useNavigate } from 'react-router-dom';
import FormControlLabel from '@mui/material/FormControlLabel';

import { branches } from './BranchSetupPage';
import { DashboardContent } from '../../../../layouts/dashboard';

function PreferredAdminEmailSetupPage() {
  const navigate = useNavigate();
  const { branchId } = useParams();
  const branch = branches.find((item) => item.id === branchId) ?? branches[0];
  const [isSaved, setIsSaved] = useState(false);

  return (
    <DashboardContent maxWidth="md">
      <Box sx={{ mb: 5 }}>
        <Button
          color="inherit"
          onClick={() => navigate('/super-admin/branch-setup')}
          sx={{ mb: 1 }}
        >
          Back to Branch Setup
        </Button>
        <Typography variant="h4">Preferred Hospital Admin Email</Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
          Optional Hospital Admin email setup · Super Admin
        </Typography>
      </Box>

      <Card
        component="form"
        onSubmit={(event) => {
          event.preventDefault();
          setIsSaved(true);
        }}
        sx={{ p: 3 }}
      >
        <Stack spacing={3}>
          <Alert severity="info">
            This is optional. No Hospital Admin invitation will be sent from this screen.
          </Alert>
          <Box>
            <Typography variant="h6">{branch.name}</Typography>
            <Typography variant="body2" color="text.secondary">
              {branch.code} · {branch.hospital} · {branch.city}
            </Typography>
            <Typography variant="body2" color="warning.main" sx={{ mt: 0.5 }}>
              Status: {branch.status}
            </Typography>
          </Box>
          <TextField
            fullWidth
            required
            type="email"
            label="Preferred Hospital Admin Email"
            placeholder="admin@hospital.com"
          />
          <FormControlLabel
            required
            control={<Checkbox />}
            label="I confirm this email is correct for this branch's Hospital Admin."
          />
          {isSaved && (
            <Alert severity="success">
              Preferred email recorded for preview only. No invitation or email has been sent.
            </Alert>
          )}
          <Stack direction="row" justifyContent="flex-end" spacing={1}>
            <Button color="inherit" onClick={() => navigate('/super-admin/branch-setup')}>
              Cancel
            </Button>
            <Button type="submit" variant="contained">
              Save Preferred Email
            </Button>
          </Stack>
          <Typography variant="caption" color="text.secondary">
            Demo UI only. Hospital Admin invitations require owner confirmation and verified branch
            payment eligibility.
          </Typography>
        </Stack>
      </Card>
    </DashboardContent>
  );
}

export { PreferredAdminEmailSetupPage };
