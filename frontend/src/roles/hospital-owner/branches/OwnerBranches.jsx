import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Building2,
  Check,
  CheckCircle2,
  Info,
  Plus,
  RefreshCw,
  Send,
  Trash2,
  X,
} from 'lucide-react';
import {
  createOnboarding,
  getOwnerAvailableBranchPlans,
  listBranches,
  listOnboardings,
  removeBranchSetupRequest,
} from '../../../api/owner.api';

const styles = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  PENDING_APPROVAL: 'bg-amber-50 text-amber-700 border-amber-200',
  APPROVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  REJECTED: 'bg-red-50 text-red-700 border-red-200',
  INVITED: 'bg-blue-50 text-blue-700 border-blue-200',
  CANCELLED: 'bg-slate-100 text-slate-600 border-slate-200',
};
const label = (value) => (value || 'UNKNOWN').replaceAll('_', ' ');
const price = (plan) =>
  plan.price == null
    ? 'Price on request'
    : new Intl.NumberFormat(undefined, {
        style: 'currency',
        currency: plan.currencyCode || 'INR',
      }).format(plan.price);
const Badge = ({ status }) => (
  <span
    className={`inline-flex rounded-full border px-2 py-0.5 text-xs font-medium ${styles[status] || 'bg-slate-100 text-slate-700 border-slate-200'}`}
  >
    {label(status)}
  </span>
);
const Field = ({ label: text, required, ...props }) => (
  <label className="text-sm font-medium text-slate-700">
    {text}
    <input
      required={required}
      {...props}
      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2.5"
    />
  </label>
);
const Select = ({ label: text, value, onChange, options }) => (
  <label className="text-sm font-medium text-slate-700">
    {text}
    <select
      value={value}
      onChange={onChange}
      className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2.5"
    >
      {options.map((option) => (
        <option key={option} value={option}>
          {label(option)}
        </option>
      ))}
    </select>
  </label>
);

function PlanCard({ plan, selected, onSelect, monthlyVisitsEstimate, systemUsersEstimate }) {
  const visitsExceedLimit =
    plan.monthlyVisitLimit != null && Number(monthlyVisitsEstimate) > plan.monthlyVisitLimit;
  const usersExceedLimit = plan.userLimit != null && Number(systemUsersEstimate) > plan.userLimit;
  const exceedsUsageLimit = visitsExceedLimit || usersExceedLimit;
  const features = [
    plan.description,
    plan.billingCycle && `${label(plan.billingCycle)} billing`,
    plan.trialDays ? `${plan.trialDays} trial days` : null,
    `Monthly visits: ${plan.monthlyVisitLimit == null ? 'Unlimited' : Number(plan.monthlyVisitLimit).toLocaleString()}`,
    `System users: ${plan.userLimit == null ? 'Unlimited' : Number(plan.userLimit).toLocaleString()}`,
  ].filter(Boolean);
  return (
    <button
      type="button"
      onClick={() => onSelect(plan.id)}
      className={`relative flex min-h-72 flex-col rounded-2xl border p-5 text-left shadow-sm transition duration-200 hover:-translate-y-0.5 hover:shadow-md ${selected ? 'border-blue-600 bg-blue-50/60 ring-2 ring-blue-100' : 'border-slate-200 bg-white'}`}
    >
      {plan.mostPopular === true && (
        <span className="absolute -top-3 left-1/2 -translate-x-1/2 rounded-full bg-blue-600 px-3 py-1 text-[11px] font-bold uppercase tracking-wide text-white">
          Most Popular
        </span>
      )}
      {selected && (
        <span className="absolute right-4 top-4 flex h-6 w-6 items-center justify-center rounded-full bg-blue-600 text-white">
          <Check size={15} />
        </span>
      )}
      <p className="pr-8 text-lg font-bold text-slate-900">{plan.name}</p>
      <p className="mt-2 text-2xl font-bold text-blue-700">{price(plan)}</p>
      <p className="mt-1 text-xs font-semibold uppercase tracking-wide text-slate-500">
        {label(plan.billingCycle)}
      </p>
      <p className="mt-4 min-h-10 text-sm text-slate-600">
        {plan.description || 'Plan details supplied by your hospital platform.'}
      </p>
      <ul className="mt-4 space-y-2 text-sm text-slate-700">
        {features.map((feature) => (
          <li key={feature} className="flex gap-2">
            <Check size={16} className="mt-0.5 shrink-0 text-emerald-600" />
            {feature}
          </li>
        ))}
      </ul>
      {exceedsUsageLimit && (
        <p className="mt-3 rounded-lg bg-amber-50 p-2 text-xs font-medium text-amber-800">
          Your estimates exceed this plan&apos;s{' '}
          {visitsExceedLimit && usersExceedLimit
            ? 'visit and user'
            : visitsExceedLimit
              ? 'visit'
              : 'user'}{' '}
          limit. A verification visit will be requested.
        </p>
      )}
      <span
        className={`mt-auto block rounded-lg px-3 py-2.5 text-center text-sm font-semibold ${selected ? 'bg-blue-600 text-white' : 'border border-blue-200 text-blue-700'}`}
      >
        {selected ? 'Selected plan' : 'Select plan'}
      </span>
    </button>
  );
}

