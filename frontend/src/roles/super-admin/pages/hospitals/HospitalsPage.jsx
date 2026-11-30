import { useNavigate } from 'react-router-dom';
import { useRef, useState, useEffect } from 'react';
import {
  Box,
  Chip,
  Table,
  Dialog,
  Button,
  TableRow,
  TextField,
  TableHead,
  TableCell,
  TableBody,
  Typography,
  IconButton,
  TableFooter,
  DialogTitle,
  DialogContent,
  DialogActions,
  TableContainer,
} from '@mui/material';

import { Iconify } from '../../../../components/iconify';
import { apiFetch } from '../../../../services/apiClient';
import { UserView } from '../../../../sections/user/view';
import { EditHospitalDrawer } from '../../components/EditHospitalDrawer';
<<<<<<< HEAD
import PopupFilterMenu from '../../../../components/common/PopupFilterMenu';
=======
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548

const hospitalHeadLabel = [
  { id: 'name', label: 'Hospital Name' },
  { id: 'company', label: 'Owner Name' },
  { id: 'role', label: 'Hospital Type' },
  { id: 'city', label: 'City' },
  { id: 'actions', label: '' },
];

function getHospitalStatus(item) {
  const statusKey = String(
    item.setupStatus || item.registrationStatus || item.status || ''
  ).toUpperCase();
  if (['PENDING', 'PENDING_SETUP', 'SETUP_PENDING'].includes(statusKey)) return 'Pending Setup';
  if (['ACTIVE', 'COMPLETE', 'COMPLETED', 'SETUP_COMPLETE'].includes(statusKey))
    return 'Setup Complete';
  return (
    statusKey
      .replaceAll('_', ' ')
      .toLowerCase()
      .replace(/(^|\s)\S/g, (letter) => letter.toUpperCase()) || 'Pending Setup'
  );
}

