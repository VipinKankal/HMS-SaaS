import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Building2, CreditCard, MailCheck, Plus, RefreshCw, Send, X } from 'lucide-react';
import {
  cancelOnboarding,
  createOnboarding,
  getOwnerSubscriptions,
  getOnboardingInvitation,
  listBranches,
  listOnboardings,
  payOnboarding,
  sendOnboardingInvitation,
} from '../../../../services/owner';

const STATUS_STYLES = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  PENDING_PAYMENT: 'bg-amber-50 text-amber-700 border-amber-200',
  PAYMENT_FAILED: 'bg-red-50 text-red-700 border-red-200',
  PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
  INVITED: 'bg-blue-50 text-blue-700 border-blue-200',
  CANCELLED: 'bg-slate-100 text-slate-600 border-slate-200',
  COMPLETED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
};

function StatusBadge({ status }) {
  const style = STATUS_STYLES[status] || 'bg-slate-100 text-slate-600 border-slate-200';
  return (
    <span className={`inline-flex rounded-full border px-2 py-0.5 text-xs font-medium ${style}`}>
      {(status || 'UNKNOWN').replaceAll('_', ' ')}
    </span>
  );
}

function OnboardingWizard({ planOptions, onClose }) {
  const queryClient = useQueryClient();
  const [step, setStep] = useState(1);
  const [form, setForm] = useState({ branchName: '', branchCode: '', adminEmail: '', planId: '' });
  const [created, setCreated] = useState(null);
  const [error, setError] = useState('');

  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const createMutation = useMutation({
    mutationFn: () => createOnboarding({ ...form, planId: form.planId }),
    onSuccess: (onboarding) => { setCreated(onboarding); setError(''); setStep(2); },
    onError: (err) => setError(err?.message || 'Unable to start onboarding.'),
  });

  const payMutation = useMutation({
    mutationFn: () => payOnboarding(created.id),
    onSuccess: () => { setError(''); setStep(3); },
    onError: (err) => setError(err?.message || 'Payment initiation failed.'),
  });

  const inviteMutation = useMutation({
    mutationFn: () => sendOnboardingInvitation(created.id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['owner', 'onboarding'] });
      queryClient.invalidateQueries({ queryKey: ['owner', 'branches'] });
      setError(''); setStep(4);
    },
    onError: (err) => setError(err?.message || 'Unable to send invitation.'),
  });

  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/50 p-0 sm:items-center sm:p-6">
      <div className="max-h-[92vh] w-full max-w-lg overflow-y-auto rounded-t-2xl bg-white p-6 shadow-xl sm:rounded-2xl">
        <div className="flex items-start justify-between">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Add a new branch</h2>
            <p className="mt-1 text-sm text-slate-500">Step {step} of 4</p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close" className="rounded-lg p-2 text-slate-400 hover:bg-slate-100">
            <X size={18} />
          </button>
        </div>

        <div className="mt-4 flex gap-1.5">
          {[1, 2, 3, 4].map((n) => (
            <span key={n} className={`h-1.5 flex-1 rounded-full ${n <= step ? 'bg-blue-600' : 'bg-slate-200'}`} />
          ))}
        </div>

        {error && <p role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}

        {step === 1 && (
          <form
            className="mt-5 space-y-4"
            onSubmit={(event) => { event.preventDefault(); setError(''); createMutation.mutate(); }}
          >
            <label className="block text-sm font-medium text-slate-700">
              Branch name *
              <input required value={form.branchName} onChange={set('branchName')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="City Center Clinic" />
            </label>
            <label className="block text-sm font-medium text-slate-700">
              Branch code * <span className="font-normal text-slate-400">(unique)</span>
              <input required value={form.branchCode} onChange={set('branchCode')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="CCC-01" />
            </label>
            <label className="block text-sm font-medium text-slate-700">
              Branch admin email * <span className="font-normal text-slate-400">(invitation will be sent here)</span>
              <input required type="email" value={form.adminEmail} onChange={set('adminEmail')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none" placeholder="admin@branch.com" />
            </label>
            <label className="block text-sm font-medium text-slate-700">
              Subscription plan *
              {planOptions.length === 0 ? (
                <p className="mt-1 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs font-normal text-amber-800">
                  No existing plan reference found on your subscriptions. Reuse of an existing planId is required to onboard a branch — ask your platform administrator for the plan ID.
                </p>
              ) : (
                <select required value={form.planId} onChange={set('planId')} className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-blue-500 focus:outline-none">
                  <option value="">Select a plan</option>
                  {planOptions.map((plan) => (
                    <option key={plan.planId} value={plan.planId}>{plan.planName || plan.planId}</option>
                  ))}
                </select>
              )}
            </label>
            <button
              type="submit"
              disabled={createMutation.isPending || planOptions.length === 0}
              className="w-full rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            >
              {createMutation.isPending ? 'Creating…' : 'Continue'}
            </button>
          </form>
        )}

        {step === 2 && created && (
          <div className="mt-5 space-y-4">
            <p className="text-sm text-slate-600">
              Branch <strong>{created.branchName || form.branchName}</strong> created. Payment is required to activate the branch and unlock the admin invitation.
            </p>
            <div className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-sm">
              <p className="font-medium text-slate-900">Status</p>
              <div className="mt-1"><StatusBadge status={created.status} /></div>
              {created.invoiceNumber && <p className="mt-2 text-xs text-slate-500">Invoice: {created.invoiceNumber}</p>}
              {created.amount != null && <p className="text-xs text-slate-500">Amount: {created.amount} {created.currencyCode}</p>}
            </div>
            <button
              type="button"
              onClick={() => payMutation.mutate()}
              disabled={payMutation.isPending}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            >
              <CreditCard size={16} />
              {payMutation.isPending ? 'Initiating payment…' : 'Proceed to payment'}
            </button>
          </div>
        )}

        {step === 3 && created && (
          <div className="mt-5 space-y-4">
            <p className="text-sm text-slate-600">
              Payment verification is processed securely on our side. Once verified, the branch activates and you can send the admin invitation.
            </p>
            <button
              type="button"
              onClick={() => inviteMutation.mutate()}
              disabled={inviteMutation.isPending}
              className="flex w-full items-center justify-center gap-2 rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
            >
              <Send size={16} />
              {inviteMutation.isPending ? 'Sending…' : 'Send admin invitation'}
            </button>
            <p className="text-xs text-slate-400">If activation is still pending, wait a moment and try again.</p>
          </div>
        )}

        {step === 4 && (
          <div className="mt-5 space-y-4 text-center">
            <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
              <MailCheck size={22} />
            </span>
            <p className="text-sm font-medium text-slate-900">Admin invitation sent to {created?.adminEmail || form.adminEmail}</p>
            <p className="text-xs text-slate-500">They can accept it from the secure link in their email.</p>
            <button type="button" onClick={onClose} className="w-full rounded-lg border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50">
              Done
            </button>
          </div>
        )}
      </div>
    </div>
  );
}

function OnboardingRow({ item }) {
  const queryClient = useQueryClient();
  const [error, setError] = useState('');

  const payMutation = useMutation({
    mutationFn: () => payOnboarding(item.id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['owner', 'onboarding'] }),
    onError: (err) => setError(err?.message || 'Payment initiation failed.'),
  });
  const inviteMutation = useMutation({
    mutationFn: () => sendOnboardingInvitation(item.id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['owner', 'onboarding'] }),
    onError: (err) => setError(err?.message || 'Unable to send invitation.'),
  });
  const cancelMutation = useMutation({
    mutationFn: () => cancelOnboarding(item.id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['owner', 'onboarding'] }),
    onError: (err) => setError(err?.message || 'Unable to cancel.'),
  });

  const payable = item.status === 'PENDING_PAYMENT' || item.status === 'PAYMENT_FAILED';
  const invitable = item.status === 'ACTIVATED' || item.status === 'INVITED' || item.status === 'INVITATION_SENT';
  const cancellable = !['CANCELLED', 'COMPLETED', 'ACTIVATED'].includes(item.status);

  return (
    <div className="rounded-lg border border-slate-200 p-4">
      {error && <p role="alert" className="mb-2 text-xs text-red-600">{error}</p>}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="min-w-0">
          <p className="truncate text-sm font-medium text-slate-900">{item.branchName || 'Branch onboarding'}</p>
          <p className="text-xs text-slate-500">{item.adminEmail}{item.planName ? ` · ${item.planName}` : ''}</p>
        </div>
        <div className="flex items-center gap-2">
          <StatusBadge status={item.status} />
          {payable && (
            <button type="button" onClick={() => payMutation.mutate()} disabled={payMutation.isPending}
              className="rounded-lg bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-blue-700 disabled:opacity-50">
              Pay
            </button>
          )}
          {invitable && (
            <button type="button" onClick={() => inviteMutation.mutate()} disabled={inviteMutation.isPending}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">
              {item.status === 'INVITED' ? 'Resend invite' : 'Send invite'}
            </button>
          )}
          {cancellable && (
            <button type="button" onClick={() => cancelMutation.mutate()} disabled={cancelMutation.isPending}
              className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-500 hover:bg-slate-50 disabled:opacity-50">
              Cancel
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

export default function OwnerBranches() {
  const [wizardOpen, setWizardOpen] = useState(false);

  const branches = useQuery({ queryKey: ['owner', 'branches'], queryFn: () => listBranches({ page: 0, size: 50 }) });
  const onboardings = useQuery({ queryKey: ['owner', 'onboarding'], queryFn: listOnboardings });
  const subscriptions = useQuery({ queryKey: ['owner', 'subscriptions'], queryFn: getOwnerSubscriptions });

  const planOptions = [];
  const seenPlans = new Set();
  for (const sub of subscriptions.data || []) {
    if (sub.planId && !seenPlans.has(sub.planId)) {
      seenPlans.add(sub.planId);
      planOptions.push({ planId: sub.planId, planName: sub.planName });
    }
  }

  const branchList = branches.data?.content || [];

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Branches</h1>
          <p className="mt-1 text-sm text-slate-500">Manage your hospital branches and onboarding.</p>
        </div>
        <button
          type="button"
          onClick={() => setWizardOpen(true)}
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
        >
          <Plus size={16} />
          Add branch
        </button>
      </div>

      <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-semibold text-slate-900">Active branches</h2>
          <button type="button" onClick={() => branches.refetch()} aria-label="Refresh" className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100">
            <RefreshCw size={15} className={branches.isFetching ? 'animate-spin' : ''} />
          </button>
        </div>
        {branches.isLoading && <p className="mt-4 text-sm text-slate-500">Loading branches…</p>}
        {branches.isError && <p className="mt-4 text-sm text-red-600">Unable to load branches.</p>}
        {!branches.isLoading && !branches.isError && branchList.length === 0 && (
          <p className="mt-4 text-sm text-slate-500">No branches found.</p>
        )}
        {branchList.length > 0 && (
          <ul className="mt-4 divide-y divide-slate-100">
            {branchList.map((branch) => (
              <li key={branch.id} className="flex items-center gap-3 py-3">
                <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-slate-100 text-slate-600">
                  <Building2 size={17} />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium text-slate-900">{branch.name}</p>
                  <p className="text-xs text-slate-500">{branch.code}{branch.city ? ` · ${branch.city}` : ''}</p>
                </div>
                <StatusBadge status={branch.status} />
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="mt-6 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
        <h2 className="text-sm font-semibold text-slate-900">Onboarding</h2>
        {onboardings.isLoading && <p className="mt-4 text-sm text-slate-500">Loading…</p>}
        {onboardings.isError && <p className="mt-4 text-sm text-red-600">Unable to load onboarding records.</p>}
        {!onboardings.isLoading && !onboardings.isError && (onboardings.data || []).length === 0 && (
          <p className="mt-4 text-sm text-slate-500">No onboarding records. Use “Add branch” to start one.</p>
        )}
        <div className="mt-4 space-y-3">
          {(onboardings.data || []).map((item) => (
            <OnboardingRow key={item.id} item={item} />
          ))}
        </div>
      </section>

      {wizardOpen && (
        <OnboardingWizard planOptions={planOptions} onClose={() => setWizardOpen(false)} />
      )}
    </div>
  );
}
