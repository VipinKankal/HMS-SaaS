import './PricingWorkspace.css';

import { Link } from 'react-router-dom';
import { useRef, useState } from 'react';
import { toast, Toaster } from 'react-hot-toast';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Box,
  Card,
  Chip,
  Alert,
  Stack,
  Button,
  Dialog,
  MenuItem,
  Skeleton,
  TableRow,
  TableBody,
  TableCell,
  TableHead,
  TextField,
  Typography,
  Breadcrumbs,
  DialogTitle,
  Autocomplete,
  DialogActions,
  DialogContent,
} from '@mui/material';

import { OwnerTable } from '../OwnerTable';
import { PricingRowActions } from './PricingRowActions';
import { useOwnerRuntime } from '../OwnerRuntimeContext';
import { PricingDetailsDrawer } from './PricingDetailsDrawer';
import { DashboardContent } from '../../../../layouts/dashboard';
import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { PricingHistoryDrawer } from '../history/PricingHistoryDrawer';
import { today, currency, pricingSchema, pricingModules } from '../../schemas/ownerPricingSchema';
import {
  previewDoctorFee,
  publishDoctorFee,
  loadDoctorPricing,
  loadDoctorHistory,
} from '../../services/doctorPricingService';
import {
  previewPrice,
  publishPrice,
  versionStatus,
  cancelVersion,
  currentVersion,
  pricingDefaults,
  fetchPriceHistory,
  fetchWorkspaceFromApi,
} from '../../services/ownerWorkspaceService';

