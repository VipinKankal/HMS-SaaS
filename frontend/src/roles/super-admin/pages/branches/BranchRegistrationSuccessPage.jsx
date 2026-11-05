import { useParams, useNavigate, useSearchParams } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Button from '@mui/material/Button';
import Typography from '@mui/material/Typography';

import { DashboardContent } from 'src/layouts/dashboard';
import {
  getOnboardedHospital,
  saveHospitalSetupDraft,
} from 'src/roles/super-admin/services/hospitalOnboardingDemoService';

import { Iconify } from 'src/components/iconify';

function BranchRegistrationSuccessPage() {
  const navigate = useNavigate();
  const { branchId } = useParams();
  const [search] = useSearchParams();
  const hospitalId = search.get('hospitalId');
  const hospital = hospitalId ? getOnboardedHospital(hospitalId) : null;
  const branch = hospital?.registeredBranches?.find((item) => item.branchId === branchId);
  if (!hospital || !branch)
    return <DashboardContent><Card sx={{ p: 3 }}><Typography variant="h5">Branch registration not found</Typography><Button sx={{ mt: 2 }} variant="contained" onClick={() => navigate('/super-admin/branch-setup')}>Close</Button></Card></DashboardContent>;
  const continueSetup = () => {
    saveHospitalSetupDraft(hospital.id, { ...hospital.setupDraft, activeStep: 2 });
    navigate(`/super-admin/branch-setup/${branch.branchId}?hospitalId=${encodeURIComponent(hospital.id)}`);
  };
  return <DashboardContent maxWidth="sm"><Card sx={{ p: 4, textAlign: 'center' }}><Iconify icon="solar:check-circle-bold" width={72} sx={{ color: 'success.main' }} /><Typography variant="h4" sx={{ mt: 2 }}>Branch Registration Successful!</Typography><Box sx={{ mt: 3, textAlign: 'left', display: 'grid', gap: 1 }}><Typography><strong>Hospital:</strong> {hospital.hospitalName}</Typography><Typography><strong>Branch:</strong> {branch.name} ({branch.code})</Typography><Typography><strong>Registration status:</strong> Successful</Typography><Typography><strong>Setup status:</strong> Pending Setup</Typography><Typography><strong>Owner email notification:</strong> Pending Integration</Typography></Box><Box sx={{ mt: 4, display: 'flex', gap: 2, justifyContent: 'center' }}><Button variant="contained" onClick={continueSetup}>Continue Setup</Button><Button variant="outlined" onClick={() => navigate('/super-admin/branch-setup')}>Close</Button></Box></Card></DashboardContent>;
}

export { BranchRegistrationSuccessPage };
