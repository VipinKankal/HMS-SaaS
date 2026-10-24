import { useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  ArrowLeft,
  Building2,
  CheckCircle2,
  ChevronRight,
  CreditCard,
  GitBranch,
  Info,
  LoaderCircle,
  Mail,
  MapPin,
  Plus,
  ShieldCheck,
  Trash2,
} from 'lucide-react';
import { useStore } from '../context/DemoStore';
import { companyService } from '../../../api/company.api';
import { hospitalProvisioningService } from '../../../api/hospitalProvisioning.api';
import './CreateHospital.css';

const newKey = () =>
  globalThis.crypto?.randomUUID?.() ||
  `hospital-${Date.now()}-${Math.random().toString(16).slice(2)}`;

const newHospitalCode = () => {
  const bytes = new Uint32Array(1);
  globalThis.crypto?.getRandomValues?.(bytes);
  const value = bytes[0] ?? Math.floor(Math.random() * 0xffffffff);
  return String(100000 + (value % 900000));
};

const newBranch = (name = 'Main Branch') => ({
  key: newKey(),
  name,
  code: '',
  planId: '',
});

const initialForm = () => ({
  companyId: '',
  name: '',
  code: newHospitalCode(),
  email: '',
  phone: '',
  addressLine1: '',
  city: '',
  state: '',
  country: '',
  planId: '',
  ownerEmail: '',
});

const isEmail = (value) => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim());

function SectionHeading({ id, number, icon: Icon, title, description }) {
  return (
    <div className="ch-section-heading">
      <div className="ch-section-icon"><Icon size={19} aria-hidden="true" /></div>
      <div className="ch-section-heading-text">
        <div className="ch-step-label">STEP {number}</div>
        <h2 id={id}>{title}</h2>
        <p>{description}</p>
      </div>
    </div>
  );
}

function InputField({ label, required = false, hint, id, children }) {
  return (
    <div className="ch-field">
      <label htmlFor={id}>
        {label} {required && <span className="ch-required" aria-label="required">*</span>}
      </label>
      {children}
      {hint && <p className="ch-hint">{hint}</p>}
    </div>
  );
}

const formatPlan = (plan) => {
  if (!plan) return 'Not selected';
  const price = plan.price != null ? `${plan.currencyCode || ''} ${plan.price}`.trim() : '';
  return [plan.name, price, plan.billingCycle ? `/ ${plan.billingCycle}` : '']
    .filter(Boolean)
    .join(' ');
};