function HospitalsPage() {
  const navigate = useNavigate();
  const [registered, setRegistered] = useState([]);
  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('all');
  const [page, setPage] = useState(1);
  const [pageSize] = useState(20);
  const [total, setTotal] = useState(0);
  const [deleteHospital, setDeleteHospital] = useState(null);
  const [deleteSelected, setDeleteSelected] = useState([]);
  const [clearSelection, setClearSelection] = useState(null);
  const [deleteConfirmation, setDeleteConfirmation] = useState('');
  const [deleteError, setDeleteError] = useState('');
  const [deleteLoading, setDeleteLoading] = useState(false);
  const [editingHospital, setEditingHospital] = useState(null);
  const editTriggerRef = useRef(null);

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
          setRegistered(
            items.map((item) => ({
              id: item.id,
              name: item.name,
              company: item.ownerName || '—',
              role: item.hospitalType || item.type || '—',
              type: item.hospitalType || item.type || '—',
              city: item.city,
              status: getHospitalStatus(item),
              statusKey: String(
                item.setupStatus || item.registrationStatus || item.status || 'PENDING'
              ).toLowerCase(),
              isArchived: `${item.status || ''} ${item.setupStatus || ''} ${item.registrationStatus || ''}`
                .toLowerCase()
                .includes('archived'),
            }))
          );
        }
      })
      .catch(() => {
        if (active) setRegistered([]);
      });
    return () => {
      active = false;
    };
  }, []);

  const filtered = registered.filter((item) => {
    const term = searchTerm.toLowerCase();
    const matchesSearch = term
      ? item.name.toLowerCase().includes(term) ||
        item.type.toLowerCase().includes(term) ||
        item.city.toLowerCase().includes(term) ||
        item.status.toLowerCase().includes(term)
      : true;
    const matchesStatus =
      statusFilter === 'all'
        ? true
        : statusFilter === 'active'
          ? ['active', 'setup_complete', 'completed'].includes(item.statusKey)
          : statusFilter === 'archived'
            ? item.isArchived
            : ['pending', 'pending_setup', 'setup_pending'].includes(item.statusKey);
    return matchesSearch && matchesStatus;
  });

  const paged = filtered.slice((page - 1) * pageSize, page * pageSize);

  const handleSearchChange = (e) => {
    setSearchTerm(e.target.value);
  };

  const openEditor = (hospital, event) => {
    editTriggerRef.current = event?.currentTarget || null;
    setEditingHospital(hospital);
  };

  const handleSaved = (saved) => {
    setRegistered((previous) =>
      previous.map((hospital) =>
        hospital.id === saved.id
          ? {
              ...hospital,
              name: saved.name || hospital.name,
              company: saved.ownerName || hospital.company,
              role: saved.hospitalType || hospital.role,
              type: saved.hospitalType || hospital.type,
              city: saved.city || hospital.city,
              status: getHospitalStatus(saved),
              statusKey: String(
                saved.setupStatus || saved.registrationStatus || saved.status || hospital.statusKey
              ).toLowerCase(),
            }
          : hospital
      )
    );
  };

  const openDeleteDialog = (hospital) => {
    setDeleteHospital(hospital);
    setDeleteSelected([]);
    setDeleteConfirmation('');
    setDeleteError('');
  };

  const openBulkDeleteDialog = (hospitals, clear) => {
    setDeleteHospital(null);
    setDeleteSelected(hospitals);
    setClearSelection(() => clear);
    setDeleteConfirmation('');
    setDeleteError('');
  };

  const closeDeleteDialog = () => {
    setDeleteHospital(null);
    setDeleteSelected([]);
  };

  const handleDelete = async () => {
    const expected = deleteHospital?.name || `DELETE ${deleteSelected.length}`;
    if (deleteConfirmation.trim() !== expected) {
      setDeleteError(`Type ${expected} exactly to confirm permanent deletion.`);
      return;
    }
    setDeleteLoading(true);
    try {
      const hospitals = deleteHospital ? [deleteHospital] : deleteSelected;
      const results = await Promise.all(hospitals.map(async (hospital) => {
        try {
          const response = await apiFetch(`/api/v1/organizations/${hospital.id}`, {
            method: 'DELETE',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ organizationName: hospital.name }),
          });
          const body = await response.json().catch(() => ({}));
          if (!response.ok) throw new Error(body.message || 'Permanent deletion failed.');
          return { hospital, error: null };
        } catch (error) {
          return { hospital, error };
        }
      }));
      const deleted = results.filter((result) => !result.error);
      const failed = results.filter((result) => result.error);
      const deletedIds = new Set(deleted.map((result) => result.hospital.id));
      setRegistered((prev) => prev.filter((hospital) => !deletedIds.has(hospital.id)));
      setTotal((prev) => Math.max(0, prev - deleted.length));
      if (failed.length) {
        setDeleteError(failed.map(({ hospital, error }) => `${hospital.name}: ${error.message}`).join('; '));
        setDeleteSelected(failed.map((result) => result.hospital));
        if (deleteHospital && deleted.length) setDeleteHospital(null);
      } else {
        clearSelection?.();
        closeDeleteDialog();
      }
    } catch (error) {
      setDeleteError(error.message || 'Permanent deletion failed.');
    } finally {
      setDeleteLoading(false);
    }
  };

  const deleteDialog = (
    <Dialog
      open={Boolean(deleteHospital || deleteSelected.length)}
      onClose={() => !deleteLoading && closeDeleteDialog()}
    >
      <DialogTitle>Delete hospital permanently?</DialogTitle>
      <DialogContent>
        <Typography sx={{ mb: 2 }}>
          This cannot be undone. {deleteSelected.length > 0 && `Selected hospitals: ${deleteSelected.map((hospital) => hospital.name).join(', ')}. `}
          Type <strong>{deleteHospital?.name || `DELETE ${deleteSelected.length}`}</strong> to confirm.
        </Typography>
        <TextField
          autoFocus
          fullWidth
          label="Hospital name"
          value={deleteConfirmation}
          onChange={(event) => setDeleteConfirmation(event.target.value)}
          error={Boolean(deleteError)}
          helperText={deleteError}
        />
      </DialogContent>
      <DialogActions>
        <Button disabled={deleteLoading} onClick={closeDeleteDialog}>
          Cancel
        </Button>
        <Button color="error" disabled={deleteLoading} onClick={handleDelete} variant="contained">
          Delete permanently
        </Button>
      </DialogActions>
    </Dialog>
  );

  return (
    <>
      <UserView
        title="Registered Hospitals"
        createLabel="New hospital"
        searchPlaceholder="Search hospital by name, ID, city or email..."
        headLabel={hospitalHeadLabel}
        data={paged}
        onCreate={() => navigate('/super-admin/hospitals/create')}
        onView={(hospital) => navigate(`/super-admin/hospitals/${hospital.id}`)}
        onEdit={(hospital) => openEditor(hospital)}
        onRemove={openDeleteDialog}
        onRemoveSelected={openBulkDeleteDialog}
        extraContent={deleteDialog}
        showVerified={false}
        showStatus={false}
        showCity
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
            <KpiCard
              total={registered.filter((r) => r.status === 'active').length}
              label="Active Hospitals"
            />
            <KpiCard
              total={registered.filter((r) => r.status === 'pending').length}
              label="Pending Setup"
            />
          </div>

          <div className="hospitals-search-filter">
            <Input
              placeholder="Search hospital by name, ID, city or email..."
              value={searchTerm}
              onChange={handleSearchChange}
              sx={{ flex: 1, mr: 2 }}
            />
            <PopupFilterMenu
              ariaLabel="Hospital status filter"
              buttonSx={{ mr: 2, minWidth: 150, justifyContent: 'space-between' }}
              label="Status"
              onChange={setStatusFilter}
              options={[
                { value: 'all', label: 'All Hospitals' },
                { value: 'active', label: 'Active' },
                { value: 'pending', label: 'Pending Setup' },
                { value: 'archived', label: 'Archived' },
              ]}
              value={statusFilter}
            />
          </div>

          <TableContainer>
            <Table>
              <TableHead>
                <TableRow>
                  <TableCell>Hospital Name</TableCell>
                  <TableCell>Hospital Type</TableCell>
                  <TableCell>City / State</TableCell>
                  <TableCell>Registration Status</TableCell>
                  <TableCell sx={{ width: 140 }}>Actions</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {paged.map((hospital) => (
                  <TableRow key={hospital.id}>
                    <TableCell component="td" sx={{ pt: 0 }}>
                      <Box display="flex" alignItems="flexStart" gap={1}>
                        <Box sx={{ minWidth: 0 }}>
                          <Typography variant="body1" component="div" noWrap>
                            {hospital.name}
                          </Typography>
                          {hospital.id && (
                            <Typography
                              component="a"
                              href={`/super-admin/hospitals/${hospital.id}`}
                              variant="caption"
                              color="text.secondary"
                              noWrap
                              sx={{ display: 'block', maxWidth: 220, textDecoration: 'none' }}
                            >
                              {`${window.location.origin}/super-admin/hospitals/${hospital.id}`}
                            </Typography>
                          )}
                        </Box>
                      </Box>
                    </TableCell>
                    <TableCell>{hospital.type}</TableCell>
                    <TableCell>{hospital.city}</TableCell>
                    <TableCell>
                      <Chip
                        label={hospital.status}
                        color={
                          hospital.status === 'active'
                            ? 'success'
                            : hospital.status === 'pending'
                              ? 'warning'
                              : 'error'
                        }
                      />
                    </TableCell>
                    <TableCell>
                      <Box sx={{ display: 'flex', gap: 1 }}>
                        <IconButton
                          size="small"
                          aria-label="View"
                          onClick={() => navigate(`/super-admin/hospitals/${hospital.id}`)}
                        >
                          <Iconify icon="lucide:eye" />
                        </IconButton>
                        <IconButton
                          size="small"
                          aria-label="Edit"
                          onClick={(event) => openEditor(hospital, event)}
                        >
                          <Iconify icon="lucide:edit" />
                        </IconButton>
                        <IconButton
                          size="small"
                          aria-label="Delete permanently"
                          onClick={() => openDeleteDialog(hospital)}
                        >
                          <Iconify icon="lucide:trash-bin-trash" />
                        </IconButton>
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
                      <Box
                        sx={{
                          display: 'flex',
                          justifyContent: 'space-between',
                          alignItems: 'center',
                        }}
                      >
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
      <EditHospitalDrawer
        open={Boolean(editingHospital)}
        hospitalId={editingHospital?.id}
        hospital={editingHospital}
        triggerRef={editTriggerRef}
        onClose={() => setEditingHospital(null)}
        onSaved={handleSaved}
      />
    </>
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
  return <TextField fullWidth placeholder={placeholder} value={value} onChange={onChange} />;
}


function Pagination({ count, page, onChange }) {
  const pages = Array.from({ length: count }, (_, i) => i + 1);
  return (
    <Box sx={{ display: 'flex', justifyContent: 'flex-end', mt: 2 }}>
      {pages.map((pageNum) => (
        <Button
          key={pageNum}
          size="small"
          variant={page === pageNum ? 'contained' : 'outlined'}
          sx={{
            mx: 1,
            p: 1,
            border: '1px solid',
            borderColor: page === pageNum ? 'primary' : 'secondary',
            borderRadius: 1,
            color: page === pageNum ? 'primary' : 'text.secondary',
            fontWeight: page === pageNum ? 600 : 400,
          }}
          onClick={() => onChange(pageNum)}
        >
          {pageNum}
        </Button>
      ))}
    </Box>
  );
}
