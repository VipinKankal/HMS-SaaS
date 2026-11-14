import './SubscriptionWorkflow.css';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Grid from '@mui/material/Grid';
import Menu from '@mui/material/Menu';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import Checkbox from '@mui/material/Checkbox';
import MenuItem from '@mui/material/MenuItem';
import TableRow from '@mui/material/TableRow';
import FormGroup from '@mui/material/FormGroup';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import TextField from '@mui/material/TextField';
import IconButton from '@mui/material/IconButton';
import Typography from '@mui/material/Typography';
import CloseIcon from '@mui/icons-material/Close';
import { apiFetch } from 'src/services/apiClient';
import DialogTitle from '@mui/material/DialogTitle';
import MoreVertIcon from '@mui/icons-material/MoreVert';
import DialogContent from '@mui/material/DialogContent';
import DialogActions from '@mui/material/DialogActions';
import { DashboardContent } from 'src/layouts/dashboard';
import { useParams, useNavigate } from 'react-router-dom';
import TableContainer from '@mui/material/TableContainer';
import FormControlLabel from '@mui/material/FormControlLabel';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import DraftsOutlinedIcon from '@mui/icons-material/DraftsOutlined';
import { useRef, useState, useEffect, useLayoutEffect } from 'react';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';
import VisibilityOutlinedIcon from '@mui/icons-material/VisibilityOutlined';
import CheckCircleOutlineIcon from '@mui/icons-material/CheckCircleOutline';
import { SubscriptionTabs } from 'src/roles/super-admin/components/SubscriptionTabs';

const labelColor = (status) =>
  status === 'ACTIVE'
    ? 'success'
    : status === 'EXPIRED' || status === 'INACTIVE'
      ? 'error'
      : status === 'DRAFT'
        ? 'warning'
        : 'default';
const Status = ({ value }) => (
  <Chip size="small" label={String(value).replaceAll('_', ' ')} color={labelColor(value)} />
);
const money = (value) => Math.round((Number(value) || 0) * 100) / 100;
const calculatePlanPricing = ({ monthly, setupFee, discountPercent, taxPercent }) => {
  const basePrice = money(monthly);
  const setup = money(setupFee);
  const discount = money(basePrice * ((Number(discountPercent) || 0) / 100));
  const taxRate = Number(taxPercent) || 0;
  const gst = taxRate ? money(basePrice * taxRate / (100 + taxRate)) : 0;
  return { basePrice, discount, gst, setup, finalPayable: money(basePrice - discount + setup), taxRate };
};
function Shell({ tab, title, children }) {
  return (
    <DashboardContent>
      {!tab.includes('/customer-subscriptions') && <SubscriptionTabs value={tab} />}
      <Box className="subscription-workflow-heading">
        <Typography variant="h4">{title}</Typography>
      </Box>
      {children}
    </DashboardContent>
  );
}
function Kpis({ values }) {
  return (
    <Grid container spacing={2} sx={{ mb: 3 }}>
      {values.map(([title, value]) => (
        <Grid key={title} size={{ xs: 6, lg: 3 }}>
          <Card className="subscription-kpi">
            <Typography variant="body2" color="text.secondary">
              {title}
            </Typography>
            <Typography variant="h4">{value}</Typography>
          </Card>
        </Grid>
      ))}
    </Grid>
  );
}

function PlanActions({ item, busy = false, onDelete, onStatusChange, onView, onEdit }) {
  const [anchorEl, setAnchorEl] = useState(null);
  const open = Boolean(anchorEl);
  return (
    <>
      <IconButton size="small" disabled={busy} onClick={(event) => setAnchorEl(event.currentTarget)} aria-label={`Actions for ${item.name}`}>
        <MoreVertIcon fontSize="small" />
      </IconButton>
      <Menu anchorEl={anchorEl} open={open} onClose={() => setAnchorEl(null)}>
        <MenuItem disabled={busy} onClick={() => { setAnchorEl(null); onView(); }}>View Plan</MenuItem>
        <MenuItem disabled={busy} onClick={() => { setAnchorEl(null); onEdit(); }}>Edit Plan</MenuItem>
        {item.status !== 'ACTIVE' && <MenuItem disabled={busy} onClick={() => { setAnchorEl(null); onStatusChange('ACTIVE'); }}>Activate</MenuItem>}
        {item.status === 'ACTIVE' && <MenuItem disabled={busy} onClick={() => { setAnchorEl(null); onStatusChange('INACTIVE'); }}>Deactivate</MenuItem>}
        {item.status !== 'DRAFT' && <MenuItem disabled={busy} onClick={() => { setAnchorEl(null); onStatusChange('DRAFT'); }}>Move to Draft</MenuItem>}
        <MenuItem disabled={busy} onClick={() => { setAnchorEl(null); onDelete(); }} sx={{ color: 'error.main' }}>
          Remove
        </MenuItem>
      </Menu>
    </>
  );
}

function AddOnActions({ item, busy = false, onDelete, onStatusChange, onView, onEdit }) {
  const [anchorEl, setAnchorEl] = useState(null);
  const close = () => setAnchorEl(null);
  return <>
    <IconButton size="small" disabled={busy} onClick={(event) => setAnchorEl(event.currentTarget)} aria-label={`Actions for ${item.name}`}><MoreVertIcon fontSize="small" /></IconButton>
    <Menu anchorEl={anchorEl} open={Boolean(anchorEl)} onClose={close}>
      <MenuItem disabled={busy} onClick={() => { close(); onView(); }}><VisibilityOutlinedIcon fontSize="small" sx={{ mr: 1 }} />View Details</MenuItem>
      <MenuItem disabled={busy} onClick={() => { close(); onEdit(); }}><EditOutlinedIcon fontSize="small" sx={{ mr: 1 }} />Edit Add-on</MenuItem>
      {item.status === 'ACTIVE' ? <MenuItem disabled={busy} onClick={() => { close(); onStatusChange('INACTIVE'); }}><CheckCircleOutlineIcon fontSize="small" sx={{ mr: 1 }} />Deactivate</MenuItem> : <MenuItem disabled={busy} onClick={() => { close(); onStatusChange('ACTIVE'); }}><CheckCircleOutlineIcon fontSize="small" sx={{ mr: 1 }} />Activate</MenuItem>}
      {item.status !== 'DRAFT' && <MenuItem disabled={busy} onClick={() => { close(); onStatusChange('DRAFT'); }}><DraftsOutlinedIcon fontSize="small" sx={{ mr: 1 }} />Move to Draft</MenuItem>}
      <MenuItem disabled={busy} sx={{ color: 'error.main' }} onClick={() => { close(); onDelete(); }}><DeleteOutlineIcon fontSize="small" sx={{ mr: 1 }} />Remove Add-on</MenuItem>
    </Menu>
  </>;
}

