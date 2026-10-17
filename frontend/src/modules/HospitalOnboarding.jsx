import { useMemo, useState, useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, Navigate } from 'react-router-dom';
import { companyService } from '../services/company';
import { planService } from '../services/plan';
import { organizationService } from '../services/organization';
import { branchService } from '../services/branch';
import { subscriptionService } from '../services/subscription';
import { invitationService } from '../services/invitation';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import AccessDenied from '../components/AccessDenied';
import { useSession } from '../hooks/useSession';
import { useNavigate } from 'react-router-dom';

const STEPS = [
  'My Company',
  'Select Plan',
  'Create Hospital',
  'Branches',
  'Success',
  'Invite Owner',
];

const TIMEZONES = [
  { value: 'Asia/Kolkata', label: 'Asia/Kolkata' },
  { value: 'UTC', label: 'UTC' },
  { value: 'Asia/Dubai', label: 'Asia/Dubai' },
  { value: 'Europe/London', label: 'Europe/London' },
  { value: 'America/New_York', label: 'America/New_York' },
];

const CURRENCIES = [
  { value: 'INR', label: 'INR' },
  { value: 'USD', label: 'USD' },
  { value: 'EUR', label: 'EUR' },
  { value: 'GBP', label: 'GBP' },
];

const emptyBranch = () => ({
  name: '',
  code: '',
  email: '',
  phone: '',
  city: '',
  timezone: 'Asia/Kolkata',
  status: 'ACTIVE',
});

const emptyHospital = () => ({
  name: '',
  code: '',
  legalName: '',
  email: '',
  phone: '',
  addressLine1: '',
  addressLine2: '',
  city: '',
  state: '',
  country: '',
  postalCode: '',
  timezone: 'Asia/Kolkata',
  currencyCode: 'INR',
  status: 'ACTIVE',
});

