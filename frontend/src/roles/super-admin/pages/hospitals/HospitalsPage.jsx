import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiFetch } from 'src/services/apiClient';
import { Iconify } from 'src/components/iconify';
import { Button, Table, TableHead, TableRow, TableCell, TableBody, TableFooter, Chip, Box, Typography, IconButton, MenuItem, TableContainer } from '@mui/material';

import { UserView } from 'src/sections/user/view';

const hospitalHeadLabel = [
  { id: 'name', label: 'Hospital Name' },
  { id: 'type', label: 'Hospital Type' },
  { id: 'city', label: 'City' },
  { id: 'status', label: 'Status' },
  { id: 'actions', label: 'Actions' },
];

function HospitalsPage() {
  const navigate = useNavigate();
  const [registered, setRegistered] = useState([]);
  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('all');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [total, setTotal] = useState(0);
  const [archiveOpen, setArchiveOpen] = useState(false);
  const [archiveHospitalId, setArchiveHospitalId] = useState(null);
  const [archiveReason, setArchiveReason] = useState('');
  const [archiveLoading, setArchiveLoading] = useState(false);
  const [restoreOpen, setRestoreOpen] = useState(false);
  const [restoreHospitalId, setRestoreHospitalId] = useState(null);

  useEffect(() => {
    let active = true;
    apiFetch('/api/v1/organizations?size=100')
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.message || 'Unable to load hospitals.');
        if (active) {
          const items = body.data?.content || [];
          const totalCount = body?.meta?.totalItems || items.length;
          setTotal(totalCount);
          setRegistered(items.map((item) => ({
            id: item.id,
            name: item.name,
            type: item.hospitalType || item.type || '—',
            city: item.city,
            status: item.status?.toLowerCase() || 'pending',
            isArchived: item.status?.includes('archived') || false,
          })));
        }
      })
      .catch(() => { if (active) setRegistered([]); });
    return () => { active = false; };
  }, []);

  const filtered = registered.filter((item) => {
    const term = searchTerm.toLowerCase();
    const matchesSearch = term
      ? item.name.toLowerCase().includes(term) ||
        item.type.toLowerCase().includes(term) ||
        item.city.toLowerCase().includes(term) ||
        item.status.toLowerCase().includes(term)
      : true;
    const matchesStatus = statusFilter === 'all'
      ? true
      : item.status.toLowerCase() === statusFilter;
    return matchesSearch && matchesStatus;
  });

  const paged = filtered.slice((page - 1) * pageSize, page * pageSize);

  const handleSearchChange = (e) => {
    setSearchTerm(e.target.value);
  };

  const handleStatusChange = (e) => {
    setStatusFilter(e.target.value);
  };

  const openArchiveModal = (id) => {
    setArchiveHospitalId(id);
    setArchiveReason('');
    setArchiveOpen(true);
  };

  const openRestoreModal = (id) => {
    setRestoreHospitalId(id);
    setRestoreOpen(true);
  };

  const handleArchive = async () => {
    if (archiveReason.trim() !== 'REMOVE') {
      setArchiveOpen(false);
      alert('Confirmation required: type "REMOVE" to proceed.');
      return;
    }
    setArchiveLoading(true);
    try {
      const response = await apiFetch(`/api/v1/organizations/${archiveHospitalId}`, {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ organizationName: null, archiveReason: archiveReason }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Archive failed.');
      setArchiveOpen(false);
      setArchiveReason('');
      setArchiveLoading(false);
      // Refresh hospitals list
      setRegistered((prev) => prev.filter((h) => h.id !== archiveHospitalId));
      setTotal((prev) => prev - 1);
    } catch (error) {
      setArchiveLoading(false);
      alert(error.message || 'Archive failed.');
    }
  };

  const handleRestore = async () => {
    setRestoreOpen(false);
    setArchiveLoading(true);
    try {
      const response = await apiFetch(`/api/v1/organizations/${restoreHospitalId}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ restore: true }),
      });
      const body = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(body.message || 'Restore failed.');
      setRestoreOpen(false);
      setArchiveLoading(false);
      // Refresh hospitals list - restore hospital
      const restored = {
        id: restoreHospitalId,
        name: 'Restored Hospital',
        type: '—',
        city: '',
        status: 'active',
        isArchived: false,
      };
      setRegistered((prev) => [...prev, restored]);
      setTotal((prev) => prev + 1);
    } catch (error) {
      setArchiveLoading(false);
      alert(error.message || 'Restore failed.');
    }
  };

  return (
    <UserView
      title="Registered Hospitals"
      createLabel="New hospital"
      searchPlaceholder="Search hospital by name, ID, city or email..."
      headLabel={hospitalHeadLabel}
      data={paged}
      onCreate={() => navigate('/super-admin/hospitals/create')}
      onView={(hospital) => navigate(`/super-admin/hospitals/${hospital.id}`)}
      onEdit={(hospital) => navigate(`/super-admin/hospitals/${hospital.id}/edit`)}
      onRemove={(hospital) => navigate(`/super-admin/hospitals/${hospital.id}/archive`)}
    >
      <div className="hospitals-management">
        <div className="hospitals-header">
          <h2>Registered Hospitals</h2>
          <p>Hospital registration and setup management</p>
          <Button variant="contained" onClick={() => navigate('/super-admin/hospitals/create')}>
            Register
          </Button>
        </div>

        <div className="hospitals-kpi-grid">
          <KpiCard total={total} label="Total Hospitals" />
          <KpiCard total={registered.filter(r => r.status === 'active').length} label="Active Hospitals" />
          <KpiCard total={registered.filter(r => r.status === 'pending').length} label="Pending Setup" />
        </div>

        <div className="hospitals-search-filter">
          <Input
            placeholder="Search hospital by name, ID, city or email..."
            value={searchTerm}
            onChange={handleSearchChange}
            sx={{ flex: 1, mr: 2 }}
          />
          <Select
            value={statusFilter}
            onChange={handleStatusChange}
            sx={{ mr: 2, minWidth: 150 }}
          >
            <MenuItem value="all">All Hospitals</MenuItem>
            <MenuItem value="active">Active</MenuItem>
            <MenuItem value="pending">Pending Setup</MenuItem>
            <MenuItem value="archived">Archived</MenuItem>
          </Select>
        </div>

        <TableContainer>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell>{'Hospital Name'}</TableCell>
                <TableCell>{'Hospital Type'}</TableCell>
                <TableCell>{'City / State'}</TableCell>
                <TableCell>{'Registration Status'}</TableCell>
                <TableCell sx={{ width: 140 }}>{'Actions'}</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {paged.map((hospital) => (
                <TableRow key={hospital.id}>
                  <TableCell component="td" sx={{ pt: 0 }}>
                    <Box display="flex" alignItems="flexStart" gap={1}>
                      <Typography variant="body1" component="div">
                        {hospital.name}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {hospital.id}
                      </Typography>
                    </Box>
                  </TableCell>
                  <TableCell>{hospital.type}</TableCell>
                  <TableCell>{hospital.city}</TableCell>
                  <TableCell>
                    <Chip
                      label={hospital.status}
                      color={hospital.status === 'active' ? 'success' : hospital.status === 'pending' ? 'warning' : 'error'}
                    />
                  </TableCell>
                  <TableCell>
                    <Box sx={{ display: 'flex', gap: 1 }}>
                      <IconButton size="small" aria-label="View" onClick={() => navigate(`/super-admin/hospitals/${hospital.id}`)}>
                        <Iconify icon="lucide:eye" />
                      </IconButton>
                      <IconButton size="small" aria-label="Edit" onClick={() => navigate(`/super-admin/hospitals/${hospital.id}/edit`)}>
                        <Iconify icon="lucide:edit" />
                      </IconButton>
                      {hospital.isArchived ? (
                        <IconButton size="small" aria-label="Restore" onClick={() => openRestoreModal(hospital.id)}>
                          <Iconify icon="lucide:undo" />
                        </IconButton>
                      ) : (
                        <IconButton size="small" aria-label="Archive" onClick={() => openArchiveModal(hospital.id)}>
                          <Iconify icon="lucide:archive" />
                        </IconButton>
                      )}
                    </Box>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
            <TableFooter>
              <TableRow>
                <TableCell colSpan={6}>
                  {total === 0 ? (
                    <Typography variant="body2" color="text.secondary">
                      No hospitals found.
                    </Typography>
                  ) : (
                    <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <Typography variant="caption" color="text.secondary">
                        Showing {filtered.length} of {total} hospitals
                      </Typography>
                      <Pagination
        count={Math.ceil(total / pageSize)}
        page={page}
        onChange={setPage}
      />
                    </Box>
                  )}
                </TableCell>
              </TableRow>
            </TableFooter>
          </Table>
        </TableContainer>
      </div>
    </UserView>
  );
}

export { HospitalsPage };

function KpiCard({ total, label }) {
  return (
    <Box sx={{ p: 2, borderRadius: 1, background: 'var(--mui-paper)', minWidth: 120 }}>
      <Typography variant="h5" sx={{ fontWeight: 600 }}>
        {total}
      </Typography>
      <Typography variant="caption" color="text.secondary">
        {label}
      </Typography>
    </Box>
  );
}

function Input({ placeholder, value, onChange }) {
  return (
    <TextField
      fullWidth
      placeholder={placeholder}
      value={value}
      onChange={onChange}
    />
  );
}

function Select({ value, onChange, children }) {
  return (
    <TextField
      fullWidth
      select
      value={value}
      onChange={onChange}
    >
      {children}
    </TextField>
  );
}

function Pagination({ count, page, onChange }) {
  const pages = Array.from({ length: count }, (_, i) => i + 1);
  return (
    <div sx={{ display: 'flex', justifyContent: 'flex-end', mt: 2 }}>
      {pages.map((pageNum) => (
        <span
          key={pageNum}
          sx={{
            mx: 1,
            p: 1,
            border: '1px solid',
            borderColor: page === pageNum ? 'primary' : 'secondary',
            borderRadius: 1,
            color: page === pageNum ? 'primary' : 'text.secondary',
            fontWeight: page === pageNum ? 600 : 400,
          }}
          onClick={onChange}
        >
          {pageNum}
        </span>
      ))}
    </div>
  );
}