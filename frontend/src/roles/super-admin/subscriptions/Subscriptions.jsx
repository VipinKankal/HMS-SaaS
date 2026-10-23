import { useEffect, useMemo, useState } from 'react';
import { Building2, CalendarDays, CircleAlert, CreditCard, Eye, FileText, Info, LoaderCircle, LockKeyhole, Package, Pencil, Plus, Power, RefreshCw, ShieldCheck, Trash2, Users } from 'lucide-react';
import { Badge, Btn, Empty, Field, Modal, PageHead, Panel } from '../components/ui';
import { useStore } from '../context/DemoStore';
import { planService } from '../../../api/plan.api';
import { subscriptionService } from '../../../api/subscription.api';
import { companyService } from '../../../api/company.api';
import { useId, useRef,  } from 'react';
import './PlanModal.css';


const emptyPlan = (companyId = '') => ({
  companyId,
  name: '',
  code: '',
  description: '',
  billingCycle: 'MONTHLY',
  price: '',
  currencyCode: 'INR',
  trialDays: 0,
  monthlyVisitLimit: '',
  userLimit: '',
  status: 'ACTIVE',
});


function PlanModal({ plan, companyId, companies = [], readOnly = false, onClose, onSaved }) {
  const [form, setForm] = useState(() => (plan ? { ...plan } : emptyPlan(companyId)));
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const formRef = useRef(null);
  const submissionInProgress = useRef(false);
  const uid = useId();
  const inputId = (name) => `${uid}-${name}`;
  const isEdit = Boolean(plan);
  const title = readOnly ? 'Plan details' : isEdit ? 'Edit subscription plan' : 'Create subscription plan';
  const companyIsAvailable = companies.some((company) => String(company.id) === String(form.companyId));
  const companyLabel = companies.find((company) => String(company.id) === String(form.companyId))?.name;
  const priceText = form.price === '' || form.price === null || form.price === undefined
    ? 'Not set'
    : `${String(form.currencyCode || '').toUpperCase()} ${form.price}`.trim();

  const update = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({
      ...current,
      [name]: name === 'currencyCode' ? value.toUpperCase() : value,
    }));
    if (error) setError('');
  };

  const close = () => {
    if (!submissionInProgress.current) onClose();
  };

  const submit = async (event) => {
    event.preventDefault();
    if (readOnly || submissionInProgress.current) return;

    const name = String(form.name ?? '').trim();
    const code = String(form.code ?? '').trim();
    const currencyCode = String(form.currencyCode ?? '').trim().toUpperCase();
    const price = Number(form.price);
    const trialDays = Number(form.trialDays);
    const monthlyVisitLimit = form.monthlyVisitLimit === '' || form.monthlyVisitLimit == null
      ? null : Number(form.monthlyVisitLimit);
    const userLimit = form.userLimit === '' || form.userLimit == null
      ? null : Number(form.userLimit);

    if (!form.companyId || !name || !code) {
      setError('Please select a company and enter a plan name and code.');
      return;
    }
    if (!/^[A-Z]{3}$/.test(currencyCode)) {
      setError('Enter a valid three-letter currency code, for example INR or USD.');
      return;
    }
    if (form.price === '' || form.price == null || !Number.isFinite(price) || price < 0 ||
        !/^\d+(\.\d{1,2})?$/.test(String(form.price))) {
      setError('Price must be zero or higher, with no more than two decimal places.');
      return;
    }
    if (form.trialDays === '' || form.trialDays == null ||
        !Number.isSafeInteger(trialDays) || trialDays < 0) {
      setError('Trial days must be a non-negative whole number.');
      return;
    }
    if ((monthlyVisitLimit !== null && (!Number.isSafeInteger(monthlyVisitLimit) || monthlyVisitLimit < 0)) ||
        (userLimit !== null && (!Number.isSafeInteger(userLimit) || userLimit < 0))) {
      setError('Usage limits must be non-negative whole numbers or left blank for unlimited usage.');
      return;
    }
    if (!['MONTHLY', 'YEARLY'].includes(form.billingCycle) ||
        !['ACTIVE', 'INACTIVE'].includes(String(form.status).toUpperCase())) {
      setError('Please select a valid billing cycle and plan status.');
      return;
    }

    const request = {
      ...form, // preserve additional backend fields from the existing model
      companyId: isEdit ? plan.companyId : form.companyId,
      name,
      code: isEdit ? plan.code : code,
      billingCycle: form.billingCycle,
      price,
      currencyCode,
      trialDays,
      monthlyVisitLimit,
      userLimit,
      status: String(form.status).toUpperCase(),
      description: String(form.description ?? '').trim(),
    };

    submissionInProgress.current = true;
    setError('');
    setSaving(true);
    try {
      const saved = isEdit
        ? await planService.update(plan.id, request)
        : await planService.create(request);
      // Existing callback refreshes the parent list and usually closes the modal.
      await onSaved(saved);
    } catch (reason) {
      setError(reason?.response?.data?.message || reason?.message || 'Plan could not be saved.');
    } finally {
      submissionInProgress.current = false;
      setSaving(false);
    }
  };

  const control = (name, label, input, { required = false, note, full = false } = {}) => (
    <div className={`pm-field${full ? ' pm-field--wide' : ''}`}>
      <label htmlFor={inputId(name)}>
        {label}{required && !readOnly && <span className="pm-required" aria-hidden="true"> *</span>}
      </label>
      {input}
      {note && <small className="pm-field-note">{note}</small>}
    </div>
  );

  return (
    <Modal
      title={title}
      onClose={close}
      footer={
        <div className="pm-actions">
          <Btn type="button" variant="outline" onClick={close} disabled={saving}>
            {readOnly ? 'Done' : 'Cancel'}
          </Btn>
          {!readOnly && (
            <Btn
              type="button"
              onClick={() => formRef.current?.requestSubmit()}
              disabled={saving || !form.companyId}
            >
              {saving ? <LoaderCircle size={16} className="pm-spinning" aria-hidden="true" /> : <ShieldCheck size={16} aria-hidden="true" />}
              {saving ? 'Saving…' : isEdit ? 'Save changes' : 'Create plan'}
            </Btn>
          )}
        </div>
      }
    >
      <div className="pm-root">
        <div className="pm-banner">
          <span className="pm-banner-icon"><Package size={21} aria-hidden="true" /></span>
          <div className="pm-banner-text">
            <strong>{readOnly ? 'Subscription plan overview' : isEdit ? 'Update plan information' : 'Set up a new subscription plan'}</strong>
            <p>{readOnly
              ? 'Review the configuration and billing terms of this plan.'
              : 'Configure the plan that will be available for hospital subscriptions.'}</p>
          </div>
          <span className={`pm-status pm-status--${String(form.status).toUpperCase() === 'ACTIVE' ? 'active' : 'inactive'}`}>
            {String(form.status).toUpperCase() === 'ACTIVE' ? 'Active' : 'Inactive'}
          </span>
        </div>

        <form ref={formRef} className="pm-form" onSubmit={submit} noValidate={readOnly}>
          {error && <div className="pm-error" role="alert"><CircleAlert size={17} aria-hidden="true" /> {error}</div>}

          <section className="pm-section" aria-labelledby={inputId('identity-heading')}>
            <div className="pm-section-head">
              <span className="pm-section-icon"><Building2 size={19} aria-hidden="true" /></span>
              <div>
                <h3 id={inputId('identity-heading')}>Plan information</h3>
                <p>Company assignment and subscription identity</p>
              </div>
            </div>
            <div className="pm-grid">
              {control('companyId', 'Authorized company',
                <select id={inputId('companyId')} required name="companyId" value={form.companyId ?? ''}
                  onChange={update} disabled={readOnly || isEdit || saving}>
                  <option value="">Select company</option>
                  {form.companyId && !companyIsAvailable && (
                    <option value={form.companyId}>Current company ({form.companyId})</option>
                  )}
                  {companies.map((company) => <option key={company.id} value={company.id}>{company.name}</option>)}
                </select>,
                { required: true, note: isEdit ? 'Company cannot be changed after plan creation.' : undefined }
              )}
              {control('name', 'Plan name',
                <input id={inputId('name')} required name="name" value={form.name ?? ''}
                  onChange={update} disabled={readOnly || saving} placeholder="e.g. Hospital Professional" maxLength={120} />,
                { required: true }
              )}
              {control('code', 'Plan code',
                <input id={inputId('code')} required name="code" value={form.code ?? ''}
                  onChange={update} disabled={readOnly || isEdit || saving} placeholder="e.g. HOSP_PRO"
                  maxLength={80} autoCapitalize="characters" />,
                { required: true, note: isEdit ? 'Plan code is locked after creation.' : 'Use a stable unique code.' }
              )}
              {control('status', 'Plan status',
                <select id={inputId('status')} name="status" value={form.status ?? 'ACTIVE'}
                  onChange={update} disabled={readOnly || saving}>
                  <option value="ACTIVE">Active — available for selection</option>
                  <option value="INACTIVE">Inactive — unavailable for new selection</option>
                </select>
              )}
            </div>
          </section>

          <section className="pm-section" aria-labelledby={inputId('billing-heading')}>
            <div className="pm-section-head">
              <span className="pm-section-icon"><CreditCard size={19} aria-hidden="true" /></span>
              <div>
                <h3 id={inputId('billing-heading')}>Pricing & billing</h3>
                <p>Set the recurring price, cycle and free trial</p>
              </div>
            </div>
            <div className="pm-grid">
              {control('billingCycle', 'Billing cycle',
                <select id={inputId('billingCycle')} name="billingCycle" value={form.billingCycle ?? 'MONTHLY'}
                  onChange={update} disabled={readOnly || saving}>
                  <option value="MONTHLY">Monthly</option>
                  <option value="YEARLY">Yearly</option>
                </select>
              )}
              {control('price', 'Plan price',
                <input id={inputId('price')} required name="price" inputMode="decimal" type="number" min="0" step="0.01"
                  value={form.price ?? ''} onChange={update} disabled={readOnly || saving} placeholder="0.00" />,
                { required: true }
              )}
              {control('currencyCode', 'Currency code',
                <input id={inputId('currencyCode')} required name="currencyCode" value={form.currencyCode ?? ''}
                  onChange={update} disabled={readOnly || saving} minLength={3} maxLength={3}
                  pattern="[A-Za-z]{3}" placeholder="INR" />,
                { required: true, note: 'ISO 4217 code (e.g. INR, USD).' }
              )}
              {control('trialDays', 'Free trial (days)',
                <input id={inputId('trialDays')} required name="trialDays" type="number" min="0" step="1"
                  value={form.trialDays ?? ''} onChange={update} disabled={readOnly || saving} placeholder="0" />,
                { required: true }
              )}
            </div>
            <div className="pm-preview" aria-live="polite">
              <span className="pm-preview-icon"><CalendarDays size={18} aria-hidden="true" /></span>
              <div><span>Plan summary</span>
                <strong>{priceText} / {form.billingCycle === 'YEARLY' ? 'year' : 'month'}</strong>
                <small>{form.trialDays || 0} trial days · {companyLabel || 'Company not selected'}</small>
              </div>
            </div>
          </section>

          <section className="pm-section" aria-labelledby={inputId('usage-limits-heading')}>
            <div className="pm-section-head">
              <span className="pm-section-icon"><Users size={19} aria-hidden="true" /></span>
              <div>
                <h3 id={inputId('usage-limits-heading')}>Usage limits</h3>
                <p>Set monthly visit and system user allowances</p>
              </div>
            </div>
            <div className="pm-grid">
              {control('monthlyVisitLimit', 'Monthly visits limit',
                <input id={inputId('monthlyVisitLimit')} name="monthlyVisitLimit" type="number" min="0" step="1"
                  value={form.monthlyVisitLimit ?? ''} onChange={update} disabled={readOnly || saving} placeholder="Unlimited" />,
                { note: 'Maximum patient visits per month. Leave blank for unlimited.' }
              )}
              {control('userLimit', 'System users limit',
                <input id={inputId('userLimit')} name="userLimit" type="number" min="0" step="1"
                  value={form.userLimit ?? ''} onChange={update} disabled={readOnly || saving} placeholder="Unlimited" />,
                { note: 'Maximum employee and management accounts. Leave blank for unlimited.' }
              )}
            </div>
          </section>

          <section className="pm-section" aria-labelledby={inputId('description-heading')}>
            <div className="pm-section-head">
              <span className="pm-section-icon"><FileText size={19} aria-hidden="true" /></span>
              <div>
                <h3 id={inputId('description-heading')}>Description</h3>
                <p>Optional details to help admins identify the plan</p>
              </div>
            </div>
            {control('description', 'Plan description',
              <textarea id={inputId('description')} name="description" rows={3}
                value={form.description ?? ''} onChange={update} disabled={readOnly || saving}
                placeholder="Briefly describe what this plan provides…" />,
              { full: true }
            )}
          </section>

          <div className="pm-notice">
            {isEdit ? <LockKeyhole size={17} aria-hidden="true" /> : <Info size={17} aria-hidden="true" />}
            <p>{isEdit
              ? 'Company and plan code are immutable. Verify how your backend handles pricing changes for existing subscriptions before saving.'
              : 'Creating a plan does not activate a hospital subscription or charge a customer. Subscription activation remains a separate workflow.'}</p>
          </div>
          {/* Accessible Enter-to-submit still works; visible submit actions are in Modal footer. */}
        </form>
      </div>
    </Modal>
  );
}