export default function HospitalOnboarding() {
  const { roles } = useSession();
  const canManage = roles.includes('SUPER_ADMIN');

  const [step, setStep] = useState(0);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [info, setInfo] = useState(null);
  const [completedFlow, setCompletedFlow] = useState(null);

  // Wizard data
  const [plan, setPlan] = useState(null);
  const [organizationDraft, setOrganizationDraft] = useState(emptyHospital());
  const [organization, setOrganization] = useState(null);
  const [branchMode, setBranchMode] = useState('single');
  const [singleBranch, setSingleBranch] = useState(emptyBranch());
  const [multiBranches, setMultiBranches] = useState([emptyBranch(), emptyBranch()]);
  const [createdBranches, setCreatedBranches] = useState([]);
  const [subscriptions, setSubscriptions] = useState([]);
  const [inviteEmail, setInviteEmail] = useState('');
  const [createdInvitation, setCreatedInvitation] = useState(null);
  const navigate = useNavigate();

  const companyQuery = useQuery({
    queryKey: ['company', 'current'],
    queryFn: () => companyService.current(),
    enabled: canManage,
  });
  const company = companyQuery.data || null;

  const plansQuery = useQuery({
    queryKey: ['plans', company?.id, 'ACTIVE'],
    queryFn: () => planService.list({ companyId: company.id, status: 'ACTIVE', page: 0, size: 100 }),
    enabled: canManage && !!company?.id,
  });
  const plans = plansQuery.data?.content ?? [];

  const subscriptionScope = useMemo(() => {
    if (branchMode === 'multiple') {
      return { label: 'Branch-level', detail: 'Each branch carries its own subscription.' };
    }
    return { label: 'Hospital (organization)-level', detail: 'One subscription covers the single branch / hospital.' };
  }, [branchMode]);

  if (!canManage) return <AccessDenied />;

  const go = (n) => {
    setError(null);
    setInfo(null);
    setStep(n);
  };

  const updateMulti = (index, patch) => {
    setMultiBranches((prev) =>
      prev.map((b, i) => (i === index ? { ...b, ...patch } : b))
    );
  };

  // ---- Step 3: create hospital ------------------------------------------------
  const submitHospital = async (event) => {
    event.preventDefault();
    setError(null);
    const trimmed = {
      ...organizationDraft,
      name: organizationDraft.name.trim(),
      code: organizationDraft.code.trim().toUpperCase(),
      email: organizationDraft.email.trim(),
    };
    if (!trimmed.name || !trimmed.code || !trimmed.email) {
      setError('Hospital name, code and email are required.');
      return;
    }
    setBusy(true);
    try {
      const created = await organizationService.create({
        ...trimmed,
        companyId: company.id,
      });
      setOrganization(created);
      setStep(3);
    } catch (err) {
      setError(err.message || 'Failed to create hospital.');
    } finally {
      setBusy(false);
    }
  };

  // ---- Step 4: create branches + subscription(s) ------------------------------
  const submitBranches = async (event) => {
    event.preventDefault();
    setError(null);
    if (!organization) return;
    setBusy(true);
    try {
      const toCreate =
        branchMode === 'single'
          ? [singleBranch]
          : multiBranches;

      // Validate
      for (const b of toCreate) {
        if (!b.name.trim() || !b.code.trim()) {
          setError('Each branch needs a name and code.');
          return;
        }
      }
      if (branchMode === 'multiple' && multiBranches.length < 2) {
        setError('Multiple-branch hospitals need at least 2 branches.');
        return;
      }

      // Create branches
      const created = [];
      for (const b of toCreate) {
        const createdBranch = await branchService.create({
          organizationId: organization.id,
          name: b.name.trim(),
          code: b.code.trim().toUpperCase(),
          email: b.email?.trim() || undefined,
          phone: b.phone?.trim() || undefined,
          city: b.city?.trim() || undefined,
          timezone: b.timezone,
          status: b.status || 'ACTIVE',
        });
        created.push(createdBranch);
      }
      setCreatedBranches(created);

      // Create subscription(s) per the resolved scope
      if (plan) {
        const subs = [];
        if (branchMode === 'multiple') {
          for (const b of created) {
            subs.push(
              await subscriptionService.create({
                organizationId: organization.id,
                branchId: b.id,
                planId: plan.id,
                status: 'TRIAL',
                startAt: new Date().toISOString(),
              })
            );
          }
        } else {
          // Single branch scope: hospital-level, do NOT require branchId.
          subs.push(
            await subscriptionService.create({
              organizationId: organization.id,
              branchId: null,
              planId: plan.id,
              status: 'TRIAL',
              startAt: new Date().toISOString(),
            })
          );
        }
        setSubscriptions(subs);
      }
      setStep(4);
    } catch (err) {
      setError(err.message || 'Failed to create branches / subscription.');
    } finally {
      setBusy(false);
    }
  };

  // ---- Step 5: send owner invitation ------------------------------------------
  const submitInvitation = async (event) => {
    event.preventDefault();
    setError(null);
    if (!inviteEmail.trim()) {
      setError('Owner email is required.');
      return;
    }
    setBusy(true);
    try {
      const invitation = await invitationService.create({
        organizationId: organization.id,
        email: inviteEmail.trim(),
        roleCode: 'HOSPITAL_OWNER',
      });
      setCreatedInvitation(invitation);
      setInfo('Invitation sent. The owner can accept it via the link below.');
      // After sending owner invitation, transition to admin invitation step
      // or navigate to owner dashboard depending on flow
      setStep(5);
    } catch (err) {
      setError(err.message || 'Failed to send invitation.');
    } finally {
      setBusy(false);
    }
  };

  // ===========================================================================
  return (
    <div className="max-w-4xl mx-auto">
      <header className="mb-6">
        <h1 className="text-2xl font-bold text-slate-900">Hospital Onboarding</h1>
        <p className="text-slate-600 mt-1">
          Set up a new hospital, choose a subscription plan, add branches and invite the owner.
        </p>
      </header>

      <Stepper step={step} />

      <div className="mt-8 bg-white rounded-xl shadow p-6">
        {error && (
          <div className="mb-4 rounded-md bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700" role="alert">
            {error}
          </div>
        )}
        {info && (
          <div className="mb-4 rounded-md bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-700">
            {info}
          </div>
        )}

        {step === 0 && <StepCompany company={company} loading={companyQuery.isLoading} onNext={() => go(1)} />}
        {step === 1 && (
          <StepPlan
            plans={plans}
            loading={plansQuery.isLoading}
            selected={plan}
            onSelect={setPlan}
            onNext={() => go(2)}
            onBack={() => go(0)}
          />
        )}
        {step === 2 && (
          <StepHospital
            company={company}
            value={organizationDraft}
            onChange={setOrganizationDraft}
            busy={busy}
            onSubmit={submitHospital}
            onBack={() => go(1)}
          />
        )}
        {step === 3 && (
          <StepBranches
            mode={branchMode}
            onModeChange={setBranchMode}
            singleBranch={singleBranch}
            onSingleChange={setSingleBranch}
            multiBranches={multiBranches}
            onMultiChange={updateMulti}
            onAddBranch={() => setMultiBranches((p) => [...p, emptyBranch()])}
            onRemoveBranch={(i) => setMultiBranches((p) => p.filter((_, idx) => idx !== i))}
            scope={subscriptionScope}
            busy={busy}
            onSubmit={submitBranches}
            onBack={() => go(2)}
          />
        )}
        {step === 4 && (
          <StepSuccess
            organization={organization}
            plan={plan}
            branches={createdBranches}
            subscriptions={subscriptions}
            branchMode={branchMode}
            onNext={() => go(5)}
          />
        )}
        {step === 5 && (
          <StepInvite
            email={inviteEmail}
            onEmailChange={setInviteEmail}
            invitation={createdInvitation}
            busy={busy}
            onSubmit={submitInvitation}
            onSkip={() => go(4)}
          />
        )}
      </div>
    </div>
  );
}