export function Wizard({ onClose }) {
  const cache = useQueryClient();
  const [step, setStep] = useState(1);
  const [form, setForm] = useState({
    branchName: '',
    branchCode: '',
    branchType: 'Hospital',
    phone: '',
    email: '',
    addressLine1: '',
    city: '',
    state: '',
    postalCode: '',
    mapsLink: '',
    registrationNumber: '',
    admitsPatients: null,
    monthlyVisitsEstimate: '',
    systemUsersEstimate: '',
    visitContactName: '',
    visitContactMobile: '',
    notes: '',
    planId: '',
  });
  const [result, setResult] = useState(null);
  const plans = useQuery({
    queryKey: ['owner', 'available-branch-plans'],
    queryFn: getOwnerAvailableBranchPlans,
  });
  const submit = useMutation({
    mutationFn: () =>
      createOnboarding(
        Object.fromEntries(Object.entries(form).filter(([, value]) => value !== '')),
      ),
    onSuccess: (data) => {
      setResult(data);
      cache.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
      cache.invalidateQueries({ queryKey: ['owner', 'branches'] });
      setStep(3);
    },
  });
  const set = (field) => (event) => setForm((old) => ({ ...old, [field]: event.target.value }));
  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/50 sm:items-center sm:p-6">
      <div className="max-h-[94vh] w-full max-w-5xl overflow-y-auto rounded-t-2xl bg-white p-6 shadow-xl sm:rounded-2xl">
        <div className="flex justify-between gap-3">
          <div>
            <h2 className="text-xl font-bold text-slate-900">Add a new branch</h2>
            <p className="mt-1 text-sm text-slate-500">
              Request branch setup with an authorized subscription plan.
            </p>
          </div>
          <button
            onClick={onClose}
            aria-label="Close"
            className="rounded-lg p-2 text-slate-400 hover:bg-slate-100"
          >
            <X size={20} />
          </button>
        </div>
        <div className="mt-6 grid grid-cols-3 gap-2">
          {[
            ['1', 'Branch details'],
            ['2', 'Select subscription'],
            ['3', 'Submitted'],
          ].map(([number, text], index) => (
            <div key={number} className="flex items-center gap-2">
              <span
                className={`flex h-7 w-7 items-center justify-center rounded-full text-xs font-bold ${step >= index + 1 ? 'bg-blue-600 text-white' : 'bg-slate-100 text-slate-500'}`}
              >
                {step > index + 1 ? <Check size={15} /> : number}
              </span>
              <span
                className={`hidden text-xs font-semibold sm:block ${step >= index + 1 ? 'text-blue-700' : 'text-slate-500'}`}
              >
                {text}
              </span>
            </div>
          ))}
        </div>
        {submit.isError && (
          <div
            role="alert"
            className="mt-5 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800"
          >
            <p>{submit.error?.message || 'Unable to submit branch request.'}</p>
            {submit.error?.details?.length > 0 && (
              <ul className="mt-2 list-disc pl-5">
                {submit.error.details.map((detail) => (
                  <li key={detail}>{detail}</li>
                ))}
              </ul>
            )}
          </div>
        )}
        {step === 1 && (
          <form
            className="mt-6 space-y-6"
            onSubmit={(event) => {
              event.preventDefault();
              setStep(2);
            }}
          >
            <section>
              <h3 className="font-bold text-slate-900">Branch Information</h3>
              <div className="mt-3 grid gap-4 sm:grid-cols-2">
                <Field
                  label="Branch Name *"
                  required
                  value={form.branchName}
                  onChange={set('branchName')}
                />
                <Select
                  label="Branch Type *"
                  value={form.branchType}
                  onChange={set('branchType')}
                  options={['Hospital', 'Clinic', 'Diagnostic Center', 'Other']}
                />
                <Field
                  label="Contact Number *"
                  required
                  value={form.phone}
                  onChange={set('phone')}
                />
                <Field
                  label="Official Email"
                  type="email"
                  value={form.email}
                  onChange={set('email')}
                />
                <fieldset className="sm:col-span-2">
                  <legend className="text-sm font-medium text-slate-700">
                    Do you admit patients? <span className="text-red-600">*</span>
                  </legend>
                  <div className="mt-2 flex gap-3">
                    {[
                      ['true', 'Yes'],
                      ['false', 'No'],
                    ].map(([value, text]) => (
                      <label
                        key={value}
                        className={`flex min-w-28 cursor-pointer items-center justify-center gap-2 rounded-lg border px-4 py-3 text-sm font-medium transition ${String(form.admitsPatients) === value ? 'border-blue-600 bg-blue-50 text-blue-700 ring-2 ring-blue-100' : 'border-slate-300 text-slate-700 hover:bg-slate-50'}`}
                      >
                        <input
                          required={form.admitsPatients === null}
                          type="radio"
                          name="admitsPatients"
                          value={value}
                          checked={String(form.admitsPatients) === value}
                          onChange={() =>
                            setForm((old) => ({ ...old, admitsPatients: value === 'true' }))
                          }
                          className="accent-blue-600"
                        />
                        {text}
                      </label>
                    ))}
                  </div>
                </fieldset>
                <Field
                  label="Monthly visits *"
                  required
                  type="number"
                  min="0"
                  placeholder="e.g. 1000"
                  value={form.monthlyVisitsEstimate}
                  onChange={set('monthlyVisitsEstimate')}
                />
                <Field
                  label="System users (employees & management) *"
                  required
                  type="number"
                  min="0"
                  placeholder="e.g. 25"
                  value={form.systemUsersEstimate}
                  onChange={set('systemUsersEstimate')}
                />
              </div>
              <p className="mt-2 text-xs text-slate-500">
                Enter the estimated monthly patient visits and the employees/managers who will use
                this system. Actual usage is tracked after the branch starts operating.
              </p>
              <p className="mt-1 text-xs text-slate-500">
                A verification visit is required for patient admissions or if monthly visits or
                system users exceed the selected plan limits.
              </p>
            </section>
            <section>
              <h3 className="font-bold text-slate-900">Branch Address</h3>
              <div className="mt-3 grid gap-4 sm:grid-cols-2">
                <Field
                  label="Complete Address *"
                  required
                  value={form.addressLine1}
                  onChange={set('addressLine1')}
                />
                <Field label="City *" required value={form.city} onChange={set('city')} />
                <Field label="State *" required value={form.state} onChange={set('state')} />
                <Field
                  label="PIN Code *"
                  required
                  value={form.postalCode}
                  onChange={set('postalCode')}
                />
                <Field label="Google Maps Link" value={form.mapsLink} onChange={set('mapsLink')} />
                <Field
                  label="Registration Number"
                  value={form.registrationNumber}
                  onChange={set('registrationNumber')}
                />
              </div>
            </section>
            <section>
              <h3 className="font-bold text-slate-900">Visit Process</h3>
              <div className="mt-3 grid gap-4 sm:grid-cols-2">
                <Field
                  label="Contact Person Name"
                  value={form.visitContactName}
                  onChange={set('visitContactName')}
                />
                <Field
                  label="Contact Mobile"
                  value={form.visitContactMobile}
                  onChange={set('visitContactMobile')}
                />
              </div>
              <label className="mt-3 block text-sm font-medium text-slate-700">
                Additional Requirements / Notes
                <textarea
                  value={form.notes}
                  onChange={set('notes')}
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2.5"
                  rows="3"
                />
              </label>
            </section>
            <button className="w-full rounded-lg bg-blue-600 px-4 py-3 text-sm font-semibold text-white hover:bg-blue-700">
              Continue to subscription
            </button>
          </form>
        )}
        {step === 2 && (
          <div className="mt-6">
            <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
              <div>
                <h3 className="text-lg font-bold text-slate-900">Select subscription</h3>
                <p className="text-sm text-slate-500">
                  Live plans and prices are loaded from the authorized catalog.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setStep(1)}
                className="text-sm font-semibold text-blue-700 underline"
              >
                Back to details
              </button>
            </div>
            <div className="mb-5 grid gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm sm:grid-cols-2">
              <p className="text-slate-600">
                Monthly visits estimate{' '}
                <strong className="ml-1 text-slate-900">
                  {Number(form.monthlyVisitsEstimate || 0).toLocaleString()}
                </strong>
              </p>
              <p className="text-slate-600">
                System users estimate{' '}
                <strong className="ml-1 text-slate-900">
                  {Number(form.systemUsersEstimate || 0).toLocaleString()}
                </strong>
              </p>
            </div>
            {plans.isLoading && (
              <p className="rounded-lg border p-5 text-sm text-slate-500">
                Loading available plansâ€¦
              </p>
            )}
            {plans.isError && (
              <p className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800">
                Unable to load available subscriptions.
              </p>
            )}
            {!plans.isLoading && !plans.isError && !plans.data?.length && (
              <p className="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
                No active branch plans are available for your hospital company. Contact Super Admin.
              </p>
            )}
            {Boolean(plans.data?.length) && (
              <div className="grid gap-4 md:grid-cols-3">
                {plans.data.map((plan) => (
                  <PlanCard
                    key={plan.id}
                    plan={plan}
                    selected={form.planId === plan.id}
                    monthlyVisitsEstimate={form.monthlyVisitsEstimate}
                    systemUsersEstimate={form.systemUsersEstimate}
                    onSelect={(planId) => setForm((old) => ({ ...old, planId }))}
                  />
                ))}
              </div>
            )}
            <div className="mt-6 rounded-xl border border-blue-100 bg-blue-50 p-4 text-sm text-slate-700">
              <div className="flex gap-3">
                <Info className="mt-0.5 shrink-0 text-blue-700" size={20} />
                <p>
                  A site visit is required when you admit patients or your monthly visits or system
                  users exceed the selected plan limits. A blank plan limit means unlimited.
                </p>
              </div>
            </div>
            <button
              type="button"
              disabled={!form.planId || submit.isPending}
              onClick={() => submit.mutate()}
              className="mt-4 flex w-full items-center justify-center gap-2 rounded-lg bg-blue-600 px-4 py-3 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            >
              <Send size={16} />
              {submit.isPending ? 'Submitting requestâ€¦' : 'Submit request'}
            </button>
          </div>
        )}
        {step === 3 && (
          <div className="mx-auto max-w-lg py-12 text-center">
            <span className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
              <CheckCircle2 size={32} />
            </span>
            <h3 className="mt-5 text-2xl font-bold text-slate-900">
              Branch Request Submitted Successfully!
            </h3>
            <p className="mt-3 text-sm leading-6 text-slate-600">
              Your request has been received. Our SUPER_ADMIN team will contact you shortly to
              assist with your branch setup.
            </p>
            <p className="mt-3 text-xs text-slate-500">Request status: {label(result?.status)}</p>
            <button
              onClick={onClose}
              className="mt-6 rounded-lg border border-slate-300 px-5 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              Done
            </button>
          </div>
        )}
      </div>
    </div>
  );
}

