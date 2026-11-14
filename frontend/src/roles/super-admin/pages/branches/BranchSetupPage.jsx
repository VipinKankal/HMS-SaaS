import Box from '@mui/material/Box';
import Button from '@mui/material/Button';
import { useState, useEffect } from 'react';
import Checkbox from '@mui/material/Checkbox';
import TableRow from '@mui/material/TableRow';
import { useNavigate } from 'react-router-dom';
import TableCell from '@mui/material/TableCell';
import TextField from '@mui/material/TextField';
import Typography from '@mui/material/Typography';
import { apiFetch } from 'src/services/apiClient';
import { DashboardContent } from 'src/layouts/dashboard';
import { HmsDataTable } from 'src/components/common/table';

let branches = [];

function BranchSetupPage() {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [branchList, setBranchList] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  const loadBranchList = async () => {
    setLoading(true);
    setLoadError('');
    try {
      const orgResponse = await apiFetch('/api/v1/organizations?size=100');
      const orgBody = await orgResponse.json().catch(() => ({}));
      if (!orgResponse.ok || orgBody.success === false) throw new Error('Unable to load hospitals.');
      const organizations = orgBody.data?.content || [];

      const branchResponse = await apiFetch('/api/v1/branches?size=100');
      const branchBody = await branchResponse.json().catch(() => ({}));
      if (!branchResponse.ok || branchBody.success === false) throw new Error('Unable to load branches.');
      const serverBranches = branchBody.data?.content || [];

      const list = [];

      organizations.forEach((hospital) => {
        const hospitalBranches = serverBranches.filter((b) => b.organizationId === hospital.id);
        if (hospitalBranches.length === 0) {
          list.push({
            id: `${hospital.id}-setup`,
            hospitalId: hospital.id,
            isHospitalSetup: true,
            name: hospital.name,
            code: hospital.code || '-',
            hospital: hospital.name,
            city: hospital.city || '-',
            hospitalType: '-',
            setupStatus: 'SETUP_PENDING',
          });
        }
      });

      serverBranches.forEach((branch) => {
        const hospital = organizations.find((h) => h.id === branch.organizationId);
        if (!['SETUP_PENDING', 'SETUP_COMPLETED'].includes(branch.setupStatus)) {
          throw new Error(`Branch setup status data error for ${branch.name || branch.id}: missing or invalid setup status.`);
        }
        list.push({
          id: branch.id,
          branchId: branch.id,
          hospitalId: branch.organizationId,
          isHospitalSetup: false,
          name: branch.name || '-',
          code: branch.code || '-',
          hospital: hospital?.name || '-',
          city: branch.city || '-',
          hospitalType: '-',
          setupStatus: branch.setupStatus,
          mainBranch: Boolean(branch.mainBranch),
        });
      });

      branches = list;
      setBranchList(list);
    } catch (error) {
      setBranchList([]);
      branches = [];
      setLoadError(error.message || 'Unable to load hospital branches.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadBranchList();
  }, [reloadKey]);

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
        <TableCell>{row.setupStatus === 'SETUP_COMPLETED' ? 'Setup Complete' : 'Pending Setup'}</TableCell>
        <TableCell align="right">
          {row.setupStatus === 'SETUP_PENDING' && <Button size="small" onClick={handleEdit}>Continue Setup</Button>}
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
      {loading && <Typography color="text.secondary">Loading branches...</Typography>}
      {!loading && loadError && (
        <Box>
          <Typography color="error">{loadError}</Typography>
          <Button sx={{ mt: 1 }} onClick={() => setReloadKey((value) => value + 1)}>Retry</Button>
        </Box>
      )}
      {!loading && !loadError && (
        <HmsDataTable title="" data={branchList} filterQuery={search.trim()} headLabel={headLabel} showSelection rowRenderer={renderRow} rowsPerPageOptions={[5, 10, 25]} defaultRowsPerPage={5} notFoundMessage="No matching hospitals found" />
      )}
    </DashboardContent>
  );
}

export { branches, BranchSetupPage };