function Stepper({ step }) {
  return (
    <ol className="flex items-center gap-2 text-sm">
      {STEPS.map((label, i) => {
        const state = i === step ? 'active' : i < step ? 'done' : 'todo';
        return (
          <li key={label} className="flex items-center gap-2">
            <span
              className={`flex h-7 w-7 items-center justify-center rounded-full text-xs font-semibold ${
                state === 'active'
                  ? 'bg-brand-600 text-white'
                  : state === 'done'
                    ? 'bg-emerald-600 text-white'
                    : 'bg-slate-200 text-slate-600'
              }`}
            >
              {i + 1}
            </span>
            <span className={state === 'active' ? 'text-slate-900 font-medium' : 'text-slate-500'}>
              {label}
            </span>
            {i < STEPS.length - 1 && <span className="h-px w-6 bg-slate-200" />}
          </li>
        );
      })}
    </ol>
  );
}

function StepCompany({ company, loading, onNext }) {
  if (loading) return <p className="text-slate-500">Loading company…</p>;
  if (!company) return <p className="text-slate-600">No company is bound to this account.</p>;
  return (
    <section>
      <h2 className="text-lg font-semibold text-slate-900 mb-4">My Company</h2>
      <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Field label="Company name" value={company.name} />
        <Field label="Code" value={company.code} />
        <Field label="Email" value={company.email} />
        <Field label="Timezone" value={company.timezone} />
        <Field label="Currency" value={company.currencyCode} />
        <Field label="Status" value={company.status} />
      </dl>
      <div className="mt-6 flex justify-end">
        <Button variant="primary" onClick={onNext}>
          Continue to Plan Selection
        </Button>
      </div>
    </section>
  );
}