function RequestRow({ item }) {
  const cache = useQueryClient();
  const remove = useMutation({
    mutationFn: () => removeBranchSetupRequest(item.id),
    onSuccess: () => {
      cache.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
      cache.invalidateQueries({ queryKey: ['owner', 'branches'] });
    },
  });
  const requestRemoval = () => {
    if (window.confirm(`Remove the setup request for ${item.branchName}? This cannot be restored.`))
      remove.mutate();
  };
  return (
    <div className="rounded-lg border border-slate-200 p-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <p className="font-medium text-slate-900">{item.branchName}</p>
          <p className="text-xs text-slate-500">{item.planName || 'Selected plan'}</p>
          {item.scheduledVisitDate && (
            <p className="mt-1 text-xs font-medium text-blue-700">
              Visit scheduled: {new Date(item.scheduledVisitDate).toLocaleDateString()}
              {item.assignedVerificationPerson
                ? ` · ${item.assignedVerificationPerson}`
                : ''} · {label(item.visitStatus)}
            </p>
          )}
          {!item.scheduledVisitDate && item.visitRequired && (
            <p className="mt-1 text-xs text-amber-700">
              A verification visit is required; awaiting Super Admin scheduling.
            </p>
          )}
          {item.status === 'REJECTED' && (
            <p className="mt-1 text-xs text-red-700">
              Reason: {item.rejectionReason || 'Not provided'}
            </p>
          )}
          {remove.isError && (
            <p role="alert" className="mt-1 text-xs text-red-700">
              {remove.error?.message || 'Unable to remove this request.'}
            </p>
          )}
        </div>
        <div className="flex items-center gap-2">
          <Badge status={item.status} />
          {item.status === 'PENDING_APPROVAL' && (
            <button
              onClick={requestRemoval}
              disabled={remove.isPending}
              className="inline-flex items-center gap-1 rounded-lg border border-red-200 px-3 py-1.5 text-xs font-medium text-red-700 hover:bg-red-50 disabled:opacity-50"
            >
              <Trash2 size={14} />
              {remove.isPending ? 'Removing…' : 'Remove'}
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

export default function OwnerBranches() {
  const [open, setOpen] = useState(false);
  const branches = useQuery({
    queryKey: ['owner', 'branches'],
    queryFn: () => listBranches({ page: 0, size: 50 }),
  });
  const onboardings = useQuery({ queryKey: ['owner', 'onboarding'], queryFn: listOnboardings });
  const rows = branches.data?.content || [];
  const visibleOnboardings = (onboardings.data || []).filter((item) => item.status !== 'CANCELLED');
  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Branches</h1>
          <p className="mt-1 text-sm text-slate-500">
            Manage your hospital branches and setup requests.
          </p>
        </div>
        <button
          onClick={() => setOpen(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
        >
          <Plus size={16} />
          Add branch
        </button>
      </div>
      <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex justify-between">
          <h2 className="font-semibold">Active branches</h2>
          <button onClick={() => branches.refetch()} className="text-slate-500">
            <RefreshCw size={16} className={branches.isFetching ? 'animate-spin' : ''} />
          </button>
        </div>
        {branches.isLoading && <p className="mt-4 text-sm text-slate-500">Loading branches…</p>}
        {rows.map((branch) => (
          <div key={branch.id} className="mt-3 flex items-center gap-3 border-t pt-3">
            <Building2 size={18} className="text-slate-500" />
            <div className="flex-1">
              <p className="font-medium">{branch.name}</p>
              <p className="text-xs text-slate-500">{branch.code}</p>
            </div>
            <Badge status={branch.status} />
          </div>
        ))}
      </section>
      <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="font-semibold">Branch setup requests</h2>
        {onboardings.isLoading && <p className="mt-4 text-sm text-slate-500">Loading requests…</p>}
        {!onboardings.isLoading && !visibleOnboardings.length && (
          <p className="mt-4 text-sm text-slate-500">No branch requests yet.</p>
        )}
        <div className="mt-4 space-y-3">
          {visibleOnboardings.map((item) => (
            <RequestRow key={item.id} item={item} />
          ))}
        </div>
      </section>
      {open && <Wizard onClose={() => setOpen(false)} />}
    </div>
  );
}