function CreateSubscription({ hospitals, plans, onClose, onCreated }) {
  const [form, setForm] = useState({
    organizationId: '',
    branchId: '',
    planId: '',
    scope: 'ORGANIZATION',
  });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const hospital = hospitals.find((item) => item.id === form.organizationId);
  const update = (event) => setForm((old) => ({ ...old, [event.target.name]: event.target.value }));
  const submit = async (event) => {
    event.preventDefault();
    if (!form.organizationId || !form.planId || (form.scope === 'BRANCH' && !form.branchId)) {
      setError('Select an organization, plan and branch when required.');
      return;
    }
    setSaving(true);
    try {
      await onCreated(
        await subscriptionService.create({
          organizationId: form.organizationId,
          branchId: form.scope === 'BRANCH' ? form.branchId : null,
          planId: form.planId,
          status: 'PENDING',
        }),
      );
    } catch (reason) {
      setError(reason?.message || 'Subscription could not be created.');
    } finally {
      setSaving(false);
    }
  };
  return (
    <Modal
      title="Create Subscription"
      onClose={onClose}
      footer={
        <>
          <Btn variant="outline" onClick={onClose}>
            Cancel
          </Btn>
          <Btn
            onClick={() => document.getElementById('subscription-form')?.requestSubmit()}
            disabled={saving}
          >
            {saving ? 'Creating…' : 'Create pending subscription'}
          </Btn>
        </>
      }
    >
      <form id="subscription-form" className="form-stack" onSubmit={submit}>
        {error && <p className="form-error">{error}</p>}
        <Field label="Hospital">
          <select required name="organizationId" value={form.organizationId} onChange={update}>
            <option value="">Select hospital</option>
            {hospitals.map((item) => (
              <option key={item.id} value={item.id}>
                {item.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Scope">
          <select name="scope" value={form.scope} onChange={update}>
            <option value="ORGANIZATION">Organization (FLOW-01)</option>
            <option value="BRANCH">Branch (FLOW-02)</option>
          </select>
        </Field>
        {form.scope === 'BRANCH' && (
          <Field label="Branch">
            <select required name="branchId" value={form.branchId} onChange={update}>
              <option value="">Select branch</option>
              {(hospital?.branches || []).map((branch) => (
                <option key={branch.id} value={branch.id}>
                  {branch.name}
                </option>
              ))}
            </select>
          </Field>
        )}
        <Field label="Active plan">
          <select required name="planId" value={form.planId} onChange={update}>
            <option value="">Select plan</option>
            {plans
              .filter((plan) => plan.status === 'ACTIVE')
              .map((plan) => (
                <option key={plan.id} value={plan.id}>
                  {plan.name}
                </option>
              ))}
          </select>
        </Field>
      </form>
    </Modal>
  );
}

export default function Subscriptions({ go }) {
  const {
    plans,
    subscriptions,
    hospitals,
    loading,
    error: storeError,
    refresh,
    statusLabel,
    notify,
  } = useStore();
  const [createOpen, setCreateOpen] = useState(false);
  const [modal, setModal] = useState(null);
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState('ALL');
  const [companies, setCompanies] = useState([]);
  const [activatingSubscriptionId, setActivatingSubscriptionId] = useState(null);
  const activationRequests = useMemo(
    () => subscriptions.filter((item) => item.status === 'PENDING' && item.activationRequestedAt),
    [subscriptions],
  );
  useEffect(() => {
    const timer = window.setInterval(() => refresh(), 15000);
    return () => window.clearInterval(timer);
  }, [refresh]);
  useEffect(() => {
    companyService
      .list({ status: 'ACTIVE', page: 0, size: 200 })
      .then((page) => setCompanies(page.content || page.items || []))
      .catch(() => setCompanies([]));
  }, []);
  const companyId = plans[0]?.companyId || companies[0]?.id || '';
  const visible = useMemo(
    () =>
      plans.filter(
        (plan) =>
          (filter === 'ALL' || plan.status === filter) &&
          `${plan.name} ${plan.code}`.toLowerCase().includes(query.toLowerCase()),
      ),
    [plans, filter, query],
  );
  const saved = async () => {
    await refresh();
    setModal(null);
    notify('Plan catalog updated.');
  };
  const toggle = async (plan) => {
    try {
      await planService.update(plan.id, {
        ...plan,
        status: plan.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE',
      });
      await saved();
    } catch (reason) {
      notify(reason?.message || 'Plan status could not be changed.');
    }
  };
  const remove = async (plan) => {
    if (!window.confirm(`Delete unused plan ${plan.name}?`)) return;
    try {
      await planService.delete(plan.id);
      await saved();
    } catch (reason) {
      notify(reason?.message || 'Referenced plans cannot be deleted. Deactivate the plan instead.');
    }
  };
  const updateSubscriptionStatus = async (item, status) => {
    setActivatingSubscriptionId(item.id);
    try {
      if (status === 'ACTIVE' && item.status === 'PENDING') {
        await subscriptionService.activate(item.id);
      } else {
        await subscriptionService.changeStatus(item.id, status);
      }
      await refresh();
      notify(status === 'ACTIVE'
        ? 'Subscription activated. Hospital Admin access is now available.'
        : 'Subscription deactivated.');
    } catch (reason) {
      notify(reason?.message || 'Subscription status could not be changed.');
    } finally {
      setActivatingSubscriptionId(null);
    }
  };
  return (
    <>
      <PageHead
        title="Plans & Subscriptions"
        description="Live plan catalog and payment-safe subscription records."
        action={
          <div className="quick-actions">
            <Btn variant="outline" onClick={refresh} disabled={loading}>
              <RefreshCw size={16} /> Refresh
            </Btn>
            <Btn onClick={() => setModal({ mode: 'create' })} disabled={!companies.length}>
              <Plus size={16} /> Create Plan
            </Btn>
            <Btn
              onClick={() => setCreateOpen(true)}
              disabled={!plans.some((plan) => plan.status === 'ACTIVE') || !hospitals.length}
            >
              <Plus size={16} /> Create Subscription
            </Btn>
            <Btn variant="outline" onClick={() => go('create-hospital')}>
              <Plus size={16} /> Create Hospital
            </Btn>
          </div>
        }
      />
      {storeError && (
        <Panel>
          <p className="form-error">{storeError}</p>
        </Panel>
      )}
      <Panel>
        <div className="toolbar">
          <div className="search-field">
            <input
              aria-label="Search plans"
              placeholder="Search plans"
              value={query}
              onChange={(event) => setQuery(event.target.value)}
            />
          </div>
          <select
            aria-label="Filter plans"
            value={filter}
            onChange={(event) => setFilter(event.target.value)}
          >
            <option value="ALL">All statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </select>
        </div>
        <div className="plan-grid">
          {visible.map((plan) => (
            <Panel className="plan-card" key={plan.id}>
              <div className="plan-head">
                <h3>{plan.name}</h3>
                <Badge tone={plan.status === 'ACTIVE' ? 'green' : 'amber'}>
                  {statusLabel(plan.status)}
                </Badge>
              </div>
              <div className="plan-price">
                {plan.currencyCode} {plan.price}
                <small> / {plan.billingCycle}</small>
              </div>
              <p>{plan.description || 'No plan description supplied.'}</p>
              <div className="plan-usage-limits" aria-label="Plan usage limits">
                <span>Monthly visits: {plan.monthlyVisitLimit == null ? 'Unlimited' : Number(plan.monthlyVisitLimit).toLocaleString()}</span>
                <span>System users: {plan.userLimit == null ? 'Unlimited' : Number(plan.userLimit).toLocaleString()}</span>
              </div>
              <div className="quick-actions">
                <Btn variant="outline" onClick={() => setModal({ mode: 'view', plan })}>
                  <Eye size={15} /> View
                </Btn>
                <Btn variant="outline" onClick={() => setModal({ mode: 'edit', plan })}>
                  <Pencil size={15} /> Edit
                </Btn>
                <Btn variant="outline" onClick={() => toggle(plan)}>
                  <Power size={15} />
                  {plan.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                </Btn>
                <Btn variant="outline" onClick={() => remove(plan)}>
                  <Trash2 size={15} /> Delete
                </Btn>
              </div>
            </Panel>
          ))}
        </div>
        {!loading && !visible.length && (
          <Empty
            icon={CreditCard}
            title={plans.length ? 'No matching plans' : 'No plans available'}
            description={
              plans.length
                ? 'Change the filters or search term.'
                : 'Create an active plan to enable subscriptions and hospital provisioning.'
            }
          />
        )}
      </Panel>
      <br />
      <Panel>
        <div className="mb-4 flex items-center justify-between gap-3">
          <div>
            <h2>Subscription activation requests</h2>
            <p className="mt-1 text-sm text-slate-500">Hospital Admin login requests awaiting Super Admin review.</p>
          </div>
          <Badge tone={activationRequests.length ? 'amber' : 'slate'}>{activationRequests.length} pending</Badge>
        </div>
        {activationRequests.length ? (
          <div className="table-scroll">
            <table>
              <thead><tr><th>HOSPITAL</th><th>BRANCH</th><th>PLAN</th><th>REQUESTED AT</th><th>ACTION</th></tr></thead>
              <tbody>
                {activationRequests.map((item) => {
                  const hospital = hospitals.find((entry) => entry.id === item.organizationId);
                  const branchName = hospital?.branches?.find((branch) => branch.id === item.branchId)?.name || (item.branchId ? 'Branch' : 'Organization');
                  return <tr key={item.id}>
                    <td>{hospital?.name || item.organizationId}</td>
                    <td>{branchName}</td>
                    <td>{plans.find((plan) => plan.id === item.planId)?.name || 'Historical plan'}</td>
                    <td>{new Date(item.activationRequestedAt).toLocaleString()}</td>
                    <td><Btn onClick={() => updateSubscriptionStatus(item, 'ACTIVE')} disabled={activatingSubscriptionId === item.id}><ShieldCheck size={15}/>{activatingSubscriptionId === item.id ? 'Activating…' : 'Activate subscription'}</Btn></td>
                  </tr>;
                })}
              </tbody>
            </table>
          </div>
        ) : <Empty title="No activation requests" description="Requests will appear here when a Hospital Admin logs in while the subscription is pending."/>}
      </Panel>
      <br />
      <Panel>
        <h2>Subscription Directory</h2>
        <div className="table-scroll">
          <table>
            <thead>
              <tr>
                <th>HOSPITAL</th>
                <th>SCOPE</th>
                <th>PLAN</th>
                <th>STATUS</th>
                <th>ACTION</th>
              </tr>
            </thead>
            <tbody>
              {subscriptions.map((item) => (
                <tr key={item.id}>
                  <td>
                    {hospitals.find((hospital) => hospital.id === item.organizationId)?.name ||
                      item.organizationId}
                  </td>
                  <td>
                    <Badge tone="slate">{item.branchId ? 'Branch' : 'Organization'}</Badge>
                  </td>
                  <td>
                    {plans.find((plan) => plan.id === item.planId)?.name || 'Historical plan'}
                  </td>
                  <td>
                    <Badge tone={item.status === 'ACTIVE' ? 'green' : 'amber'}>
                      {statusLabel(item.status)}
                    </Badge>
                  </td>
                  <td>
                    {item.status === 'ACTIVE' ? (
                      <Btn variant="outline" onClick={() => updateSubscriptionStatus(item, 'PAUSED')} disabled={activatingSubscriptionId === item.id}>
                        {activatingSubscriptionId === item.id ? 'Updating…' : 'Deactivate subscription'}
                      </Btn>
                    ) : ['PENDING', 'PAUSED', 'TRIAL'].includes(item.status) ? (
                      <Btn onClick={() => updateSubscriptionStatus(item, 'ACTIVE')} disabled={activatingSubscriptionId === item.id}>
                        {activatingSubscriptionId === item.id ? 'Updating…' : 'Activate subscription'}
                      </Btn>
                    ) : <span className="text-sm text-slate-400">—</span>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {!loading && !subscriptions.length && (
          <Empty
            icon={CreditCard}
            title="No subscriptions"
            description="Create a pending subscription after selecting an active plan"
          />
        )}
      </Panel>
      {modal && (
        <PlanModal
          plan={modal.plan}
          companyId={companyId}
          companies={companies}
          readOnly={modal.mode === 'view'}
          onClose={() => setModal(null)}
          onSaved={saved}
        />
        
      )}{' '}
      {createOpen && (
        <CreateSubscription
          hospitals={hospitals}
          plans={plans}
          onClose={() => setCreateOpen(false)}
          onCreated={async () => {
            await refresh();
            setCreateOpen(false);
            notify('Pending subscription created.');
          }}
        />
      )}
    </>
  );
}