function StepPlan({ plans, loading, selected, onSelect, onNext, onBack }) {
  return (
    <section>
      <h2 className="text-lg font-semibold text-slate-900 mb-1">Select Subscription Plan</h2>
      <p className="text-sm text-slate-600 mb-4">
        The chosen plan is recorded as onboarding intent and applied once the hospital and its
        branches exist.
      </p>

      {loading && <p className="text-slate-500">Loading plans…</p>}

      {!loading && plans.length === 0 && (
        <div className="rounded-md border border-dashed border-slate-300 p-6 text-center">
          <p className="text-slate-700 font-medium">No subscription plans available</p>
          <p className="text-sm text-slate-500 mt-1">
            Ask a company administrator to create an active plan before selecting one.
          </p>
          <div className="mt-4">
            <Button as="a" href="/internal/saas/companies" variant="primary">
              Go to Plan Management
            </Button>
          </div>
        </div>
      )}

      {!loading && plans.length > 0 && (
        <ul className="space-y-3">
          {plans.map((p) => (
            <li
              key={p.id}
              onClick={() => onSelect(p)}
              className={`cursor-pointer rounded-md border p-4 transition-colors ${
                selected?.id === p.id
                  ? 'border-brand-600 bg-brand-50'
                  : 'border-slate-200 hover:border-slate-300'
              }`}
            >
              <div className="flex items-center justify-between">
                <div>
                  <p className="font-medium text-slate-900">{p.name}</p>
                  <p className="text-xs text-slate-500">{p.code}</p>
                </div>
                <div className="text-right">
                  <p className="font-semibold text-slate-900">
                    {p.price} {p.currencyCode}
                  </p>
                  <p className="text-xs text-slate-500">{p.billingCycle}</p>
                </div>
              </div>
              {p.description && <p className="mt-2 text-sm text-slate-600">{p.description}</p>}
            </li>
          ))}
        </ul>
      )}

      <div className="mt-6 flex justify-between">
        <Button variant="secondary" onClick={onBack}>
          Back
        </Button>
        <Button variant="primary" onClick={onNext}>
          Continue to Hospital
        </Button>
      </div>
    </section>
  );
}

function StepHospital({ company, value, onChange, busy, onSubmit, onBack }) {
  const set = (field) => (e) => onChange({ ...value, [field]: e.target.value });
  return (
    <section>
      <h2 className="text-lg font-semibold text-slate-900 mb-4">Create Hospital</h2>
      <form onSubmit={onSubmit} className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Input
          label="Hospital name"
          value={value.name}
          onChange={set('name')}
          placeholder="City General Hospital"
        />
        <Input
          label="Hospital code"
          value={value.code}
          onChange={set('code')}
          placeholder="CITY"
        />
        <Input label="Legal name" value={value.legalName} onChange={set('legalName')} />
        <Input label="Email" type="email" value={value.email} onChange={set('email')} />
        <Input label="Phone" value={value.phone} onChange={set('phone')} />
        <Select
          label="Timezone"
          value={value.timezone}
          onChange={(v) => onChange({ ...value, timezone: v })}
          options={TIMEZONES}
        />
        <Select
          label="Currency"
          value={value.currencyCode}
          onChange={(v) => onChange({ ...value, currencyCode: v })}
          options={CURRENCIES}
        />
        <Select
          label="Status"
          value={value.status}
          onChange={(v) => onChange({ ...value, status: v })}
          options={[
            { value: 'ACTIVE', label: 'ACTIVE' },
            { value: 'INACTIVE', label: 'INACTIVE' },
          ]}
        />
        <Input
          label="Address line 1"
          value={value.addressLine1}
          onChange={set('addressLine1')}
        />
        <Input
          label="Address line 2"
          value={value.addressLine2}
          onChange={set('addressLine2')}
        />
        <Input label="City" value={value.city} onChange={set('city')} />
        <Input label="State" value={value.state} onChange={set('state')} />
        <Input label="Country" value={value.country} onChange={set('country')} />
        <Input label="Postal code" value={value.postalCode} onChange={set('postalCode')} />
        <input type="hidden" value={company?.id || ''} readOnly />

        <div className="sm:col-span-2 flex justify-between mt-2">
          <Button variant="secondary" onClick={onBack}>
            Back
          </Button>
          <Button variant="primary" type="submit" disabled={busy}>
            {busy ? 'Creating…' : 'Create Hospital'}
          </Button>
        </div>
      </form>
    </section>
  );
}

