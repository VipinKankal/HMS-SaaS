import { useEffect, useMemo, useState } from 'react';
import { ArrowLeft, Building2, Plus, ShieldCheck, Trash2 } from 'lucide-react';
import { Btn, Field, PageHead, Panel } from '../../components/ui';
import { useStore } from '../../context/DemoStore';
import { companyService } from '../../../../services/company';
import { hospitalProvisioningService } from '../../../../services/hospitalProvisioning';

const newBranch = () => ({ name: 'Main Branch', code: '', planId: '' });
const newKey = () =>
  crypto?.randomUUID?.() || `hospital-${Date.now()}-${Math.random().toString(16).slice(2)}`;

export default function CreateHospital({ go }) {
  const { plans, loading, refresh, setSelectedId, notify } = useStore();
  const [companies, setCompanies] = useState([]);
  const [companyError, setCompanyError] = useState('');
  const [flow, setFlow] = useState('FLOW-01');
  const [branches, setBranches] = useState([newBranch()]);
  const [form, setForm] = useState({
    companyId: '',
    name: '',
    code: '',
    email: '',
    phone: '',
    addressLine1: '',
    city: '',
    state: '',
    country: '',
    planId: '',
    ownerEmail: '',
  });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const [idempotencyKey] = useState(newKey);
  const activePlans = useMemo(
    () =>
      plans.filter(
        (plan) =>
          plan.status === 'ACTIVE' && (!form.companyId || plan.companyId === form.companyId),
      ),
    [plans, form.companyId],
  );
  useEffect(() => {
    companyService
      .list({ status: 'ACTIVE', page: 0, size: 200 })
      .then((page) => {
        const items = page.content || page.items || [];
        setCompanies(items);
        if (items.length === 1) setForm((current) => ({ ...current, companyId: items[0].id }));
      })
      .catch((reason) =>
        setCompanyError(reason?.message || 'Authorized companies could not be loaded.'),
      );
  }, []);
  const update = (event) =>
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  const updateBranch = (index, field, value) =>
    setBranches((items) =>
      items.map((item, current) => (current === index ? { ...item, [field]: value } : item)),
    );
  const changeFlow = (next) => {
    setFlow(next);
    if (next === 'FLOW-01') setBranches((items) => [items[0] || newBranch()]);
  };
  const valid =
    form.companyId &&
    form.name.trim() &&
    form.code.trim() &&
    form.email.trim() &&
    form.ownerEmail.trim() &&
    activePlans.length &&
    branches.every(
      (branch) => branch.name.trim() && branch.code.trim() && (flow === 'FLOW-01' || branch.planId),
    );
  const submit = async (event) => {
    event.preventDefault();
    setError('');
    if (!valid) {
      setError('Complete the required hospital, company, branch, plan and owner fields.');
      return;
    }
    const payload = {
      ...form,
      flow,
      planId: flow === 'FLOW-01' ? form.planId : null,
      branches: branches.map((branch) => ({
        ...branch,
        planId: flow === 'FLOW-01' ? null : branch.planId,
      })),
    };
    setSaving(true);
    try {
      const result = await hospitalProvisioningService.create(payload, idempotencyKey);
      await refresh();
      setSelectedId(result.organizationId);
      notify('Hospital provisioned with payment-safe pending subscriptions.');
      go(`hospital-details/${result.organizationId}`);
    } catch (reason) {
      setError(
        reason?.message || 'Hospital provisioning failed. You can safely retry this request.',
      );
    } finally {
      setSaving(false);
    }
  };
  return (
    <>
      <PageHead
        title="Create Hospital"
        description="Create the organization, branches, pending subscriptions and owner invitation intent in one server transaction."
        action={
          <Btn variant="outline" onClick={() => go('hospitals')}>
            <ArrowLeft size={16} /> Hospitals
          </Btn>
        }
      />
      <div className="wizard-layout">
        <Panel className="wizard-main">
          <form className="form-stack" onSubmit={submit}>
            {error && (
              <p className="form-error" role="alert">
                {error}
              </p>
            )}
            {companyError && (
              <p className="form-error" role="alert">
                {companyError}
              </p>
            )}
            <h2>
              <Building2 size={20} /> Hospital information
            </h2>
            <div className="form-grid">
              <Field label="Authorized company">
                <select
                  required
                  name="companyId"
                  value={form.companyId}
                  onChange={update}
                  disabled={!companies.length || saving}
                >
                  <option value="">
                    {companies.length ? 'Select company' : 'No authorized company available'}
                  </option>
                  {companies.map((company) => (
                    <option key={company.id} value={company.id}>
                      {company.name} ({company.code})
                    </option>
                  ))}
                </select>
              </Field>
              <Field label="Hospital name">
                <input required name="name" value={form.name} onChange={update} />
              </Field>
              <Field label="Hospital code">
                <input required name="code" value={form.code} onChange={update} />
              </Field>
              <Field label="Primary email">
                <input required name="email" value={form.email} onChange={update} type="email" />
              </Field>
              <Field label="Phone">
                <input name="phone" value={form.phone} onChange={update} />
              </Field>
            </div>
            <h2>Address</h2>
            <div className="form-grid">
              <Field label="Address line 1">
                <input name="addressLine1" value={form.addressLine1} onChange={update} />
              </Field>
              <Field label="City">
                <input name="city" value={form.city} onChange={update} />
              </Field>
              <Field label="State">
                <input name="state" value={form.state} onChange={update} />
              </Field>
              <Field label="Country">
                <input name="country" value={form.country} onChange={update} />
              </Field>

              
            </div>
            <h2>Provisioning workflow</h2>
            <div className="form-grid">
               <Field label="Subscription model">
              <select
                value={flow}
                onChange={(event) => changeFlow(event.target.value)}
                disabled={saving}
              >
                <option value="FLOW-01">FLOW-01 — organization subscription</option>
                <option value="FLOW-02">FLOW-02 — independent branch subscriptions</option>
              </select>
             </Field>
            </div>
            
           
            <h2>{flow === 'FLOW-01' ? 'Main branch' : 'Branches'}</h2>
            {branches.map((branch, index) => (
              <div className="form-grid" key={index}>
                <Field label={`Branch ${index + 1} name`}>
                  <input
                    value={branch.name}
                    onChange={(event) => updateBranch(index, 'name', event.target.value)}
                    required
                  />
                </Field>
                <Field label={`Branch ${index + 1} code`}>
                  <input
                    value={branch.code}
                    onChange={(event) => updateBranch(index, 'code', event.target.value)}
                    required
                  />
                </Field>
                {flow === 'FLOW-02' && (
                  <Field label={`Branch ${index + 1} plan`}>
                    <select
                      value={branch.planId}
                      onChange={(event) => updateBranch(index, 'planId', event.target.value)}
                      required
                    >
                      <option value="">Select active plan</option>
                      {activePlans.map((plan) => (
                        <option key={plan.id} value={plan.id}>
                          {plan.name} — {plan.currencyCode} {plan.price}/{plan.billingCycle}
                        </option>
                      ))}
                    </select>
                  </Field>
                )}
                {flow === 'FLOW-02' && branches.length > 1 && (
                  <Btn
                    type="button"
                    variant="outline"
                    onClick={() =>
                      setBranches((items) => items.filter((_, current) => current !== index))
                    }
                  >
                    <Trash2 size={15} /> Remove
                  </Btn>
                )}
              </div>
            ))}
            {flow === 'FLOW-02' && (
              <Btn
                type="button"
                variant="outline"
                onClick={() => setBranches((items) => [...items, { ...newBranch(), name: '' }])}
              >
                <Plus size={16} /> Add branch
              </Btn>
            )}
            <h2>Plan and primary owner</h2>
            <div className="form-grid">
              {flow === 'FLOW-01' && (
                <Field label="Organization subscription plan">
                  <select
                    required
                    name="planId"
                    value={form.planId}
                    onChange={update}
                    disabled={loading || !activePlans.length}
                  >
                    <option value="">Select active plan</option>
                    {activePlans.map((plan) => (
                      <option key={plan.id} value={plan.id}>
                        {plan.name} — {plan.currencyCode} {plan.price}/{plan.billingCycle}
                      </option>
                    ))}
                  </select>
                </Field>
              )}
              <Field label="Primary HOSPITAL_OWNER email">
                <input
                  required
                  name="ownerEmail"
                  value={form.ownerEmail}
                  onChange={update}
                  type="email"
                />
              </Field>
            </div>
            {!loading && form.companyId && !activePlans.length && (
              <p className="form-error">
                No active plans are available for this company. Create and activate a plan first.
              </p>
            )}
            <Btn type="submit" disabled={!valid || saving || !!companyError}>
              <ShieldCheck size={16} />
              {saving ? 'Provisioning…' : 'Provision Hospital'}
            </Btn>
          </form>
        </Panel>

      </div>
    </>
  );
}