export default function CreateHospital({ go }) {
  const { plans = [], loading, refresh, setSelectedId, notify } = useStore();
  const [companies, setCompanies] = useState([]);
  const [companiesLoading, setCompaniesLoading] = useState(true);
  const [companyError, setCompanyError] = useState('');
  const [flow, setFlow] = useState('FLOW-01');
  const [branches, setBranches] = useState(() => [newBranch()]);
  const [form, setForm] = useState(initialForm);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const [idempotencyKey, setIdempotencyKey] = useState(newKey);

  // A retry with unchanged data must reuse the same idempotency key.
  // Once the user edits the request, it becomes a new request with a new key.
  const changed = () => {
    setError('');
    setIdempotencyKey(newKey());
  };

  useEffect(() => {
    let alive = true;
    companyService
      .list({ status: 'ACTIVE', page: 0, size: 200 })
      .then((page) => {
        if (!alive) return;
        const items = page?.content ?? page?.items ?? page?.data?.content ?? page?.data?.items ?? [];
        const authorized = Array.isArray(items) ? items : [];
        setCompanies(authorized);
        const defaultCompany = authorized.find(
          (company) => String(company.code || '').trim().toUpperCase() === 'HMS',
        );
        if (defaultCompany) {
          setForm((current) => ({
            ...current,
            companyId: defaultCompany.id,
          }));
        } else {
          setCompanyError('Default authorized company HMS Healthcare (HMS) is unavailable.');
        }
      })
      .catch((reason) => {
        if (alive) setCompanyError(reason?.message || 'Authorized companies could not be loaded.');
      })
      .finally(() => {
        if (alive) setCompaniesLoading(false);
      });
    return () => { alive = false; };
  }, []);

  const activePlans = useMemo(
    () => plans.filter((plan) =>
      plan.status === 'ACTIVE' &&
      (!form.companyId || String(plan.companyId) === String(form.companyId)),
    ),
    [plans, form.companyId],
  );

  const selectedCompany = companies.find((company) => String(company.id) === String(form.companyId));
  const orgPlan = activePlans.find((plan) => String(plan.id) === String(form.planId));
  const lookupPlan = (id) => activePlans.find((plan) => String(plan.id) === String(id));

  const validationErrors = [];
  if (!form.companyId || !selectedCompany) validationErrors.push('Select an authorized company.');
  if (!form.name.trim()) validationErrors.push('Enter the hospital name.');
  if (!/^\d{6}$/.test(form.code)) validationErrors.push('Hospital code must be six digits.');
  if (!isEmail(form.email)) validationErrors.push('Enter a valid primary email.');
  if (!isEmail(form.ownerEmail)) validationErrors.push('Enter a valid hospital owner email.');
  if (!branches.length) validationErrors.push('Add at least one branch.');
  if (flow === 'FLOW-02' && branches.length < 2) {
    validationErrors.push('Add at least two branches for FLOW-02.');
  }
  if (flow === 'FLOW-01' && !orgPlan) validationErrors.push('Select an active organization plan.');
  for (const [index, branch] of branches.entries()) {
    if (!branch.name.trim()) validationErrors.push(`Enter Branch ${index + 1} name.`);
    if (flow === 'FLOW-02' && !branch.code.trim()) validationErrors.push(`Enter Branch ${index + 1} code.`);
    if (flow === 'FLOW-02' && !lookupPlan(branch.planId)) {
      validationErrors.push(`Select an active plan for Branch ${index + 1}.`);
    }
  }
  const branchCodes = branches.map((branch) => branch.code.trim().toLowerCase()).filter(Boolean);
  if (new Set(branchCodes).size !== branchCodes.length) {
    validationErrors.push('Every branch must have a unique code.');
  }
  const canSubmit = !saving && !loading && !companiesLoading && !companyError && !validationErrors.length;

  const update = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({
      ...current,
      [name]: value,
      ...(name === 'companyId' ? { planId: '' } : {}),
    }));
    if (name === 'companyId') {
      setBranches((items) => items.map((branch) => ({ ...branch, planId: '' })));
    }
    changed();
  };

  const updateBranch = (key, field, value) => {
    setBranches((items) => items.map((branch) =>
      branch.key === key ? { ...branch, [field]: value } : branch,
    ));
    changed();
  };

  const changeFlow = (nextFlow) => {
    if (nextFlow === flow) return;
    setFlow(nextFlow);
    if (nextFlow === 'FLOW-01') setBranches((items) => [items[0] || newBranch()]);
    changed();
  };

  const addBranch = () => {
    setBranches((items) => [...items, newBranch('')]);
    changed();
  };

  const removeBranch = (key) => {
    setBranches((items) => items.length > 1 ? items.filter((branch) => branch.key !== key) : items);
    changed();
  };

  const submit = async (event) => {
    event.preventDefault();
    if (saving) return;
    setError('');
    if (!canSubmit) {
      setError(companyError || validationErrors[0] || 'Plans and companies are still loading.');
      return;
    }

    const payload = {
      ...Object.fromEntries(Object.entries(form).map(([key, value]) => [key, value.trim()])),
      flow,
      planId: flow === 'FLOW-01' ? form.planId : null,
      branches: branches.map(({ name, code, planId }) => ({
        name: flow === 'FLOW-01' ? 'Main Branch' : name.trim(),
        code: flow === 'FLOW-01'
          ? `${form.code.trim().slice(0, 45).toUpperCase()}-MAIN`
          : code.trim(),
        planId: flow === 'FLOW-01' ? null : planId,
      })),
    };

    setSaving(true);
    try {
      const result = await hospitalProvisioningService.create(payload, idempotencyKey);
      if (!result?.organizationId) {
        throw new Error('The request returned without an organization ID. Check the hospital list before retrying.');
      }

      // A successful provisioning must not be reported as failed if refreshing a list fails.
      try {
        await refresh();
      } catch {
        notify('Hospital created, but the list could not refresh.');
      }
      setSelectedId(result.organizationId);
      notify('Hospital created and owner invitation sent. Subscription remains pending.');
      go('hospital-details');
    } catch (reason) {
      setError(reason?.message || 'Provisioning failed. Retry without changing the form to reuse the request key.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <main className="ch-page">
      <header className="ch-page-header">
        <button type="button" className="ch-back" onClick={() => go('hospitals')}>
          <ArrowLeft size={16} aria-hidden="true" /> Back to hospitals
        </button>
        <div className="ch-header-line">
          <div>
            <div className="ch-eyebrow"><Building2 size={14} aria-hidden="true" /> SUPER ADMIN / HOSPITALS</div>
            <h1>Create hospital</h1>
            <p>Register a hospital, configure subscriptions and prepare its owner account.</p>
          </div>
          <span className="ch-header-status"><ShieldCheck size={15} aria-hidden="true" /> Secure provisioning</span>
        </div>
      </header>

      <div className="ch-layout">
        <form id="create-hospital-form" className="ch-form" onSubmit={submit} noValidate>
          {error && <div className="ch-alert" role="alert"><AlertCircle size={18} />{error}</div>}
          {companyError && <div className="ch-alert" role="alert"><AlertCircle size={18} />{companyError}</div>}

          <section className="ch-card" aria-labelledby="ch-hospital-title">
            <SectionHeading id="ch-hospital-title" number="01" icon={Building2} title="Hospital information" description="Basic organization details for the hospital." />
            <div className="ch-fields">
              <InputField id="ch-hospital-name" label="Hospital name" required>
                <input id="ch-hospital-name" required name="name" value={form.name} onChange={update} disabled={saving} placeholder="e.g. City Care Hospital" maxLength={150} />
              </InputField>
              <InputField id="ch-hospital-code" label="Hospital code" required hint="Generated automatically. This six-digit code identifies the hospital.">
                <input id="ch-hospital-code" required name="code" value={form.code} readOnly aria-readonly="true" inputMode="numeric" maxLength={6} />
              </InputField>
              <InputField id="ch-primary-email" label="Primary email" required>
                <input id="ch-primary-email" required name="email" type="email" autoComplete="email" value={form.email} onChange={update} disabled={saving} placeholder="contact@hospital.example" />
              </InputField>
              <InputField id="ch-owner-email" label="HOSPITAL_OWNER email" required hint="An invitation will be emailed so the owner can set a password and sign in.">
                <input id="ch-owner-email" name="ownerEmail" value={form.ownerEmail} onChange={update} type="email" autoComplete="off" disabled={saving} required placeholder="owner@hospital.example" />
              </InputField>
              <InputField id="ch-phone" label="Contact number">
                <input id="ch-phone" name="phone" type="tel" autoComplete="tel" value={form.phone} onChange={update} disabled={saving} placeholder="+91 98765 43210" />
              </InputField>
            </div>
            <div className="ch-subsection-title"><MapPin size={17} aria-hidden="true" /> Address details <span>Optional</span></div>
            <div className="ch-fields">
              <InputField id="ch-address" label="Address line 1">
                <input id="ch-address" name="addressLine1" autoComplete="address-line1" value={form.addressLine1} onChange={update} disabled={saving} placeholder="Street address" />
              </InputField>
              <InputField id="ch-city" label="City">
                <input id="ch-city" name="city" autoComplete="address-level2" value={form.city} onChange={update} disabled={saving} placeholder="City" />
              </InputField>
              <InputField id="ch-state" label="State">
                <input id="ch-state" name="state" autoComplete="address-level1" value={form.state} onChange={update} disabled={saving} placeholder="State" />
              </InputField>
              <InputField id="ch-country" label="Country">
                <input id="ch-country" name="country" autoComplete="country-name" value={form.country} onChange={update} disabled={saving} placeholder="Country" />
              </InputField>
            </div>
          </section>

          <section className="ch-card" aria-labelledby="ch-subscription-title">
            <SectionHeading id="ch-subscription-title" number="02" icon={CreditCard} title="Subscription model" description="Choose whether subscriptions cover the organization or individual branches." />
            <div className="ch-flow-options" role="radiogroup" aria-label="Subscription model">
              <label className={`ch-flow-option ${flow === 'FLOW-01' ? 'is-selected' : ''}`}>
                <input type="radio" name="flow" value="FLOW-01" checked={flow === 'FLOW-01'} onChange={() => changeFlow('FLOW-01')} disabled={saving} />
                <span className="ch-flow-icon"><Building2 size={21} /></span>
                <span className="ch-flow-text"><strong>Single branch</strong><span>FLOW-01</span><small>One organization subscription, one main branch.</small></span>
                <CheckCircle2 className="ch-selected-check" size={19} aria-hidden="true" />
              </label>
              <label className={`ch-flow-option ${flow === 'FLOW-02' ? 'is-selected' : ''}`}>
                <input type="radio" name="flow" value="FLOW-02" checked={flow === 'FLOW-02'} onChange={() => changeFlow('FLOW-02')} disabled={saving} />
                <span className="ch-flow-icon"><GitBranch size={21} /></span>
                <span className="ch-flow-text"><strong>Multiple branches</strong><span>FLOW-02</span><small>Each branch has its own subscription plan.</small></span>
                <CheckCircle2 className="ch-selected-check" size={19} aria-hidden="true" />
              </label>
            </div>
            {flow === 'FLOW-01' && (
              <div className="ch-plan-chooser">
                <InputField id="ch-org-plan" label="Organization subscription plan" required hint="Payment verification will activate the pending subscription.">
                  <select id="ch-org-plan" name="planId" value={form.planId} onChange={update} disabled={saving || loading || !form.companyId || !activePlans.length} required>
                    <option value="">Choose an active plan</option>
                    {activePlans.map((plan) => <option key={plan.id} value={plan.id}>{formatPlan(plan)}</option>)}
                  </select>
                </InputField>
              </div>
            )}

            {!loading && form.companyId && !activePlans.length && (
              <p className="ch-inline-notice" role="status"><Info size={16} /> No active plan exists for this company. Create and activate a plan first.</p>
            )}

            {flow === 'FLOW-02' && <div className="ch-branch-setup" aria-labelledby="ch-branches-title">
            <div className="ch-subsection-title" id="ch-branches-title"><GitBranch size={17} aria-hidden="true" /> Add branches</div>
            <p className="ch-branch-setup-description">Add branches and assign an active plan to each one.</p>
            <div className="ch-branch-list">
              {branches.map((branch, index) => (
                <div className="ch-branch" key={branch.key}>
                  <div className="ch-branch-header">
                    <span className="ch-branch-number"><GitBranch size={16} aria-hidden="true" /> Branch {String(index + 1).padStart(2, '0')}{index === 0 && <small>Main</small>}</span>
                    {flow === 'FLOW-02' && branches.length > 1 && (
                      <button type="button" className="ch-remove" onClick={() => removeBranch(branch.key)} disabled={saving} aria-label={`Remove branch ${index + 1}`}><Trash2 size={16} /> Remove</button>
                    )}
                  </div>
                  <div className="ch-fields">
                    <InputField id={`ch-branch-name-${branch.key}`} label="Branch name" required>
                      <input id={`ch-branch-name-${branch.key}`} required value={branch.name} onChange={(event) => updateBranch(branch.key, 'name', event.target.value)} disabled={saving} placeholder="Branch name" />
                    </InputField>
                    <InputField id={`ch-branch-code-${branch.key}`} label="Branch code" required>
                      <input id={`ch-branch-code-${branch.key}`} required value={branch.code} onChange={(event) => updateBranch(branch.key, 'code', event.target.value)} disabled={saving} placeholder="e.g. BR-001" />
                    </InputField>
                    {flow === 'FLOW-02' && (
                      <div className="ch-field ch-span-full">
                        <label htmlFor={`ch-branch-plan-${branch.key}`}>Subscription plan <span className="ch-required">*</span></label>
                        <select id={`ch-branch-plan-${branch.key}`} required value={branch.planId} onChange={(event) => updateBranch(branch.key, 'planId', event.target.value)} disabled={saving || loading || !form.companyId || !activePlans.length}>
                          <option value="">Select active branch plan</option>
                          {activePlans.map((plan) => <option key={plan.id} value={plan.id}>{formatPlan(plan)}</option>)}
                        </select>
                      </div>
                    )}
                  </div>
                </div>
              ))}
            </div>
            {flow === 'FLOW-02' && (
              <button type="button" className="ch-add" onClick={addBranch} disabled={saving}><Plus size={17} /> Add another branch</button>
            )}
          
          </div>}
            
            <div className="ch-info-strip"><ShieldCheck size={16} /><span>The owner receives an invitation to set a password and sign in. Subscriptions remain pending.</span></div>
          </section>

          

          <div className="ch-actions">
            <button type="button" className="ch-secondary-btn" onClick={() => go('hospitals')} disabled={saving}>Cancel</button>
            <button type="submit" className="ch-primary-btn" disabled={saving || companiesLoading || loading || Boolean(companyError)}>
              {saving ? <LoaderCircle className="ch-spin" size={17} /> : <ShieldCheck size={17} />}
              {saving ? 'Provisioning hospital…' : 'Provision hospital'}
              {!saving && <ChevronRight size={17} />}
            </button>
          </div>
        </form>

        <aside className="ch-aside" aria-label="Live provisioning summary">
          <div className="ch-summary">
            <div className="ch-summary-title"><span className="ch-summary-symbol"><Building2 size={20} /></span><div><strong>Provisioning summary</strong><small>Live review before creating</small></div></div>
            <div className="ch-summary-group"><span>Hospital</span><strong>{form.name.trim() || 'Not entered'}</strong><small>{form.code.trim() || 'Hospital code pending'}</small></div>
            <div className="ch-summary-group"><span>Subscription model</span><strong>{flow === 'FLOW-01' ? 'Organization subscription' : 'Branch subscriptions'}</strong></div>
            <div className="ch-summary-group"><span>Branches ({branches.length})</span>
              {branches.map((branch, index) => <div className="ch-summary-branch" key={branch.key}><span>{branch.name.trim() || `Branch ${index + 1}`}</span><small>{flow === 'FLOW-01' ? (orgPlan?.name || 'Plan pending') : (lookupPlan(branch.planId)?.name || 'Plan pending')}</small></div>)}
            </div>
            <div className="ch-summary-group"><span>Hospital owner</span><strong className="ch-break-word">{form.ownerEmail.trim() || 'Not entered'}</strong></div>
          <div className="ch-summary-footer"><ShieldCheck size={16} /><span>Owner invitation is sent after creation. Subscription stays pending.</span></div>
          </div>
          <p className="ch-sidebar-note"><Info size={15} /> All hospital and subscription permissions must be enforced by the backend.</p>
        </aside>
      </div>
    </main>
  );
}
