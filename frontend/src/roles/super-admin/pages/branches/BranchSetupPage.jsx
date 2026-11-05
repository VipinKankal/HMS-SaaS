import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';

import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import Checkbox from '@mui/material/Checkbox';
import TableRow from '@mui/material/TableRow';
import TextField from '@mui/material/TextField';
import TableCell from '@mui/material/TableCell';
import Typography from '@mui/material/Typography';

import { DashboardContent } from 'src/layouts/dashboard';
import {
  listenHospitalOnboardingEvent,
  readHospitalOnboarding,
  registeredSetupBranches,
} from 'src/roles/super-admin/services/hospitalOnboardingDemoService';
import { HmsDataTable } from 'src/components/common/table';

const branches = [
  {
    id: 'br001',
    name: 'Main Branch',
    code: 'BR001',
    hospital: 'City Care Hospital',
    city: 'New Delhi',
    status: 'Pending',
  },
  {
    id: 'br002',
    name: 'City Branch',
    code: 'BR002',
    hospital: 'City Care Hospital',
    city: 'New Delhi',
    status: 'Pending',
  },
  {
    id: 'br003',
    name: 'West Branch',
    code: 'BR003',
    hospital: 'City Care Hospital',
    city: 'Gurugram',
    status: 'Pending',
  },
];

function BranchSetupPage() {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const getBranchList = () => {
    const { hospitals } = readHospitalOnboarding();
    const registeredBranches = registeredSetupBranches();
    const hospitalsPendingBranchSetup = hospitals
      .filter((hospital) => !(hospital.registeredBranches || []).length)
      .map((hospital) => ({
        id: `${hospital.id}-setup`,
        hospitalId: hospital.id,
        isHospitalSetup: true,
        name: hospital.setupDraft?.mainBranch?.name || hospital.hospitalName,
        code: hospital.setupDraft?.mainBranch?.code || hospital.hospitalCode || '-',
        hospital: hospital.hospitalName,
        city: hospital.city,
        status: 'Pending',
        setupStatus: 'PENDING_SETUP',
      }));

    return [...branches, ...hospitalsPendingBranchSetup, ...registeredBranches];
  };
  const [branchList, setBranchList] = useState(getBranchList);

  useEffect(() => listenHospitalOnboardingEvent(() => setBranchList(getBranchList())), []);

  const headLabel = [
    { id: 'name', label: 'Hospital Name' },
    { id: 'city', label: 'City' },
    { id: 'hospitalType', label: 'Hospital Type' },
    { id: 'setupStatus', label: 'Status' },
    { id: '' },
  ];

  const renderRow = ({
    row,
    rowKey,
    selected,
    onSelectRow,
  }) => {
    const branchKey = row.branchId || rowKey;
    const destination = row.isHospitalSetup
      ? `/super-admin/branch-setup/register?hospitalId=${encodeURIComponent(row.hospitalId)}`
      : `/super-admin/branch-setup/${branchKey}?hospitalId=${encodeURIComponent(row.hospitalId || '')}`;
    const handleEdit = () => navigate(destination);
    const handleRemove = () =>
      setBranchList(branchList.filter((item) => item.id !== rowKey));
    return (
      <TableRow key={rowKey} hover tabIndex={-1} role="checkbox" selected={selected}>
        <TableCell padding="checkbox">
          <Checkbox disableRipple checked={selected} onChange={onSelectRow} />
        </TableCell>
        <TableCell component="th" scope="row">
          <Typography variant="body2">{row.name}</Typography>
        </TableCell>
        <TableCell>{row.city || '-'}</TableCell>
        <TableCell>{row.hospitalType || '-'}</TableCell>
        <TableCell>{row.setupStatus === 'SUBSCRIPTION_ACTIVE' ? 'Setup Complete' : 'Pending Setup'}</TableCell>
        <TableCell align="right">
          <Button size="small" onClick={handleEdit}>Continue Setup</Button>
        </TableCell>
      </TableRow>
    );
  };

  return (
    <DashboardContent>
      <Box sx={{ mb: 3 }}>
        <Typography variant="h4">Hospital Branches</Typography>
        <TextField fullWidth size="small" sx={{ mt: 2, maxWidth: 520 }} placeholder="Search hospital name, code or city..." value={search} onChange={(event) => setSearch(event.target.value)} />
      </Box>
      <HmsDataTable title="" data={branchList} filterQuery={search.trim()} headLabel={headLabel} showSelection rowRenderer={renderRow} rowsPerPageOptions={[5, 10, 25]} defaultRowsPerPage={5} notFoundMessage="No matching hospitals found" />
    </DashboardContent>
  );
}

export { branches, BranchSetupPage };