function StepBranches({
  mode,
  onModeChange,
  singleBranch,
  onSingleChange,
  multiBranches,
  onMultiChange,
  onAddBranch,
  onRemoveBranch,
  scope,
  busy,
  onSubmit,
  onBack,
}) {
  return (
    <section>
      <h2 className="text-lg font-semibold text-slate-900 mb-1">Branches</h2>
      <p className="text-sm text-slate-600 mb-4">
        Choose how the hospital is configured. The subscription scope follows this choice.
      </p>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 mb-6">
        {[
          { value: 'single', title: 'Single branch', desc: 'One location. Subscription at hospital level.' },
          { value: 'multiple', title: 'Multiple branches', desc: '2+ locations. Each branch has its own subscription.' },
        ].map((opt) => (
          <label
            key={opt.value}
            className={`cursor-pointer rounded-md border p-4 transition-colors ${
              mode === opt.value ? 'border-brand-600 bg-brand-50' : 'border-slate-200 hover:border-slate-300'
            }`}
          >
            <div className="flex items-start gap-3">
              <input
                type="radio"
                name="branchMode"
                checked={mode === opt.value}
                onChange={() => onModeChange(opt.value)}
                className="mt-1"
              />
              <div>
                <p className="font-medium text-slate-900">{opt.title}</p>
                <p className="text-sm text-slate-500">{opt.desc}</p>
              </div>
            </div>
          </label>
        ))}
      </div>

      <div className="rounded-md bg-slate-50 border border-slate-200 px-4 py-3 text-sm text-slate-700 mb-6">
        <span className="font-medium">Subscription scope: {scope.label}.</span> {scope.detail}
      </div>

      <form onSubmit={onSubmit}>
        {mode === 'single' && (
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <BranchFields
              value={singleBranch}
              onChange={(patch) => onSingleChange({ ...singleBranch, ...patch })}
            />
          </div>
        )}

        {mode === 'multiple' && (
          <div className="space-y-6">
            {multiBranches.map((b, i) => (
              <div key={i} className="rounded-md border border-slate-200 p-4">
                <div className="flex items-center justify-between mb-3">
                  <p className="font-medium text-slate-900">Branch {i + 1}</p>
                  {multiBranches.length > 2 && (
                    <Button variant="danger" size="sm" type="button" onClick={() => onRemoveBranch(i)}>
                      Remove
                    </Button>
                  )}
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <BranchFields value={b} onChange={(patch) => onMultiChange(i, patch)} />
                </div>
              </div>
            ))}
            <Button variant="secondary" type="button" onClick={onAddBranch}>
              + Add another branch
            </Button>
          </div>
        )}

        <div className="mt-6 flex justify-between">
          <Button variant="secondary" onClick={onBack}>
            Back
          </Button>
          <Button variant="primary" type="submit" disabled={busy}>
            {busy ? 'Creating…' : 'Continue'}
          </Button>
        </div>
      </form>
    </section>
  );
}

function BranchFields({ value, onChange }) {
  const set = (field) => (e) => onChange({ [field]: e.target.value });
  return (
    <>
      <Input label="Branch name" value={value.name} onChange={set('name')} />
      <Input label="Branch code" value={value.code} onChange={set('code')} />
      <Input label="Email" type="email" value={value.email || ''} onChange={set('email')} />
      <Input label="Phone" value={value.phone || ''} onChange={set('phone')} />
      <Input label="City" value={value.city || ''} onChange={set('city')} />
      <Select
        label="Timezone"
        value={value.timezone}
        onChange={(v) => onChange({ timezone: v })}
        options={TIMEZONES}
      />
    </>
  );
}