export function PricingWorkspace({ module }) {
  const config = pricingModules[module];
  const isDoctor = module === 'doctor';
  const { api, identity } = useOwnerRuntime();
  const client = useQueryClient();
  const [branch, setBranch] = useState('ALL');
  const demoQuery = useQuery({
    queryKey: ['owner-pricing-workspace', identity?.organizationId, identity?.role, module, branch],
    queryFn: async () => {
      if (!identity) throw new Error('Hospital Owner identity required');
      if (!api) throw new Error('API client required for pricing data');
      return fetchWorkspaceFromApi(api, identity, module, branch === 'ALL' ? null : branch);
    },
    enabled: !isDoctor && Boolean(identity?.organizationId) && Boolean(api),
    retry: false,
    staleTime: 0,
  });
  const doctorQuery = useQuery({
    queryKey: ['owner-doctor-pricing', identity?.organizationId, identity?.role],
    queryFn: () => loadDoctorPricing(api, identity),
    enabled: isDoctor,
    retry: false,
    staleTime: 0,
  });
  const query = isDoctor ? doctorQuery : demoQuery;
  const [editing, setEditing] = useState(null);
  const [preview, setPreview] = useState(null);
  const [historyItem, setHistoryItem] = useState(null);
  const [detailsItem, setDetailsItem] = useState(null);
  const selectedDoctor = historyItem ?? detailsItem;
  const doctorHistory = useQuery({
    queryKey: [
      'owner-doctor-history',
      identity?.organizationId,
      selectedDoctor?.doctorId,
      selectedDoctor?.branchId,
    ],
    queryFn: () => loadDoctorHistory(api, identity, selectedDoctor),
    enabled: Boolean(
      isDoctor &&
        api &&
        identity?.role === 'HOSPITAL_OWNER' &&
        selectedDoctor?.doctorId &&
        selectedDoctor?.branchId
    ),
    retry: false,
  });
  const priceHistory = useQuery({
    queryKey: ['owner-service-price-history', module, historyItem?.serviceId, historyItem?.branchId],
    queryFn: () => fetchPriceHistory(api, identity, module, historyItem),
    enabled: Boolean(!isDoctor && historyItem?.serviceId && historyItem?.branchId),
    retry: false,
  });
  const [cancelId, setCancelId] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const locked = useRef(false);
  const form = useForm({ resolver: zodResolver(pricingSchema(module)), defaultValues: {} });
  const data = query.data;
  const items = data?.items.filter((item) => item.module === module) || [];
  const filtered = items.filter((item) => branch === 'ALL' || item.branchId === branch);
  const choose = (item) => {
    if (!item?.id || !data) return;
    setEditing(item);
    form.reset(pricingDefaults(item, currentVersion(data, item.id)));
    setPreview(null);
    setError('');
  };
  const onPreview = async (values) => {
    if (!editing?.id) return;
    setBusy(true);
    try {
      if (isDoctor) {
        setPreview(await previewDoctorFee(api, identity, editing, values));
      } else {
        setPreview(await previewPrice(api, identity, module, editing.id, { ...values, item: editing }));
      }
      setError('');
    } catch (failure) {
      setError(ownerErrorMessage(failure));
    } finally {
      setBusy(false);
    }
  };
  const publish = async () => {
    if (locked.current || !preview?.item?.id) return;
    locked.current = true;
    setBusy(true);
    try {
      if (isDoctor) await publishDoctorFee(api, identity, preview);
      else await publishPrice(api, identity, preview);
      setPreview(null);
      setEditing(null);
      await query.refetch();
      if (isDoctor)
        await client.invalidateQueries({
          queryKey: ['owner-doctor-history', identity?.organizationId],
        });
      toast.success(
        isDoctor
          ?         'Doctor fee version published by the backend.'
          : 'Price version published by the backend.'
      );
    } catch (failure) {
      setError(ownerErrorMessage(failure));
    } finally {
      locked.current = false;
      setBusy(false);
    }
  };
  const cancel = async () => {
    try {
      await cancelVersion(api, identity, cancelId);
      setCancelId(null);
      await query.refetch();
      setError('');
    } catch (failure) {
      setError(ownerErrorMessage(failure));
    }
  };
  const fieldControl = (field) => (
    <Controller
      key={field.name}
      name={field.name}
      control={form.control}
      render={({ field: input, fieldState }) =>
        field.type === 'service' ? (
          <Autocomplete
            options={items.filter((item) => item.branchId === editing?.branchId)}
            getOptionLabel={(item) => item.name}
            value={editing}
            isOptionEqualToValue={(a, b) => a?.id === b?.id}
            onChange={(_, value) => choose(value)}
            disableClearable
            readOnly={isDoctor}
            renderInput={(params) => (
              <TextField
                {...params}
                label={field.label}
                error={!!fieldState.error}
                helperText={fieldState.error?.message}
                required
              />
            )}
          />
        ) : (
          <TextField
            {...input}
            value={input.value ?? ''}
            label={field.label}
            type={field.type === 'date' ? 'date' : 'text'}
            select={['branch', 'select'].includes(field.type)}
            required={!['readonly', 'unsupported'].includes(field.type)}
            disabled={field.name === 'branchId'}
            fullWidth
            multiline={field.type === 'textarea'}
            minRows={field.type === 'textarea' ? 3 : undefined}
            className={field.type === 'textarea' ? 'owner-pricing-wide' : ''}
            error={!!fieldState.error}
            helperText={
              fieldState.error?.message ||
              (field.type === 'unsupported'
                ? 'Read-only: current backend pricing DTO does not support editing this field.'
                : undefined)
            }
            slotProps={{
              inputLabel: { shrink: true },
              input: { readOnly: ['readonly', 'unsupported'].includes(field.type) },
              htmlInput:
                field.type === 'date'
                  ? { min: today() }
                  : field.type === 'money'
                    ? { inputMode: 'decimal' }
                    : {},
            }}
            onChange={
              field.type === 'branch'
                ? (event) => choose(items.find((item) => item.branchId === event.target.value))
                : ['wardCategory', 'bedType'].includes(field.name)
                  ? (event) => {
                      input.onChange(event);
                      const values = form.getValues();
                      const selected = items.find(
                        (item) =>
                          item.branchId === editing?.branchId &&
                          item.wardCategory === values.wardCategory &&
                          item.bedType === values.bedType
                      );
                      if (selected) choose(selected);
                    }
                  : input.onChange
            }
          >
            {field.type === 'branch'
              ? data.branches.map((row) => (
                  <MenuItem key={row.id} value={row.id}>
                    {row.name}
                  </MenuItem>
                ))
              : field.options?.map((value) => (
                  <MenuItem key={value} value={value}>
                    {value}
                  </MenuItem>
                ))}
          </TextField>
        )
      }
    />
  );
  return (
    <DashboardContent className="owner-pricing-page">
      <Toaster position="top-right" />
      <Breadcrumbs sx={{ mb: 2 }}>
        <Typography component={Link} to="/hospital-owner" variant="body2">
          Hospital Owner
        </Typography>
        <Typography variant="body2">{config.title}</Typography>
      </Breadcrumbs>
      <Box className="owner-pricing-header">
        <Box>
          <Typography variant="h4">{config.title}</Typography>
          <Typography color="text.secondary">
            Review existing prices and create effective-dated versions
          </Typography>
        </Box>
        <Button onClick={() => query.refetch()} disabled={query.isFetching}>
          Refresh
        </Button>
      </Box>
      <Alert severity="info" sx={{ mb: 3 }}>
        {isDoctor
          ? 'Authorized Doctor Directory. Fee setup does not activate accounts or complete staff onboarding.'
          : 'Pricing requires authenticated Owner access and verified backend field mappings.'}
      </Alert>
      {!isDoctor && data?.branches?.length > 0 && (
        <TextField select label="Branch" value={branch} onChange={(event) => setBranch(event.target.value)} sx={{ mb: 2, minWidth: 240 }}>
          <MenuItem value="ALL">All assigned branches</MenuItem>
          {data.branches.map((row) => <MenuItem key={row.id} value={row.id}>{row.name}</MenuItem>)}
        </TextField>
      )}
      {query.isPending ? (
        <Skeleton variant="rounded" height={300} />
      ) : query.isError ? (
        <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
          {ownerErrorMessage(query.error)}
        </Alert>
      ) : (
        <>
          <Box className="owner-pricing-kpis">
            {[
              ['Price Items', items.length],
              ['Active Versions', items.filter((item) => currentVersion(data, item.id)).length],
              [
                'Scheduled Changes',
                data.versions.filter(
                  (version) =>
                    items.some((item) => item.id === version.itemId) &&
                    versionStatus(data, version) === 'Scheduled'
                ).length,
              ],
              ['Unpriced Services', items.filter((item) =>
                !data.versions.some((version) => version.itemId === item.id)).length],
            ].map(([label, value]) => (
              <Card key={label} sx={{ p: 2.5 }}>
                <Typography variant="body2" color="text.secondary">
                  {label}
                </Typography>
                <Typography variant="h4">{value}</Typography>
              </Card>
            ))}
          </Box>
          <Card className="owner-pricing-section">
            <Typography variant="h6">Existing Price List</Typography>

            <Box sx={{ overflowX: 'auto' }}>
              <OwnerTable
                statusColumn={isDoctor ? 5 : 3}
                aria-label={`${config.title} price list`}
              >
                <TableHead>
                  <TableRow>
                    {(isDoctor
                      ? [
                          'Doctor',
                          'Specialty',
                          'Branch',
                          'Consultation Type',
                          'Current Fee',
                          'Pricing Status',
                          'Next Scheduled Fee',
                          'Actions',
                        ]
                      : ['Service / Item', 'Branch', 'Current Price', 'Status', 'Actions']
                    ).map((label) => (
                      <TableCell key={label}>{label}</TableCell>
                    ))}
                  </TableRow>
                </TableHead>
                <TableBody>
                  {filtered.map((item) => (
                    <TableRow key={item.id}>
                      <TableCell>
                        <Typography variant="subtitle2">{item.name}</Typography>
                        <Typography variant="caption">{item.code}</Typography>
                      </TableCell>
                      {isDoctor && <TableCell>{item.specialization || 'Unavailable'}</TableCell>}
                      <TableCell>{item.branchName}</TableCell>
                      {isDoctor && <TableCell>New consultation / Follow-up</TableCell>}
                      <TableCell>
                        {currentVersion(data, item.id)
                          ? currency(currentVersion(data, item.id).cents)
                          : 'Not Configured'}
                      </TableCell>
                      <TableCell>
                        <Chip
                          label={isDoctor ? item.pricingStatus : 'Active price'}
                          size="small"
                          color={isDoctor && !item.current ? 'warning' : 'success'}
                        />
                        {!isDoctor &&
                          data.versions.some(
                            (version) =>
                              version.itemId === item.id &&
                              !version.cancelledAt &&
                              version.effectiveFrom > today()
                          ) && (
                            <Chip
                              label="Scheduled change pending"
                              size="small"
                              color="warning"
                              sx={{ ml: 1 }}
                            />
                          )}
                      </TableCell>
                      {isDoctor && (
                        <TableCell>
                          {item.next
                            ? `${currency(item.next.cents)} from ${new Date(item.next.effectiveFrom).toLocaleString()}`
                            : 'None'}
                        </TableCell>
                      )}
                      <TableCell>
                        <PricingRowActions
                          item={item}
                          data={data}
                          module={module}
                          canChange={!isDoctor || identity?.role === 'HOSPITAL_OWNER'}
                          onChangePrice={choose}
                          onViewHistory={(row) => setHistoryItem(row?.id ? row : null)}
                          onViewDetails={(row) => setDetailsItem(row?.id ? row : null)}
                        />
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </OwnerTable>
            </Box>
            {!filtered.length && (
              <Typography color="text.secondary">No prices match your filters.</Typography>
            )}
          </Card>
          {module === 'package' && (
            <Alert severity="info">
              Price changes do not activate packages. Package activation, archive and definition
              changes require their separate backend authorization and are unavailable here.
            </Alert>
          )}
        </>
      )}
      <Dialog
        open={!!editing}
        onClose={
          busy
            ? undefined
            : () => {
                setEditing(null);
                setPreview(null);
              }
        }
        fullWidth
        maxWidth="md"
        aria-labelledby="pricing-editor-title"
      >
        <DialogTitle id="pricing-editor-title">Change {config.title}</DialogTitle>
        <DialogContent>
          {editing && (
            <Box
              component="form"
              onSubmit={form.handleSubmit(onPreview)}
              noValidate
              className="owner-pricing-form"
            >
              <Alert severity="info">
                {isDoctor
                  ? 'Backend validated, effective-dated Doctor fees. Follow-up validity is not editable in the current API.'
                  : 'Price version only. Bed charges are stored as independent components, never folded into the daily rate.'}
              </Alert>
              <Box className="owner-pricing-form-grid">{config.fields.map(fieldControl)}</Box>
              {error && <Alert severity="error">{error}</Alert>}
              <Stack direction="row" justifyContent="flex-end" gap={1}>
                <Button onClick={() => setEditing(null)}>Discard Unsaved Form</Button>
                <Button type="submit" variant="contained" disabled={busy}>
                  Preview Changes
                </Button>
              </Stack>
            </Box>
          )}
        </DialogContent>
      </Dialog>
      <Dialog
        open={!!preview}
        onClose={busy ? undefined : () => setPreview(null)}
        fullWidth
        maxWidth="sm"
        aria-labelledby="price-preview-title"
      >
        <DialogTitle id="price-preview-title">Preview Price Changes</DialogTitle>
        <DialogContent>
          {preview && (
            <Stack spacing={2}>
              <Alert severity="warning">
                {isDoctor
                  ? 'Backend approved preview. Review before publishing.'
                  : 'Review this change before saving.'}
              </Alert>
              <Typography>
                {preview.item.name} - {preview.item.branchName}
              </Typography>
              <Typography>
                Current:{' '}
                {preview.previousCents == null ? 'Not Configured' : currency(preview.previousCents)}{' '}
                | New: {currency(preview.cents)}
              </Typography>
              {Object.entries(preview.components || {}).map(([name, cents]) => (
                <Typography key={name}>
                  {name}: {currency(cents)} (separate component)
                </Typography>
              ))}
              <Typography>Effective From: {preview.effectiveFrom ?? preview.values.effectiveFrom}</Typography>
              <Typography>Reason: {preview.values.reason}</Typography>
              {error && <Alert severity="error">{error}</Alert>}
            </Stack>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setPreview(null)} disabled={busy}>
            Back to Form
          </Button>
          <Button variant="contained" disabled={busy} onClick={publish}>
            {busy
              ? 'Saving...'
              : isDoctor
                ? 'Publish Fee Version'
                : preview?.values.effectiveFrom > today()
                  ? 'Schedule Version'
                  : 'Publish Version'}
          </Button>
        </DialogActions>
      </Dialog>
      <Dialog open={!!cancelId} onClose={() => setCancelId(null)}>
        <DialogTitle>Cancel Scheduled Change?</DialogTitle>
        <DialogContent>
          The version stays in history with a cancelled status. Active and historical prices are
          preserved.{error && <Alert severity="error">{error}</Alert>}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCancelId(null)}>Keep Change</Button>
          <Button color="error" onClick={cancel}>
            Confirm Cancellation
          </Button>
        </DialogActions>
      </Dialog>
      <PricingHistoryDrawer
        key={historyItem?.id ?? 'closed'}
        open={!!historyItem?.id}
        onClose={() => setHistoryItem(null)}
        item={historyItem}
        data={isDoctor ? doctorHistory.data : { ...data, versions: priceHistory.data || [] }}
        loading={isDoctor ? doctorHistory.isFetching : priceHistory.isFetching}
        error={
          (isDoctor ? doctorHistory.error : priceHistory.error)
            ? ownerErrorMessage(isDoctor ? doctorHistory.error : priceHistory.error)
            : null
        }
      />
      <PricingDetailsDrawer
        open={!!detailsItem?.id}
        onClose={() => setDetailsItem(null)}
        item={detailsItem}
        data={data}
      />
    </DashboardContent>
  );
}