function DetailsCard({ item, addOn }) {
  const cycle = item.billingCycle || item.billing || 'MONTHLY';
  const duration = item.durationMonths || item.customDurationMonths;
  const discount = Number(item.discountAmount || 0);
  const gst = Number(item.gstAmount || 0);
  const setup = Number(item.setupFee || 0);
  const monthly = Number(item.monthlyEquivalent || 0);
  return <Box sx={{ width: '100%', display: 'grid', gridTemplateColumns: { xs: '1fr', sm: '1fr 1fr' }, columnGap: 2, rowGap: 1.5 }}>
    <Box sx={{ gridColumn: '1 / -1', display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 0.5 }}>
      <Typography variant="overline" color="text.secondary">{addOn ? 'ADD-ON PREVIEW' : 'SUBSCRIPTION PREVIEW'}</Typography>
      <Status value={item.status} />
    </Box>
    <Box sx={{ gridColumn: '1 / -1' }}><Typography variant="body2" color="text.secondary">{item.description || 'No description provided.'}</Typography></Box>
    <Box sx={{ display: 'flex', alignItems: 'baseline', gap: 1 }}>
      <Typography variant="h4">₹{Number(item.price || 0).toFixed(2)}</Typography>
      {discount > 0 && <Typography variant="body2" color="success.main">−₹{discount.toFixed(2)}</Typography>}
    </Box>
    <Box><Typography variant="body2" color="text.secondary">Price includes GST{Number(item.taxPercent || 0) > 0 ? ` (${item.taxPercent}%)` : ''} · {cycle}</Typography></Box>
    <Box sx={{ gridColumn: '1 / -1', borderTop: 1, borderColor: 'divider', pt: 1.25, display: 'grid', gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, 1fr)' }, gap: 0.75 }}>
      {gst > 0 && <Typography variant="body2">GST ({item.taxPercent}%): ₹{gst.toFixed(2)}</Typography>}
      {setup > 0 && <Typography variant="body2">Setup Fee: ₹{setup.toFixed(2)}</Typography>}
      <Typography variant="subtitle2">Total Payable: ₹{Number(item.finalPayable ?? item.totalPayable ?? item.price ?? 0).toFixed(2)}</Typography>
      {monthly > 0 && duration > 1 && <Typography variant="body2" color="text.secondary">Monthly Equivalent: ₹{monthly.toFixed(2)}</Typography>}
    </Box>
    <Box sx={{ gridColumn: '1 / -1', display: 'flex', flexWrap: 'wrap', gap: 0.75 }}>
      <Chip size="small" variant="outlined" label={addOn ? item.category : item.category || 'STANDARD'} />
      <Chip size="small" variant="outlined" label={item.planCategory || 'STANDARD'} />
      <Chip size="small" variant="outlined" label={cycle} />
      {addOn && <Chip size="small" variant="outlined" label={item.pricingType || 'RECURRING'} />}
      {cycle === 'CUSTOM' && duration > 0 && <Chip size="small" variant="outlined" label={`${duration} months`} />}
    </Box>
    {addOn ? <Box sx={{ gridColumn: '1 / -1', borderTop: 1, borderColor: 'divider', pt: 1.25 }}><Typography variant="subtitle2">Entitlement</Typography><Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>{item.entitlementQuantity ? `${item.entitlementQuantity} ${item.entitlementUnit || ''}` : item.entitlement || '—'}</Typography></Box> : <Box sx={{ gridColumn: '1 / -1', borderTop: 1, borderColor: 'divider', pt: 1.25 }}><Typography variant="subtitle2">Usage Limits</Typography><Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr 1fr', sm: 'repeat(4, 1fr)' }, gap: 1, mt: 0.75 }}><Typography variant="body2" color="text.secondary">Monthly visits<br /><b>{item.monthlyVisitLimit ?? 'Unlimited'}</b></Typography><Typography variant="body2" color="text.secondary">Yearly visits<br /><b>{item.yearlyVisitLimit ?? 'Unlimited'}</b></Typography><Typography variant="body2" color="text.secondary">Users<br /><b>{item.userLimit ?? 'Unlimited'}</b></Typography><Typography variant="body2" color="text.secondary">Storage<br /><b>{item.storageLimitGb ?? 0} GB</b></Typography></Box><Typography variant="subtitle2" sx={{ mt: 1.5 }}>Included Modules ({(item.modules || []).length})</Typography><Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.5, mt: 0.75 }}>{(item.modules || []).map((module) => <Chip key={module} size="small" label={module.replaceAll('_', ' ')} />)}</Box></Box>}
  </Box>;
}

function CatalogPage({ addOn = false }) {
  const navigate = useNavigate();
  const [backendPlans, setBackendPlans] = useState(null);
  const [loadError, setLoadError] = useState('');
  const [actionError, setActionError] = useState('');
  const [loading, setLoading] = useState(true);
  const [actionBusyId, setActionBusyId] = useState(null);
  const [refreshKey, setRefreshKey] = useState(0);
  const [viewPlan, setViewPlan] = useState(null);
  const openDetails = async (item) => {
    setViewPlan({ ...item, loading: true });
    try {
      const response = await apiFetch(`${addOn ? '/api/v1/add-ons' : '/api/v1/plans'}/${item.id}`);
      const body = await response.json().catch(() => ({}));
      if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to load details.');
      setViewPlan(body.data);
    } catch (error) {
      setLoadError(error.message);
      setViewPlan(null);
    }
  };
  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadError('');
    apiFetch(`${addOn ? '/api/v1/add-ons' : '/api/v1/plans'}?size=100`).then(async (response) => {
      const body = await response.json();
      if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to load plans');
      if (active) setBackendPlans(body.data?.content || []);
    }).catch((error) => { if (active) setLoadError(error.message); }).finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [addOn, refreshKey]);
  const list = backendPlans || [];
  const [query, setQuery] = useState('');
  const rows = list.filter((item) =>
    `${item.name} ${item.code}`.toLowerCase().includes(query.toLowerCase())
  );
  const path = addOn ? '/super-admin/plans/add-ons/create' : '/super-admin/plans/standard/create';
  const runMutation = async (id, operation) => {
    if (actionBusyId) return;
    setActionBusyId(id);
    setActionError('');
    try {
      await operation();
      setRefreshKey((value) => value + 1);
    } catch (error) {
      setActionError(error.message || 'Unable to update catalog item.');
    } finally {
      setActionBusyId(null);
    }
  };
  return (
    <Shell
      tab={addOn ? '/super-admin/plans/add-ons' : '/super-admin/plans/standard'}
      title={addOn ? 'Add-on Plans' : 'Standard Plans'}
    >
      {actionError && <Typography color="error" sx={{ mb: 2 }}>{actionError}</Typography>}
      <Kpis
        values={
          addOn
            ? [
                ['Total Add-ons', list.length],
                ['Active', list.filter((item) => item.status === 'ACTIVE').length],
                ['Inactive', list.filter((item) => item.status === 'INACTIVE').length],
                [
                  'Assigned',
                    0,
                ],
              ]
            : [
                ['Total Plans', list.length],
                ['Active', list.filter((item) => item.status === 'ACTIVE').length],
                ['Draft', list.filter((item) => item.status === 'DRAFT').length],
                ['Inactive', list.filter((item) => item.status === 'INACTIVE').length],
              ]
        }
      />
      <Card>
        <Box className="subscription-toolbar">
          <TextField
            size="small"
            placeholder={`Search ${addOn ? 'add-on' : 'plan'}...`}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
          <Button variant="contained" color="inherit" onClick={() => navigate(path)}>
            Create {addOn ? 'Add-on' : 'Plan'}
          </Button>
        </Box>
        {loading && <Typography sx={{ p: 3 }}>Loading {addOn ? 'add-ons' : 'plans'}...</Typography>}
        {!loading && loadError && <Box sx={{ p: 3 }}><Typography color="error">{loadError}</Typography><Button sx={{ mt: 1 }} onClick={() => setRefreshKey((value) => value + 1)}>Retry</Button></Box>}
        {!loading && !loadError && !rows.length && <Typography sx={{ p: 3 }}>No {addOn ? 'add-ons' : 'plans'} found.</Typography>}
        {!loading && !loadError && rows.length > 0 && <TableContainer>
          <MinimalsTable showSearch={false} className={addOn ? undefined : 'standard-plans-table'}>
            <TableHead>
              <TableRow>
                {(addOn
                  ? [
                      'Add-on Name',
                      'Code',
                      'Category',
                      'Entitlement',
                      'Price',
                      'Billing Type',
                      'Status',
                      'Actions',
                    ]
                  : [
                      'Plan Name / Code',
                      'Billing Cycle',
                      'Plan Price',
                      'Monthly Eq.',
                      'Payable',
                      'Visits',
                      'Users',
                      'Modules',
                      'Status',
                      'Actions',
                    ]
                ).map((label) => (
                  <TableCell key={label}>{label}</TableCell>
                ))}
              </TableRow>
            </TableHead>
            <TableBody>
              {rows.map((item) => (
                <TableRow hover key={item.id}>
                  {addOn ? (
                    <>
                      <TableCell>{item.name}</TableCell>
                      <TableCell>{item.code}</TableCell>
                      <TableCell>{item.category}</TableCell>
                      <TableCell>{item.entitlement}</TableCell>
                      <TableCell>₹{item.price}</TableCell>
                      <TableCell>{item.billing}</TableCell>
                    </>
                  ) : (
                    <>
                      <TableCell><Typography variant="subtitle2" fontWeight={700}>{item.name}</Typography><Typography variant="caption" color="text.secondary">{item.code}</Typography></TableCell>
                      <TableCell>{item.billingCycle || 'MONTHLY'}{item.durationMonths > 1 ? ` (${item.durationMonths}m)` : ''}</TableCell>
                      <TableCell>₹{item.price ?? '-'}</TableCell>
                      <TableCell>₹{item.monthlyEquivalent ?? item.price ?? '-'}</TableCell>
                      <TableCell>₹{item.finalPayable ?? item.price ?? '-'}</TableCell>
                      <TableCell>{item.visits ?? item.monthlyVisitLimit ?? '-'}</TableCell>
                      <TableCell>{item.users ?? item.userLimit ?? '-'}</TableCell>
                      <TableCell>{(item.modules || []).length}</TableCell>
                    </>
                  )}
                  <TableCell>
                    <Status value={item.status} />
                  </TableCell>
                  <TableCell>
                    {addOn ? (
                      <AddOnActions
                        item={item}
                        busy={actionBusyId === item.id}
                        onView={() => openDetails(item)}
                        onEdit={() => navigate(`/super-admin/plans/add-ons/edit/${item.id}`)}
                        onStatusChange={(status) => runMutation(item.id, async () => {
                          const response = await apiFetch(`/api/v1/add-ons/${item.id}`, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ ...item, status, planCategory: item.planCategory || 'STANDARD', description: item.description || null, pricingType: item.pricingType || 'RECURRING', customDurationMonths: item.customDurationMonths || null, setupFee: item.setupFee ?? null, discountPercent: item.discountPercent ?? null, taxPercent: item.taxPercent ?? null, entitlementQuantity: item.entitlementQuantity ?? null, entitlementUnit: item.entitlementUnit || null }) });
                          const body = await response.json().catch(() => ({}));
                          if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to update add-on status.');
                        })}
                        onDelete={async () => {
                          if (!window.confirm(`Remove ${item.name}?`)) return;
                          await runMutation(item.id, async () => {
                            const response = await apiFetch(`/api/v1/add-ons/${item.id}`, { method: 'DELETE' });
                            const body = await response.json().catch(() => ({}));
                            if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to remove add-on.');
                          });
                        }}
                      />
                    ) : (
                      <PlanActions
                        item={item}
                        busy={actionBusyId === item.id}
                        onView={() => openDetails(item)}
                        onEdit={() => navigate(`/super-admin/plans/standard/edit/${item.id}`)}
                        onStatusChange={(status) => runMutation(item.id, async () => {
                          const response = await apiFetch(`/api/v1/plans/${item.id}`, {
                            method: 'PUT',
                            headers: { 'Content-Type': 'application/json' },
                              body: JSON.stringify({
                                name: item.name,
                              code: item.code,
                              description: item.description || null,
                              billingCycle: item.billingCycle || 'MONTHLY',
                              durationMonths: item.durationMonths || (item.billingCycle === 'YEARLY' ? 12 : item.billingCycle === 'QUARTERLY' ? 3 : 1),
                              price: Number(item.price),
                              yearlyPrice: item.yearlyPrice == null ? null : Number(item.yearlyPrice),
                              currencyCode: item.currencyCode || 'INR',
                              trialDays: item.trialDays || 0,
                              monthlyVisitLimit: item.monthlyVisitLimit ?? null,
                              userLimit: item.userLimit ?? null,
                              status,
                              modules: item.modules || [],
                              category: item.category || 'STANDARD',
                              setupFee: item.setupFee ?? null,
                              discountPercent: item.discountPercent ?? null,
                              taxPercent: item.taxPercent ?? null,
                              gracePeriodDays: item.gracePeriodDays || 0,
                              yearlyVisitLimit: item.yearlyVisitLimit ?? null,
                              storageLimitGb: item.storageLimitGb || 1,
                            }),
                          });
                          const body = await response.json().catch(() => ({}));
                          if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to update plan status.');
                        })}
                        onDelete={async () => {
                          if (!window.confirm(`Remove ${item.name}?`)) return;
                          await runMutation(item.id, async () => {
                            const response = await apiFetch(`/api/v1/plans/${item.id}`, { method: 'DELETE' });
                            const body = await response.json().catch(() => ({}));
                            if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to remove plan.');
                          });
                        }}
                      />
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </MinimalsTable>
        </TableContainer>
        }
      </Card>
      <Dialog open={Boolean(viewPlan)} onClose={() => setViewPlan(null)} fullWidth maxWidth="md" PaperProps={{ sx: { width: '95vw', maxWidth: 700, m: 1 } }}>
        <DialogTitle sx={{ px: 3, pt: 2.5, pb: 1.5, display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 2 }}>
          <Box sx={{ minWidth: 0 }}><Typography variant="h6" noWrap>{viewPlan?.name || 'Details'}</Typography><Typography variant="caption" color="text.secondary" noWrap>{viewPlan?.code || ''}</Typography></Box>
          <IconButton aria-label="Close details" onClick={() => setViewPlan(null)} size="small"><CloseIcon /></IconButton>
        </DialogTitle>
        <DialogContent dividers sx={{ px: 3, py: 2.5 }}>
          {viewPlan?.loading ? <Typography>Loading details…</Typography> : viewPlan && <DetailsCard item={viewPlan} addOn={addOn} />}
        </DialogContent>
        {viewPlan && !viewPlan.loading && <DialogActions sx={{ px: 3, py: 2, justifyContent: 'flex-end', gap: 1 }}><Button onClick={() => setViewPlan(null)}>Close</Button><Button variant="contained" onClick={() => { const id = viewPlan.id; setViewPlan(null); navigate(addOn ? `/super-admin/plans/add-ons/edit/${id}` : `/super-admin/plans/standard/edit/${id}`); }}>Edit {addOn ? 'Add-on' : 'Plan'}</Button></DialogActions>}
      </Dialog>
    </Shell>
  );
}

function FormPage({ addOn = false }) {
  const navigate = useNavigate();
  const { planId } = useParams();
  const editing = Boolean(planId);
  const formCardRef = useRef(null);
  const [previewTop, setPreviewTop] = useState(null);
  const [previewLeft, setPreviewLeft] = useState(null);
  const [planModules, setPlanModules] = useState([]);
  const [moduleCatalog, setModuleCatalog] = useState([]);
  const [moduleInputError, setModuleInputError] = useState('');
  const [moduleSaving, setModuleSaving] = useState(false);
  const [form, setForm] = useState({
    name: '',
    code: '',
    price: '',
    category: 'STANDARD',
    addOnCategory: 'Visits',
    billing: 'MONTHLY',
    durationMonths: 1,
    billingCycle: 'MONTHLY',
    status: 'DRAFT',
    modules: [],
    entitlement: '',
    entitlementQuantity: '', entitlementUnit: '', pricingType: 'RECURRING',
    monthly: '', yearly: '', visits: '', yearlyVisits: '', users: '', storage: '1',
    unlimitedUsers: false, unlimitedMonthly: false, unlimitedYearly: false,
    setupFee: '', discountPercent: '', taxPercent: '', gracePeriodDays: '', description: '',
    includedModule: '',
  });
  const [error, setError] = useState('');
  const [moduleSuccess, setModuleSuccess] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [saving, setSaving] = useState(false);
  useEffect(() => {
    if (addOn) return undefined;
    apiFetch('/api/v1/features?status=ACTIVE&size=100').then(async (response) => {
      const body = await response.json();
      if (!response.ok) throw new Error(body.message || 'Unable to load modules.');
      const catalog = body.data?.content || [];
      setModuleCatalog(catalog);
      setPlanModules(catalog.map((item) => item.code));
    }).catch((loadError) => setError(loadError.message));
    return undefined;
  }, [addOn]);
  const addIncludedModule = async () => {
    const value = form.includedModule.trim();
    if (!value) return;
    const code = value.toUpperCase().replaceAll(' ', '_');
    const existing = moduleCatalog.find((item) => item.code === code || item.name.toLowerCase() === value.toLowerCase());
    if (existing) {
      if (form.modules.includes(existing.code)) {
        setModuleInputError('Module is already selected.');
      } else {
        setModuleInputError('');
        setForm((current) => ({ ...current, modules: [...current.modules, existing.code], includedModule: '' }));
      }
      return;
    }
    await createIncludedModule();
  };
  const createIncludedModule = async () => {
    const name = form.includedModule.trim();
    if (!name) return;
    setModuleSaving(true);
    setModuleInputError('');
    setModuleSuccess('');
    try {
      const response = await apiFetch('/api/v1/features', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name, description: `${name} module`, category: 'SUBSCRIPTION', status: 'ACTIVE' }),
      });
      const body = await response.json();
      if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to create module.');
      const created = body.data;
      setModuleCatalog((items) => [...items, created]);
      setPlanModules((items) => [...items, created.code]);
      setForm((current) => ({ ...current, modules: current.modules.includes(created.code) ? current.modules : [...current.modules, created.code], includedModule: '' }));
      setModuleSuccess('Module created and selected.');
    } catch (moduleError) {
      setModuleInputError(moduleError.message);
    } finally {
      setModuleSaving(false);
    }
  };
  useLayoutEffect(() => {
    if (!formCardRef.current) return undefined;
    const alignPreview = () => {
      if (window.innerWidth <= 900) {
        setPreviewTop(null);
        setPreviewLeft(null);
        return;
      }
      const formRect = formCardRef.current.getBoundingClientRect();
      setPreviewTop(formRect.top);
      setPreviewLeft(formRect.right + 24);
    };
    const frame = window.requestAnimationFrame(alignPreview);
    window.addEventListener('resize', alignPreview);
    return () => {
      window.cancelAnimationFrame(frame);
      window.removeEventListener('resize', alignPreview);
    };
  }, [addOn]);
  useEffect(() => {
    if (!editing) return undefined;
    apiFetch(`/${addOn ? 'api/v1/add-ons' : 'api/v1/plans'}/${planId}`).then(async (response) => {
      const body = await response.json();
      if (!response.ok) throw new Error(body.message || 'Unable to load plan.');
      const plan = body.data;
      setForm((current) => ({
        ...current,
        name: plan.name || '', code: plan.code || '', description: plan.description || '',
        status: plan.status || 'DRAFT', modules: plan.modules || [],
        monthly: plan.price ?? '', yearly: plan.yearlyPrice ?? '',
        visits: plan.monthlyVisitLimit ?? '', users: plan.userLimit ?? '',
        yearlyVisits: plan.yearlyVisitLimit ?? '', storage: plan.storageLimitGb ?? '',
        category: plan.category || 'STANDARD', billing: plan.billingCycle || 'MONTHLY', durationMonths: plan.durationMonths || 1,
        setupFee: plan.setupFee ?? '', discountPercent: plan.discountPercent ?? '',
        taxPercent: plan.taxPercent ?? '', gracePeriodDays: plan.gracePeriodDays ?? '',
        ...(addOn ? { addOnCategory: plan.category || 'Visits', category: plan.planCategory || 'STANDARD', entitlement: plan.entitlement || '', price: plan.price ?? '', billingCycle: plan.billing || 'MONTHLY', pricingType: plan.pricingType || 'RECURRING', durationMonths: plan.customDurationMonths || 1, entitlementQuantity: plan.entitlementQuantity ?? '', entitlementUnit: plan.entitlementUnit || '' } : {}),
      }));
    }).catch((loadError) => setError(loadError.message));
    return undefined;
  }, [addOn, editing, planId]);
  const change = (key) => (event) => setForm((current) => ({ ...current, [key]: event.target.value }));
  const save = async (saveAsDraft = false) => {
    const errors = {};
    const numeric = (key, label, min = 0, max = Number.POSITIVE_INFINITY, integer = false) => {
      if (form[key] === '') return;
      const value = Number(form[key]);
      if (!Number.isFinite(value) || value < min || value > max || (integer && !Number.isInteger(value))) errors[key] = `${label} must be between ${min} and ${max === Number.POSITIVE_INFINITY ? 'a valid limit' : max}.`;
    };
    numeric('price', 'Add-on price');
    numeric('monthly', 'Plan price');
    numeric('setupFee', 'Setup fee');
    numeric('discountPercent', 'Discount', 0, 100);
    numeric('taxPercent', 'GST / Tax', 0, 100);
    numeric('visits', 'Monthly visits', 0, Number.POSITIVE_INFINITY, true);
    numeric('yearlyVisits', 'Yearly visits', 0, Number.POSITIVE_INFINITY, true);
    numeric('users', 'Users capacity', 0, Number.POSITIVE_INFINITY, true);
    numeric('storage', 'Storage limit', 1, Number.POSITIVE_INFINITY, true);
    numeric('gracePeriodDays', 'Grace period', 0, Number.POSITIVE_INFINITY, true);
    numeric('entitlementQuantity', 'Entitlement quantity', 0, Number.POSITIVE_INFINITY, true);
    if ((addOn ? form.billingCycle : form.billing) === 'CUSTOM') numeric('durationMonths', 'Duration', 1, Number.POSITIVE_INFINITY, true);
    setFieldErrors(errors);
    if (Object.keys(errors).length) return;
    const required = addOn
      ? [form.name, form.price, form.entitlement]
      : [form.name, form.description, form.monthly, form.storage];
    if (required.some((item) => item === '' || item === null || item === undefined) || (!addOn && !form.modules.length)) {
      setError('Complete all required fields before saving.');
      return;
    }
    if (addOn) {
      setSaving(true);
      try {
        const response = await apiFetch(editing ? `/api/v1/add-ons/${planId}` : '/api/v1/add-ons', {
          method: editing ? 'PUT' : 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            name: form.name,
            category: form.addOnCategory,
            entitlement: form.entitlement,
            planCategory: form.category,
            description: form.description || null,
            pricingType: form.pricingType,
            customDurationMonths: form.billingCycle === 'CUSTOM' ? Number(form.durationMonths) : null,
            setupFee: form.setupFee === '' ? null : Number(form.setupFee),
            discountPercent: form.discountPercent === '' ? null : Number(form.discountPercent),
            taxPercent: form.taxPercent === '' ? null : Number(form.taxPercent),
            entitlementQuantity: form.entitlementQuantity === '' ? null : Number(form.entitlementQuantity),
            entitlementUnit: form.entitlementUnit || null,
            price: Number(form.price),
            billing: form.billingCycle,
            status: saveAsDraft ? 'DRAFT' : form.status,
            eligiblePlanCodes: [],
          }),
        });
        const body = await response.json();
        if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to create add-on.');
      } catch (saveError) {
        setError(saveError.message);
        setSaving(false);
        return;
      }
      setSaving(false);
    } else {
      setSaving(true);
      try {
        const response = await apiFetch(editing ? `/api/v1/plans/${planId}` : '/api/v1/plans', {
          method: editing ? 'PUT' : 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            name: form.name,
            code: form.code,
            description: form.description || null,
            billingCycle: form.billing,
            durationMonths: form.billing === 'CUSTOM' ? Number(form.durationMonths) : (form.billing === 'YEARLY' ? 12 : 1),
            price: Number(form.monthly),
            yearlyPrice: form.yearly === '' ? null : Number(form.yearly),
            currencyCode: 'INR',
            trialDays: 0,
            monthlyVisitLimit: form.unlimitedMonthly ? null : Number(form.visits),
            yearlyVisitLimit: form.unlimitedYearly ? null : Number(form.yearlyVisits),
            userLimit: form.unlimitedUsers ? null : Number(form.users),
            storageLimitGb: Number(form.storage),
            category: form.category,
            setupFee: form.setupFee === '' ? null : Number(form.setupFee),
            discountPercent: form.discountPercent === '' ? null : Number(form.discountPercent),
            taxPercent: form.taxPercent === '' ? null : Number(form.taxPercent),
            gracePeriodDays: form.gracePeriodDays === '' ? 0 : Number(form.gracePeriodDays),
            status: saveAsDraft ? 'DRAFT' : form.status,
            modules: form.modules,
          }),
        });
        const body = await response.json();
        if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to create plan.');
      } catch (saveError) {
        setError(saveError.message);
        setSaving(false);
        return;
      }
      setSaving(false);
    }
    navigate(addOn ? '/super-admin/plans/add-ons' : '/super-admin/plans/standard');
  };
  const pricing = calculatePlanPricing({
    monthly: form.monthly,
    setupFee: form.setupFee,
    discountPercent: form.discountPercent,
    taxPercent: form.taxPercent,
  });
  const enteredModule = form.includedModule.trim();
  return (
    <Shell
      tab={addOn ? '/super-admin/plans/add-ons' : '/super-admin/plans/standard'}
      title={addOn ? (editing ? 'Edit Add-on Plan' : 'Create Add-on Plan') : editing ? 'Edit Standard Plan' : 'Create Standard Plan'}
      showReset={false}
    >
      <Box className={addOn ? 'plan-builder-layout add-on-plan-builder-layout' : 'plan-builder-layout'}>
      <Card ref={formCardRef} className="subscription-form">
        <Typography color="error">{error}</Typography>
        <Typography className="plan-section-title" variant="subtitle1">{addOn ? 'Basic Add-on Information' : 'Basic Plan Information'}</Typography>
        <TextField
          required
          label={addOn ? 'Add-on Name' : 'Plan Name'}
          value={form.name}
          onChange={change('name')}
        />
        {addOn ? (
          <>
            <TextField
              select
              required
              label="Category"
              value={form.addOnCategory}
              onChange={change('addOnCategory')}
            >
              {['Visits', 'Users', 'Storage', 'Modules'].map((item) => (
                <MenuItem key={item} value={item}>
                  {item}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              select required label="Plan Category" value={form.category} onChange={change('category')}
            >
              {['STANDARD', 'CUSTOM', 'ENTERPRISE'].map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}
            </TextField>
            <TextField
              required
              multiline
              minRows={3}
              label="Plan Description"
              value={form.description}
              onChange={change('description')}
              sx={{ gridColumn: '1 / -1' }}
            />
            <TextField
              required
              type="number"
              label="Price (₹)"
              value={form.price}
              onChange={change('price')}
              error={Boolean(fieldErrors.price)}
              helperText={fieldErrors.price}
            />
            <TextField
              required
              label="Entitlement"
              placeholder="e.g. 1,000 visits"
              value={form.entitlement}
              onChange={change('entitlement')}
            />
              <TextField
              select
              label="Pricing Type"
              value={form.pricingType}
              onChange={change('pricingType')}
            >
              <MenuItem value="RECURRING">Recurring</MenuItem>
              <MenuItem value="ONE_TIME">One-time</MenuItem>
            </TextField>
            <TextField select required label="Billing Cycle" value={form.billingCycle} onChange={change('billingCycle')}>
              {['MONTHLY', 'YEARLY', 'CUSTOM'].map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}
            </TextField>
            {form.billingCycle === 'CUSTOM' && <TextField required type="number" label="Duration (Months)" value={form.durationMonths} onChange={change('durationMonths')} error={Boolean(fieldErrors.durationMonths)} helperText={fieldErrors.durationMonths} />}
            <Typography className="plan-section-title" variant="subtitle1">Pricing &amp; Billing</Typography>
            <TextField type="number" label="Setup Fee (₹)" value={form.setupFee} onChange={change('setupFee')} />
            <TextField type="number" label="Discount (%)" value={form.discountPercent} onChange={change('discountPercent')} />
            <TextField type="number" label="GST / Tax (%)" value={form.taxPercent} onChange={change('taxPercent')} />
            <Typography className="plan-section-title" variant="subtitle1">Add-on Configuration</Typography>
            <TextField type="number" label="Entitlement Quantity" value={form.entitlementQuantity} onChange={change('entitlementQuantity')} error={Boolean(fieldErrors.entitlementQuantity)} helperText={fieldErrors.entitlementQuantity} />
            <TextField label="Entitlement Unit" value={form.entitlementUnit} onChange={change('entitlementUnit')} placeholder="visits, users, GB, modules" />
          </>
        ) : (
          <>
            <TextField select required label="Plan Category" value={form.category} onChange={change('category')}>
              {['STANDARD', 'CUSTOM', 'ENTERPRISE'].map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}
            </TextField>
            <TextField select required label="Plan Status" value={form.status} onChange={change('status')}>
              {['DRAFT', 'ACTIVE', 'INACTIVE'].map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}
            </TextField>
            <TextField required multiline minRows={3} label="Plan Description" value={form.description} onChange={change('description')} sx={{ gridColumn: '1 / -1' }} />
            <Typography className="plan-section-title" variant="subtitle1">Pricing &amp; Billing</Typography>
            <TextField
              required
              type="number"
              label="Plan Price (₹)"
              value={form.monthly}
              onChange={change('monthly')}
              error={Boolean(fieldErrors.monthly)}
              helperText={fieldErrors.monthly}
            />
            <Typography className="plan-section-title" variant="subtitle1">Usage Limits</Typography>
            <TextField type="number" label="Monthly Visits" value={form.visits} disabled={form.unlimitedMonthly} onChange={change('visits')} error={Boolean(fieldErrors.visits)} helperText={fieldErrors.visits} />
            <TextField type="number" label="Yearly Visits" value={form.yearlyVisits} disabled={form.unlimitedYearly} onChange={change('yearlyVisits')} error={Boolean(fieldErrors.yearlyVisits)} helperText={fieldErrors.yearlyVisits} />
            <TextField
              type="number"
              label="Users Capacity"
              value={form.users}
              disabled={form.unlimitedUsers}
              onChange={change('users')}
              error={Boolean(fieldErrors.users)}
              helperText={fieldErrors.users}
            />
            <TextField required type="number" label="Storage Limit (GB)" value={form.storage} onChange={change('storage')} error={Boolean(fieldErrors.storage)} helperText={fieldErrors.storage} />
            <TextField type="number" label="Setup Fee (₹)" value={form.setupFee} onChange={change('setupFee')} error={Boolean(fieldErrors.setupFee)} helperText={fieldErrors.setupFee} />
            <TextField type="number" label="Discount (%)" value={form.discountPercent} onChange={change('discountPercent')} error={Boolean(fieldErrors.discountPercent)} helperText={fieldErrors.discountPercent} />
            <TextField type="number" label="GST / Tax (%)" value={form.taxPercent} onChange={change('taxPercent')} error={Boolean(fieldErrors.taxPercent)} helperText={fieldErrors.taxPercent} />
            <TextField type="number" label="Grace Period (Days)" value={form.gracePeriodDays} onChange={change('gracePeriodDays')} error={Boolean(fieldErrors.gracePeriodDays)} helperText={fieldErrors.gracePeriodDays} />
            <TextField select label="Billing Cycle" value={form.billing} onChange={change('billing')}>
              {['MONTHLY', 'YEARLY', 'CUSTOM'].map((item) => <MenuItem key={item} value={item}>{item}</MenuItem>)}
            </TextField>
            {form.billing === 'CUSTOM' && <TextField required type="number" label="Duration (Months)" value={form.durationMonths} onChange={change('durationMonths')} error={Boolean(fieldErrors.durationMonths)} helperText={fieldErrors.durationMonths} />}
            <Typography className="plan-section-title" variant="subtitle1">Module Access</Typography>
            <Box sx={{ gridColumn: '1 / -1' }}>
              <Typography variant="subtitle2">Included Modules ({form.modules.length}/{planModules.length}) *</Typography>
              {moduleSuccess && <Typography color="success.main" variant="caption">{moduleSuccess}</Typography>}
              <Button type="button" size="small" onClick={() => setForm((current) => ({ ...current, modules: planModules.slice() }))}>Select All</Button>
              <Button type="button" size="small" onClick={() => setForm((current) => ({ ...current, modules: [] }))}>Deselect All</Button>
              <Box sx={{ display: 'flex', gap: 1, mt: 1, mb: 1 }}>
                <TextField size="small" fullWidth label="Add Included Module" value={form.includedModule} onChange={(event) => { setModuleInputError(''); setModuleSuccess(''); change('includedModule')(event); }} inputProps={{ list: 'plan-module-suggestions' }} error={Boolean(moduleInputError)} helperText={moduleInputError} />
                <datalist id="plan-module-suggestions">{moduleCatalog.map((item) => <option key={item.id} value={item.code}>{item.name}</option>)}</datalist>
                <Button type="button" variant="outlined" disabled={!enteredModule || moduleSaving} onClick={addIncludedModule}>{moduleSaving ? 'Adding…' : 'Add'}</Button>
              </Box>
              <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 0.75, mb: 1 }}>
                {form.modules.map((code) => <Chip key={code} size="small" label={moduleCatalog.find((item) => item.code === code)?.name || code} onDelete={() => setForm((current) => ({ ...current, modules: current.modules.filter((item) => item !== code) }))} />)}
              </Box>
              <FormGroup className="plan-module-grid">
              {moduleCatalog.map((item) => (
                <FormControlLabel key={item.id} control={<Checkbox checked={form.modules.includes(item.code)} onChange={() => setForm((current) => ({ ...current, modules: current.modules.includes(item.code) ? current.modules.filter((value) => value !== item.code) : [...current.modules, item.code] }))} />} label={item.name} />
              ))}
              </FormGroup>
            </Box>
          </>
        )}
        {addOn && <TextField select label="Status" value={form.status} onChange={change('status')}>
          <MenuItem value="DRAFT">Draft</MenuItem>
          <MenuItem value="ACTIVE">Active</MenuItem>
          <MenuItem value="INACTIVE">Inactive</MenuItem>
        </TextField>}
        <Box className="form-actions">
          <Button onClick={() => navigate(-1)}>Cancel</Button>
          {!addOn && <Button type="button" onClick={() => save(true)} disabled={saving}>Save Draft</Button>}
          <Button type="button" variant="contained" onClick={save} disabled={saving}>
            {addOn ? 'Create Add-on' : editing ? 'Save Changes' : 'Create Plan'}
          </Button>
        </Box>
      </Card>
      <Box
        className="subscription-preview-wrapper"
        style={previewTop === null || previewLeft === null ? undefined : {
          top: `${previewTop}px`,
          left: `${previewLeft}px`,
          right: 'auto',
        }}
      >
        <Card className="subscription-preview">
        <Box className="subscription-preview-title-row"><Typography variant="overline" color="text.secondary">{addOn ? 'ADD-ON PREVIEW' : 'SUBSCRIPTION PREVIEW'}</Typography><Status value={form.status} /></Box>
        <Box className="subscription-preview-head">
          <Box>
            <Typography variant="h5">{form.name || (addOn ? 'Add-on preview' : 'Professional Plan')}</Typography>
            {!addOn && form.code && <Typography variant="caption" color="text.secondary">{form.code}</Typography>}
            <Typography variant="body2" color="text.secondary">{form.description || 'Enter a description to preview it here.'}</Typography>
          </Box>
        </Box>
        <Box className="subscription-preview-price">
          <Typography variant="h3">{addOn ? (form.price ? `₹${form.price}` : '₹0.00') : `₹${pricing.basePrice.toFixed(2)}`}</Typography>
          {pricing.discount > 0 && !addOn && <Typography className="subscription-preview-discount" variant="body2">−₹{pricing.discount.toFixed(2)}</Typography>}
        </Box>
        <Box className="subscription-preview-pricing-summary">
          <Typography variant="body2" color="text.secondary">Base Price + {pricing.taxRate > 0 ? `GST (${pricing.taxRate}%)` : 'Tax'} · {form.billing}</Typography>
          {pricing.gst > 0 && <Box><Typography variant="caption" color="text.secondary">GST ({pricing.taxRate}%)</Typography><Typography variant="body2">₹{pricing.gst.toFixed(2)}</Typography></Box>}
          {pricing.setup > 0 && <Box><Typography variant="caption" color="text.secondary">Setup Fee</Typography><Typography variant="body2">₹{pricing.setup.toFixed(2)}</Typography></Box>}
          <Box className="subscription-preview-total"><Typography variant="caption" color="text.secondary">Final payable</Typography><Typography variant="subtitle2">₹{pricing.finalPayable.toFixed(2)}</Typography></Box>
        </Box>
        <Box className="subscription-preview-tags">
          <Chip size="small" variant="outlined" label={addOn ? form.addOnCategory : form.category} />
          <Chip size="small" variant="outlined" label={addOn ? form.billingCycle : form.billing} />
          {addOn && <Chip size="small" variant="outlined" label={form.category} />}
        </Box>
        <Typography variant="subtitle2" sx={{ mt: 2 }}>Usage Limits</Typography>
        <Box className="subscription-preview-meta">
        {addOn ? <Box><Typography variant="caption" color="text.secondary">Entitlement</Typography><Typography variant="subtitle2">{form.entitlementQuantity ? `${form.entitlementQuantity} ${form.entitlementUnit || ''}` : form.entitlement || '—'}</Typography></Box> : <><Box><Typography variant="caption" color="text.secondary">Monthly visits</Typography><Typography variant="subtitle2">{form.unlimitedMonthly ? 'Unlimited' : form.visits || '0'}</Typography></Box>{Number(form.yearlyVisits) > 0 && <Box><Typography variant="caption" color="text.secondary">Yearly visits</Typography><Typography variant="subtitle2">{form.yearlyVisits}</Typography></Box>}<Box><Typography variant="caption" color="text.secondary">Users</Typography><Typography variant="subtitle2">{form.unlimitedUsers ? 'Unlimited' : form.users || '0'}</Typography></Box><Box><Typography variant="caption" color="text.secondary">Storage</Typography><Typography variant="subtitle2">{form.storage || '0'} GB</Typography></Box></>}
        </Box>
        <Typography variant="subtitle2" sx={{ mt: 2 }}>{addOn ? 'Entitlement' : `Included modules (${form.modules.length})`}</Typography>
        {addOn ? <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>{form.entitlement || 'No entitlement entered.'}</Typography> : <><>{!form.modules.length && <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>No modules selected.</Typography>}</><Box className="subscription-preview-modules">{form.modules.slice(0, 6).map((item) => <Chip key={item} size="small" label={item.replaceAll('_', ' ')} />)}{form.modules.length > 6 && <Chip size="small" variant="outlined" label={`+${form.modules.length - 6} more`} />}</Box></>}
        </Card>
      </Box>
      </Box>
    </Shell>
  );
}