function StepSuccess({ organization, plan, branches, subscriptions, branchMode, onNext }) {
  return (
    <section>
      <div className="rounded-md bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-700 mb-6">
        Hospital created successfully.
      </div>
      <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 mb-6">
        <Field label="Hospital" value={organization?.name} />
        <Field label="Code" value={organization?.code} />
        <Field label="Subscription plan" value={plan ? plan.name : 'None'} />
        <Field label="Branch configuration" value={branchMode === 'multiple' ? 'Multiple branches' : 'Single branch'} />
      </dl>

      <h3 className="font-medium text-slate-900 mb-2">Branches</h3>
      <ul className="mb-6 space-y-1 text-sm text-slate-700">
        {branches.length === 0 && <li>No branches created.</li>}
        {branches.map((b) => (
          <li key={b.id}>
            {b.name} <span className="text-slate-500">({b.code})</span>
          </li>
        ))}
      </ul>

      <h3 className="font-medium text-slate-900 mb-2">Subscriptions</h3>
      <ul className="mb-6 space-y-1 text-sm text-slate-700">
        {subscriptions.length === 0 && <li>No subscription was created.</li>}
        {subscriptions.map((s) => (
          <li key={s.id} className="flex items-center gap-2">
            <span className="rounded bg-slate-100 px-2 py-0.5 text-xs">{s.status}</span>
            {branchMode === 'multiple'
              ? `Branch subscription (${branches.find((b) => b.id === s.branchId)?.code || s.branchId})`
              : 'Hospital-level subscription'}
          </li>
        ))}
      </ul>

      <div className="flex justify-end">
        <Button variant="primary" onClick={onNext}>
          Continue to Owner Invitation
        </Button>
      </div>
    </section>
  );
}

function StepInvite({ email, onEmailChange, invitation, busy, onSubmit, onSkip }) {
  const [copied, setCopied] = useState(false);
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(invitation.inviteUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      /* clipboard unavailable */
    }
  };
  return (
    <section>
      <h2 className="text-lg font-semibold text-slate-900 mb-4">Send Hospital Owner Invitation</h2>

      {!invitation && (
        <form onSubmit={onSubmit} className="max-w-md">
          <Input
            label="Owner email"
            type="email"
            value={email}
            onChange={(e) => onEmailChange(e.target.value)}
            placeholder="owner@hospital.com"
          />
          <div className="mt-4 flex justify-between">
            <Button variant="secondary" type="button" onClick={onSkip}>
              Skip
            </Button>
            <Button variant="primary" type="submit" disabled={busy}>
              {busy ? 'Sending…' : 'Send Invitation Link'}
            </Button>
          </div>
        </form>
      )}

      {invitation && (
        <div>
          <p className="text-sm text-slate-600 mb-3">
            Invitation sent to <span className="font-medium">{invitation.email}</span>.
          </p>
          <div className="rounded-md bg-slate-50 border border-slate-200 px-4 py-3 flex items-center gap-3">
            <code className="text-xs break-all text-slate-700">{invitation.inviteUrl}</code>
            <Button variant="secondary" size="sm" type="button" onClick={copy}>
              {copied ? 'Copied' : 'Copy'}
            </Button>
          </div>
          <div className="mt-6">
            <Link to="/internal/saas/companies" className="text-brand-600 hover:underline text-sm">
              Done
            </Link>
          </div>
        </div>
      )}
    </section>
  );
}

function Field({ label, value }) {
  return (
    <div>
      <dt className="text-sm text-slate-500">{label}</dt>
      <dd className="text-sm font-medium text-slate-900">{value || '—'}</dd>
    </div>
  );
}