function CustomerPage({ expired = false }) {
  const navigate = useNavigate();
  const [rows, setRows] = useState([]);
  const [loadError, setLoadError] = useState('');
  const [actionError, setActionError] = useState('');
  const [loading, setLoading] = useState(true);
  const [refreshKey, setRefreshKey] = useState(0);
  const [actionBusyId, setActionBusyId] = useState(null);
  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadError('');
    apiFetch(`/api/v1/subscriptions?size=100${expired ? '&status=EXPIRED' : ''}`)
      .then(async (response) => {
        const body = await response.json();
        if (!response.ok) throw new Error(body.message || 'Unable to load subscriptions.');
        if (!active) return;
        setRows((body.data?.content || []).map((item) => ({
          ...item,
          hospital: item.organizationId,
          branch: item.branchId || 'Organization-wide',
          plan: item.planId,
          start: item.startAt ? item.startAt.slice(0, 10) : 'Pending first login',
          expiry: item.currentPeriodEnd ? item.currentPeriodEnd.slice(0, 10) : '—',
          visits: '—',
          users: '—',
          assignedAddOns: [],
          timeline: [],
        })));
      })
      .catch((error) => {
        if (active) setLoadError(error.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [expired, refreshKey]);
  return (
    <Shell
      tab={expired ? '/super-admin/plans/expired' : '/super-admin/plans/customer-subscriptions'}
      title={expired ? 'Expired Subscriptions' : 'Customer Subscriptions'}
    >
      <Kpis
        values={
          expired
            ? [
                ['Total Expired', rows.length],
                ['Eligible Renewal', rows.length],
                ['Renewal Blocked', 0],
                ['Renewed This Month', 0],
              ]
            : [
                ['Total Subscriptions', rows.length],
                ['Active', rows.filter((item) => item.status === 'ACTIVE').length],
                ['Expiring Soon (30 days)', 0],
                ['Expired', rows.filter((item) => item.status === 'EXPIRED').length],
                [
                  'Pending Start',
                  rows.filter((item) => item.status === 'ACTIVE_PENDING_START').length,
                ],
                [
                  'High Usage (80%)',
                  rows.filter(
                    (item) => item.visits.startsWith('900') || item.visits.startsWith('980')
                  ).length,
                ],
              ]
        }
      />
      <Card>
        {actionError && <Typography color="error" sx={{ p: 3, pb: 0 }}>{actionError}</Typography>}
        {loading && <Typography sx={{ p: 3 }}>Loading subscriptions...</Typography>}
        {!loading && loadError && <Box sx={{ p: 3 }}><Typography color="error">{loadError}</Typography><Button sx={{ mt: 1 }} onClick={() => setRefreshKey((value) => value + 1)}>Retry</Button></Box>}
        {!loading && !loadError && !rows.length && <Typography sx={{ p: 3 }}>No subscriptions found.</Typography>}
        {!loading && !loadError && rows.length > 0 && <TableContainer>
          <MinimalsTable sx={{ minWidth: 1000 }}>
            <TableHead>
              <TableRow>
                {[
                  'Hospital',
                  'Branch',
                  'Subscription ID - Plan',
                  'Start - Expiry',
                  'Usage',
                  'Add-ons',
                  'Status',
                  'Actions',
                ].map((label) => (
                  <TableCell key={label}>{label}</TableCell>
                ))}
              </TableRow>
            </TableHead>
            <TableBody>
              {rows.map((item) => (
                <TableRow hover key={item.id}>
                  <TableCell>{item.hospital}</TableCell>
                  <TableCell>{item.branch}</TableCell>
                  <TableCell>
                    {item.id}<br />
                    <Typography variant="caption" color="text.secondary">
                      {expired ? 'Previous Plan' : 'Current Plan'}: {item.plan}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    {item.start}<br />
                    <Typography variant="caption" color="text.secondary">
                      Expiry: {item.expiry}
                    </Typography>
                  </TableCell>
                  <TableCell>{item.visits}</TableCell>
                  <TableCell>
                    {item.assignedAddOns.map((entry) => entry.name).join(', ') || '—'}
                  </TableCell>
                  <TableCell>
                    <Status value={item.status} />
                  </TableCell>
                  <TableCell>
                    {expired ? (
                      <Button size="small" onClick={() => navigate(`/super-admin/plans/expired/${item.id}/activate`)}>
                        Activate Plan
                      </Button>
                    ) : (
                      <>
                        <Button size="small" onClick={() => navigate(`/super-admin/plans/customers/${item.id}`)}>View</Button>
                        {item.status === 'EXPIRED' && <Button size="small" onClick={() => navigate(`/super-admin/plans/expired/${item.id}/activate`)}>Renewal</Button>}
                        {item.status === 'ACTIVE' && <>
                          <Button size="small" onClick={() => navigate(`/super-admin/plans/customers/${item.id}/upgrade`)}>Upgrade</Button>
                          <Button size="small" onClick={() => navigate(`/super-admin/plans/customers/${item.id}/downgrade`)}>Downgrade</Button>
                          <Button size="small" color="error" disabled={actionBusyId === item.id} onClick={async () => {
                            if (!window.confirm('Cancel this subscription?')) return;
                            setActionBusyId(item.id);
                            setActionError('');
                            try {
                              const response = await apiFetch(`/api/v1/subscriptions/${item.id}/cancel`, { method: 'POST' });
                              const body = await response.json().catch(() => ({}));
                              if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to cancel subscription.');
                              setRefreshKey((value) => value + 1);
                            } catch (saveError) {
                              setActionError(saveError.message || 'Unable to cancel subscription.');
                            } finally {
                              setActionBusyId(null);
                            }
                          }}>Cancel</Button>
                        </>}
                        {item.status === 'PENDING' && <Button size="small" disabled={actionBusyId === item.id} onClick={async () => {
                          setActionBusyId(item.id);
                          setActionError('');
                          try {
                            const response = await apiFetch(`/api/v1/subscriptions/${item.id}/activate`, { method: 'POST' });
                            const body = await response.json().catch(() => ({}));
                            if (!response.ok || body.success === false) throw new Error(body.message || 'Unable to activate subscription.');
                            setRefreshKey((value) => value + 1);
                          } catch (saveError) {
                            setActionError(saveError.message || 'Unable to activate subscription.');
                          } finally {
                            setActionBusyId(null);
                          }
                        }}>Activate</Button>}
                      </>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </MinimalsTable>
        </TableContainer>
        }
      </Card>
    </Shell>
  );
}

function SubscriptionDetails() {
  const { subscriptionId } = useParams();
  const navigate = useNavigate();
  const [item, setItem] = useState(null);
  const [error, setError] = useState('');
  useEffect(() => {
    apiFetch(`/api/v1/subscriptions/${subscriptionId}`).then(async (response) => {
      const body = await response.json();
      if (!response.ok) throw new Error(body.message || 'Subscription not found.');
      const value = body.data;
      setItem({ ...value, hospital: value.organizationId, branch: value.branchId || 'Organization-wide', plan: value.planId, start: value.startAt, expiry: value.currentPeriodEnd, visits: '—', users: '—', assignedAddOns: [], timeline: [] });
    }).catch((loadError) => setError(loadError.message));
  }, [subscriptionId]);
  if (!item)
    return <Shell tab="/super-admin/plans/customer-subscriptions" title={error || 'Loading subscription...'} />;
  return (
    <Shell tab="/super-admin/plans/customer-subscriptions" title="Subscription Details">
      <Card className="subscription-form">
        <Typography variant="h6">
          {item.hospital} — {item.branch}
        </Typography>
        {[
          ['Subscription ID', item.id],
          ['Current Plan', item.plan],
          ['Status', item.status],
          ['Start Date', item.start],
          ['Expiry Date', item.expiry],
          ['Visits Used / Limit', item.visits],
          ['Users Used / Limit', item.users],
          ['Assigned Add-ons', item.assignedAddOns.map((entry) => entry.name).join(', ') || 'None'],
          ['Scheduled Change', item.scheduledDowngrade || 'None'],
        ].map(([label, value]) => (
          <Box key={label} className="detail-line">
            <Typography color="text.secondary">{label}</Typography>
            <Typography>{value}</Typography>
          </Box>
        ))}
        <Typography variant="h6">Subscription Timeline</Typography>
        {item.timeline.map((entry) => (
          <Typography key={entry.at} variant="body2">
            {entry.at.slice(0, 10)} — {entry.action}
          </Typography>
        ))}
        <Box className="form-actions">
          <Button onClick={() => navigate(-1)}>Back</Button>
          {item.status === 'ACTIVE' && (
            <Button onClick={() => navigate(`/super-admin/plans/customers/${item.id}/addons`)}>
              Manage Add-ons
            </Button>
          )}
        </Box>
      </Card>
    </Shell>
  );
}

function ActionPage({ type }) {
  const { subscriptionId } = useParams();
  const navigate = useNavigate();
  const [item, setItem] = useState(null);
  const [plans, setPlans] = useState([]);
  const [addOns, setAddOns] = useState([]);
  const [selection, setSelection] = useState('');
  const [confirmed, setConfirmed] = useState(false);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    const requests = [apiFetch(`/api/v1/subscriptions/${subscriptionId}`), apiFetch('/api/v1/plans?status=ACTIVE&size=100')];
    if (type === 'addon') requests.push(apiFetch('/api/v1/add-ons?status=ACTIVE&size=100'));
    Promise.all(requests).then(async (responses) => {
      const bodies = await Promise.all(responses.map((response) => response.json()));
      const failed = responses.findIndex((response) => !response.ok);
      if (failed >= 0) throw new Error(bodies[failed].message || 'Unable to load subscription action.');
      setItem(bodies[0].data);
      setPlans(bodies[1].data?.content || []);
      setAddOns(bodies[2]?.data?.content || []);
    }).catch((loadError) => setError(loadError.message));
  }, [subscriptionId, type]);

  if (!item) return <Shell tab="/super-admin/plans/customer-subscriptions" title={error || 'Loading subscription...'} />;
  const currentPlan = plans.find((plan) => plan.id === item.planId);
  const choices = type === 'addon'
    ? addOns.filter((addOn) => !addOn.eligiblePlanCodes?.length || addOn.eligiblePlanCodes.includes(currentPlan?.code))
    : plans.filter((plan) => type === 'activate' ? plan.id === item.planId : type === 'upgrade' ? Number(plan.price) > Number(currentPlan?.price || 0) : Number(plan.price) < Number(currentPlan?.price || Infinity));
  const selectedId = selection || choices[0]?.id || '';
  const action = async () => {
    if (!confirmed || !selectedId) return;
    setSaving(true);
    setError('');
    const url = type === 'activate' ? `/api/v1/subscriptions/${item.id}/activate` : type === 'addon' ? `/api/v1/subscriptions/${item.id}/add-ons` : `/api/v1/subscriptions/${item.id}/plan`;
    const response = await apiFetch(url, { method: 'POST', headers: type === 'activate' ? undefined : { 'Content-Type': 'application/json' }, body: type === 'activate' ? undefined : JSON.stringify(type === 'addon' ? { addOnId: selectedId } : { planId: selectedId }) });
    if (!response.ok) {
      const body = await response.json().catch(() => ({}));
      setError(body.message || 'Unable to save subscription action.');
      setSaving(false);
      return;
    }
    navigate(type === 'activate' ? '/super-admin/plans/expired' : `/super-admin/plans/customers/${item.id}`);
  };
  const heading = type === 'activate' ? 'Reactivate Expired Subscription' : type === 'addon' ? 'Manage Add-ons' : `${type === 'upgrade' ? 'Upgrade' : 'Change'} Plan`;
  return <Shell tab={type === 'activate' ? '/super-admin/plans/expired' : '/super-admin/plans/customer-subscriptions'} title={heading}>
    <Card className="subscription-form">
      {error && <Typography color="error">{error}</Typography>}
      <TextField label="Organization" value={item.organizationId} slotProps={{ input: { readOnly: true } }} />
      <TextField label="Current Plan" value={currentPlan?.name || item.planId} slotProps={{ input: { readOnly: true } }} />
      {type === 'activate' ? <Typography color="text.secondary">Reactivation restores the current plan and starts a new billing period.</Typography> : <TextField select label={type === 'addon' ? 'Compatible Add-on' : 'New Plan'} value={selectedId} onChange={(event) => setSelection(event.target.value)} helperText={!choices.length ? 'No compatible active options are available.' : undefined}>{choices.map((choice) => <MenuItem key={choice.id} value={choice.id}>{choice.name} — {choice.currencyCode || 'INR'} {choice.price}</MenuItem>)}</TextField>}
      {type === 'downgrade' && <Typography color="warning.main">Plan changes are effective immediately.</Typography>}
      <FormControlLabel control={<Checkbox checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />} label="I confirm this subscription change." />
      <Box className="form-actions"><Button onClick={() => navigate(-1)}>Cancel</Button><Button variant="contained" disabled={!confirmed || !selectedId || saving} onClick={action}>{type === 'activate' ? 'Confirm Reactivation' : type === 'addon' ? 'Assign Add-on' : 'Confirm Change'}</Button></Box>
    </Card>
  </Shell>;
}

/* Retained temporarily for source-history comparison; not included in the application bundle.
function LegacyActionPage({ type }) {
  const { subscriptionId } = useParams();
  const state = useSubscriptionDemoState();
  const navigate = useNavigate();
  const item = state.subscriptions.find((entry) => entry.id === subscriptionId);
  const [selection, setSelection] = useState(
    type === 'addon' ? state.addOns[0]?.name : 'Professional'
  );
  const [confirmed, setConfirmed] = useState(false);
  if (!item)
    return <Shell tab="/super-admin/plans/customer-subscriptions" title="Subscription not found" />;
  const action = async () => {
    if (!confirmed) return;
    const persisted = /^[0-9a-f-]{36}$/i.test(item.id || '');
    if (persisted && (type === 'upgrade' || type === 'downgrade')) {
      const selectedPlan = state.plans.find((plan) => plan.name === selection);
      if (!selectedPlan?.id) return;
      const response = await apiFetch(`/api/v1/subscriptions/${item.id}/plan`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ planId: selectedPlan.id }),
      });
      if (!response.ok) return;
      navigate(`/super-admin/plans/customers/${item.id}`);
      return;
    }
    if (type === 'upgrade') upgrade(item.id, selection);
    if (type === 'downgrade') scheduleDowngrade(item.id, selection);
    if (type === 'addon') assignAddOn(item.id, selection, 1);
    if (type === 'activate') renew(item.id, selection, '12 Months');
    navigate(
      type === 'activate' ? '/super-admin/plans/expired' : `/super-admin/plans/customers/${item.id}`
    );
  };
  const isUpgrade = type === 'upgrade';
  const heading =
    type === 'activate'
      ? 'Activate Expired Subscription'
      : type === 'addon'
        ? 'Manage Add-ons'
        : `${isUpgrade ? 'Upgrade' : 'Schedule Downgrade'} Plan`;
  const eligible =
    type === 'activate'
      ? state.plans.filter((candidate) => candidate.status === 'ACTIVE')
      : isUpgrade
        ? state.plans.filter(
            (candidate) =>
              candidate.monthly >
              (state.plans.find((catalogPlan) => catalogPlan.name === item.plan)?.monthly || 0)
          )
        : state.plans.filter(
            (candidate) =>
              candidate.monthly <
              (state.plans.find((catalogPlan) => catalogPlan.name === item.plan)?.monthly ||
                Infinity)
          );
  return (
    <Shell
      tab={
        type === 'activate'
          ? '/super-admin/plans/expired'
          : '/super-admin/plans/customer-subscriptions'
      }
      title={heading}
    >
      <Card className="subscription-form">
        <TextField
          label="Hospital / Branch"
          value={`${item.hospital} — ${item.branch}`}
          slotProps={{ input: { readOnly: true } }}
        />
        <TextField
          label="Current Plan"
          value={item.plan}
          slotProps={{ input: { readOnly: true } }}
        />
        {type === 'addon' ? (
          <TextField
            select
            label="Compatible Add-on"
            value={selection}
            onChange={(event) => setSelection(event.target.value)}
          >
            {state.addOns
              .filter((addOn) => addOn.status === 'ACTIVE' && addOn.plans.includes(item.plan))
              .map((addOn) => (
                <MenuItem key={addOn.id} value={addOn.name}>
                  {addOn.name} — ₹{addOn.price}
                </MenuItem>
              ))}
          </TextField>
        ) : (
          <TextField
            select
            label={type === 'activate' ? 'Renewal Plan' : 'Proposed Plan'}
            value={selection}
            onChange={(event) => setSelection(event.target.value)}
          >
            {eligible.map((plan) => (
              <MenuItem key={plan.id} value={plan.name}>
                {plan.name}
              </MenuItem>
            ))}
          </TextField>
        )}{' '}
        {type === 'upgrade' && (
          <Typography color="warning.main">
            Pricing policy is backend-defined. This demo records the approved plan change without
            fabricating a charge.
          </Typography>
        )}
        {type === 'downgrade' && (
          <Typography>
            Effective policy: Next successful renewal. Current entitlements remain unchanged.
          </Typography>
        )}
        {type === 'activate' && (
          <TextField select label="Subscription Duration" defaultValue="12 Months">
            <MenuItem value="12 Months">12 Months</MenuItem>
            <MenuItem value="6 Months">6 Months</MenuItem>
          </TextField>
        )}
        <Box>
          <Checkbox checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />{' '}
          I confirm this eligible demo action.
        </Box>
        <Box className="form-actions">
          <Button onClick={() => navigate(-1)}>Cancel</Button>
          <Button
            variant="contained"
            disabled={!confirmed || item.status === 'ACTIVE_PENDING_START'}
            onClick={action}
          >
            {type === 'activate'
              ? 'Confirm Activation'
              : type === 'addon'
                ? 'Assign Add-on'
                : isUpgrade
                  ? 'Confirm Upgrade'
                  : 'Schedule Downgrade'}
          </Button>
        </Box>
      </Card>
    </Shell>
  );
}

*/
function ComparisonPage() {
  const [plans, setPlans] = useState([]);
  const [error, setError] = useState('');
  useEffect(() => {
    apiFetch('/api/v1/plans?status=ACTIVE&size=100').then(async (response) => {
      const body = await response.json();
      if (!response.ok) throw new Error(body.message || 'Unable to load plans.');
      setPlans(body.data?.content || []);
    }).catch((loadError) => setError(loadError.message));
  }, []);
  return <Shell tab="/super-admin/plans/customer-subscriptions" title="Plan Comparison">
    {error && <Typography color="error">{error}</Typography>}
    <Grid container spacing={3}>{plans.slice(0, 2).map((plan) => <Grid key={plan.id} size={{ xs: 12, md: 6 }}><Card className="subscription-form"><Typography variant="h5">{plan.name}</Typography><Typography>{plan.currencyCode} {plan.price} / {plan.billingCycle.toLowerCase()}</Typography><Typography>{plan.monthlyVisitLimit || 'Unlimited'} visits / month</Typography><Typography>{plan.userLimit || 'Unlimited'} maximum users</Typography><Typography>{plan.modules?.join(', ') || 'No modules configured'}</Typography></Card></Grid>)}</Grid>
  </Shell>;
}

/* Retained temporarily for source-history comparison; not included in the application bundle.
function LegacyComparisonPage() {
  const state = useSubscriptionDemoState();
  const current = state.plans.find((item) => item.name === 'Starter');
  const proposed = state.plans.find((item) => item.name === 'Professional');
  return (
    <Shell tab="/super-admin/plans/customer-subscriptions" title="Plan Comparison">
      <Grid container spacing={3}>
        {[current, proposed].map((plan) => (
          <Grid key={plan.id} size={{ xs: 12, md: 6 }}>
            <Card className="subscription-form">
              <Typography variant="h5">{plan.name}</Typography>
              <Typography>₹{plan.monthly} / month</Typography>
              <Typography>{plan.visits} visits / month</Typography>
              <Typography>{plan.users} maximum users</Typography>
              <Typography>{plan.modules.join(', ')}</Typography>
            </Card>
          </Grid>
        ))}
      </Grid>
    </Shell>
  );
}
*/
export { FormPage, ActionPage, CatalogPage, CustomerPage, ComparisonPage, SubscriptionDetails };
