import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  ArrowLeft,
  Building2,
  CalendarDays,
  CreditCard,
  FileText,
  Info,
  Users,
} from 'lucide-react';
import { apiClient, unwrapApiResponse } from '../../../../api/client';
import '../../subscriptions/PlanModal.css';

function Shell({ title, children, onClose, wide = false }) {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/40 p-4">
      <div
        className={`max-h-[92vh] w-full overflow-y-auto rounded-2xl bg-white p-6 shadow-xl ${wide ? 'max-w-2xl' : 'max-w-md'}`}
      >
        <h2 className="text-lg font-bold text-slate-900">{title}</h2>
        {children}
        <button
          onClick={onClose}
          className="mt-4 w-full rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700"
        >
          Close
        </button>
      </div>
    </div>
  );
}

export function ScheduleVisitDialog({ item, pending, error, onSave, onClose }) {
  const [date, setDate] = useState(item.scheduledVisitDate || item.preferredVisitDate || '');
  const [notes, setNotes] = useState(item.superAdminNotes || '');
  const [assignedVerificationPerson, setAssigned] = useState(item.assignedVerificationPerson || '');
  return (
    <Shell title="Schedule site visit" onClose={onClose}>
      <form
        onSubmit={(event) => {
          event.preventDefault();
          onSave({ visitDate: date, notes, assignedVerificationPerson });
        }}
        className="mt-4 space-y-4"
      >
        <label className="block text-sm font-medium">
          Visit date
          <input
            required
            min={new Date().toISOString().slice(0, 10)}
            type="date"
            value={date}
            onChange={(event) => setDate(event.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"
          />
        </label>
        <label className="block text-sm font-medium">
          Verification person
          <input
            required
            maxLength={200}
            value={assignedVerificationPerson}
            onChange={(event) => setAssigned(event.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"
          />
        </label>
        <label className="block text-sm font-medium">
          Notes
          <textarea
            maxLength={2000}
            value={notes}
            onChange={(event) => setNotes(event.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"
            rows="3"
          />
        </label>
        {error && (
          <p role="alert" className="text-sm text-red-700">
            {error}
          </p>
        )}
        <button
          disabled={pending}
          className="w-full rounded-lg bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
        >
          {pending ? 'Saving...' : 'Save visit'}
        </button>
      </form>
    </Shell>
  );
}

export function CompleteVisitDialog({ item, pending, error, onSave, onClose, onClearError }) {
  const [report, setReport] = useState(item.verificationReport || '');
  const [recommendedPlanId, setRecommendedPlanId] = useState(item.recommendedPlanId || '');
  const [customPlanName, setCustomPlanName] = useState('');
  const [customPlanPrice, setCustomPlanPrice] = useState('');
  const [customPlanMonthlyVisitLimit, setCustomPlanMonthlyVisitLimit] = useState('');
  const [customPlanUserLimit, setCustomPlanUserLimit] = useState('');
  const [customPlanBillingCycle, setCustomPlanBillingCycle] = useState('MONTHLY');
  const [customPlanCurrencyCode, setCustomPlanCurrencyCode] = useState('INR');
  const [customPlanTrialDays, setCustomPlanTrialDays] = useState('0');
  const [customPlanDescription, setCustomPlanDescription] = useState('');
  const plans = useQuery({
    queryKey: ['super-admin', 'branch-recommendation-plans', item.id],
    queryFn: async () =>
      unwrapApiResponse(
        await apiClient.get(`/owner/onboarding/management/${item.id}/recommended-plans`),
      ),
  });
  const availablePlans = plans.data || [];
  const selectedPlan = availablePlans.find((plan) => plan.id === item.planId);
  const comparisonReady = !plans.isLoading && !plans.isError;
  const visitsEstimate = Number(item.monthlyVisitsEstimate || 0);
  const usersEstimate = Number(item.systemUsersEstimate || 0);
  const exceedsLimit = (estimate, limit) => limit != null && estimate > limit;
  const hasMismatch =
    comparisonReady &&
    (!selectedPlan ||
      exceedsLimit(visitsEstimate, selectedPlan.monthlyVisitLimit) ||
      exceedsLimit(usersEstimate, selectedPlan.userLimit));
  const recommendations = availablePlans.filter((plan) => plan.id !== item.planId);
  const isCustomPlan = recommendedPlanId === 'CUSTOM_PLAN';
  const recommendedPlan = recommendations.find((plan) => plan.id === recommendedPlanId);
  const noSuitableRecommendation = hasMismatch && recommendations.length === 0;
  useEffect(() => {
    if (isCustomPlan && !customPlanPrice) {
      if (selectedPlan?.billingCycle) setCustomPlanBillingCycle(selectedPlan.billingCycle);
      if (selectedPlan?.currencyCode)
        setCustomPlanCurrencyCode(selectedPlan.currencyCode.toUpperCase());
    }
  }, [isCustomPlan, selectedPlan?.billingCycle, selectedPlan?.currencyCode, customPlanPrice]);

  const selectRecommendation = (value) => {
    setRecommendedPlanId(value);
    if (value === 'CUSTOM_PLAN' && selectedPlan) {
      setCustomPlanBillingCycle(selectedPlan.billingCycle || 'MONTHLY');
      setCustomPlanCurrencyCode((selectedPlan.currencyCode || 'INR').toUpperCase());
    }
  };

  return (
    <main className="branch-verification-page mx-auto flex min-h-0 max-w-[1500px] flex-col gap-5 px-1 pb-6">
      <header className="flex flex-wrap items-start justify-between gap-4 border-b border-slate-200 pb-4">
        <div>
          <button
            type="button"
            onClick={onClose}
            className="mb-1 inline-flex items-center gap-2 text-xs font-semibold text-slate-600 hover:text-blue-700"
          >
            <ArrowLeft size={15} aria-hidden="true" />
            Back to Branch Management
          </button>
          <h1 className="text-2xl font-bold text-slate-900">
            Site verification &amp; subscription comparison
          </h1>
          <p className="mt-0.5 text-xs text-slate-600">
            Review the verification report and subscription for <strong>{item.branchName}</strong>.
          </p>
        </div>
        <span className="rounded-full border border-blue-100 bg-blue-50 px-3 py-1.5 text-xs font-semibold text-blue-700">
          Visit report
        </span>
      </header>

      <form
        onSubmit={(event) => {
          event.preventDefault();
          onSave({
            verificationReport: report,
            recommendedPlanId: isCustomPlan ? null : recommendedPlanId || null,
            ...(isCustomPlan
              ? {
                  customPlanName,
                  customPlanPrice: Number(customPlanPrice),
                  customPlanMonthlyVisitLimit:
                    customPlanMonthlyVisitLimit === '' ? null : Number(customPlanMonthlyVisitLimit),
                  customPlanUserLimit:
                    customPlanUserLimit === '' ? null : Number(customPlanUserLimit),
                  customPlanBillingCycle,
                  customPlanCurrencyCode,
                  customPlanTrialDays: Number(customPlanTrialDays || 0),
                  customPlanDescription,
                }
              : {}),
          });
        }}
        className="branch-verification-grid grid grid-cols-12 content-start gap-4"
      >
        <p className="col-span-12 text-sm leading-relaxed text-slate-600">
          Record site findings, then compare the requested monthly visits and system users with the
          selected subscription.
        </p>

        <section className="col-span-6 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
          <h3 className="text-base font-semibold text-slate-900">Selected subscription</h3>
          <dl className="mt-3 grid gap-3 text-sm sm:grid-cols-2">
            <div>
              <dt className="text-slate-500">Plan</dt>
              <dd className="mt-1 font-semibold text-slate-900">
                {item.planName || selectedPlan?.name || 'Not available'}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">Monthly visits (estimate / limit)</dt>
              <dd className="mt-1 font-semibold text-slate-900">
                {visitsEstimate.toLocaleString()} /{' '}
                {selectedPlan?.monthlyVisitLimit == null
                  ? 'Unlimited'
                  : selectedPlan.monthlyVisitLimit.toLocaleString()}
              </dd>
            </div>
            <div>
              <dt className="text-slate-500">System users (estimate / limit)</dt>
              <dd className="mt-1 font-semibold text-slate-900">
                {usersEstimate.toLocaleString()} /{' '}
                {selectedPlan?.userLimit == null
                  ? 'Unlimited'
                  : selectedPlan.userLimit.toLocaleString()}
              </dd>
            </div>
          </dl>
        </section>

        {comparisonReady && (
          <section
            className={`col-span-6 rounded-2xl border p-4 shadow-sm ${hasMismatch ? 'border-amber-200 bg-amber-50' : 'border-emerald-200 bg-emerald-50'}`}
          >
            <h3 className="text-base font-semibold text-slate-900">Plan limit comparison</h3>
            <div className="mt-3 grid gap-2 text-sm sm:grid-cols-2">
              <p>
                Monthly visits:{' '}
                <strong>
                  {visitsEstimate.toLocaleString()} /{' '}
                  {selectedPlan?.monthlyVisitLimit == null
                    ? 'Unlimited'
                    : selectedPlan.monthlyVisitLimit.toLocaleString()}
                </strong>
              </p>
              <p>
                System users:{' '}
                <strong>
                  {usersEstimate.toLocaleString()} /{' '}
                  {selectedPlan?.userLimit == null
                    ? 'Unlimited'
                    : selectedPlan.userLimit.toLocaleString()}
                </strong>
              </p>
            </div>
            <p
              className={`mt-3 text-sm font-medium leading-relaxed ${hasMismatch ? 'text-amber-900' : 'text-emerald-800'}`}
            >
              {hasMismatch
                ? 'Monthly visits or system users exceed the selected plan limits. Recommend a plan with sufficient usage limits for the Owner to review.'
                : 'Monthly visits and system users fit within the selected plan.'}
            </p>
          </section>
        )}

        <label className="col-span-6 block text-xs font-semibold text-slate-800">
          Recommended plan
          <span className="mt-1 block text-xs font-normal text-slate-500">The Owner reviews and confirms before the current subscription changes.</span>
          <select
            value={recommendedPlanId}
            onChange={(event) => selectRecommendation(event.target.value)}
            disabled={plans.isLoading || plans.isError}
            className="mt-2 w-full rounded-xl border border-slate-300 bg-white px-3 py-3 text-sm font-normal shadow-sm focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-100"
          >
            <option value="">No recommendation</option>
            {recommendations.map((plan) => (
              <option key={plan.id} value={plan.id}>
                {plan.name} ·{' '}
                {plan.bedCapacity == null ? 'capacity not configured' : `${plan.bedCapacity} beds`}{' '}
                · visits {plan.monthlyVisitLimit == null ? 'unlimited' : plan.monthlyVisitLimit} ·
                users {plan.userLimit == null ? 'unlimited' : plan.userLimit} · {plan.currencyCode}{' '}
                {plan.price}
              </option>
            ))}
            <option value="CUSTOM_PLAN">Custom plan for this branch</option>
          </select>
        </label>
        {isCustomPlan && (
          <div className="pm-root pm-root--embedded col-span-12">
            <p className="pm-embedded-intro">
              Custom plan for <strong>{item.branchName}</strong>. Owner confirmation is required
              before the subscription changes.
            </p>
            <div className="pm-form">
              <section className="pm-section">
                <div className="pm-section-head">
                  <span className="pm-section-icon">
                    <Building2 size={19} aria-hidden="true" />
                  </span>
                  <div>
                    <h3>Plan information</h3>
                    <p>Plan identity and branch assignment</p>
                  </div>
                </div>
                <div className="pm-grid">
                  <div className="pm-field">
                    <label htmlFor="custom-plan-name">
                      Plan name<span className="pm-required"> *</span>
                    </label>
                    <input
                      id="custom-plan-name"
                      required
                      maxLength={100}
                      value={customPlanName}
                      onChange={(event) => setCustomPlanName(event.target.value)}
                      placeholder="e.g. Hospital Professional"
                    />
                  </div>
                  <div className="pm-field">
                    <label htmlFor="custom-plan-code">Plan code</label>
                    <input
                      id="custom-plan-code"
                      readOnly
                      value={`CUSTOM-${String(item.branchId).replaceAll('-', '').slice(0, 12).toUpperCase()}`}
                    />
                    <small className="pm-field-note">System generated.</small>
                  </div>
                  <div className="pm-field">
                    <label htmlFor="custom-plan-branch">Hospital branch</label>
                    <input id="custom-plan-branch" readOnly value={item.branchName} />
                  </div>
                  <div className="pm-field">
                    <label htmlFor="custom-plan-status">Plan status</label>
                    <input
                      id="custom-plan-status"
                      readOnly
                      value="Active — sent to Owner for confirmation"
                    />
                  </div>
                </div>
              </section>

              <section className="pm-section">
                <div className="pm-section-head">
                  <span className="pm-section-icon">
                    <CreditCard size={19} aria-hidden="true" />
                  </span>
                  <div>
                    <h3>Pricing &amp; billing</h3>
                    <p>Set recurring price, billing cycle and free trial</p>
                  </div>
                </div>
                <div className="pm-grid">
                  <div className="pm-field">
                    <label htmlFor="custom-plan-cycle">Billing cycle</label>
                    <select
                      id="custom-plan-cycle"
                      value={customPlanBillingCycle}
                      onChange={(event) => setCustomPlanBillingCycle(event.target.value)}
                    >
                      <option value="MONTHLY">Monthly</option>
                      <option value="YEARLY">Yearly</option>
                    </select>
                  </div>
                  <div className="pm-field">
                    <label htmlFor="custom-plan-price">
                      Plan price<span className="pm-required"> *</span>
                    </label>
                    <input
                      id="custom-plan-price"
                      required
                      inputMode="decimal"
                      type="number"
                      min="0"
                      step="0.01"
                      value={customPlanPrice}
                      onChange={(event) => setCustomPlanPrice(event.target.value)}
                      placeholder="0.00"
                    />
                  </div>
                  <div className="pm-field">
                    <label htmlFor="custom-plan-currency">
                      Currency code<span className="pm-required"> *</span>
                    </label>
                    <input
                      id="custom-plan-currency"
                      required
                      minLength={3}
                      maxLength={3}
                      pattern="[A-Za-z]{3}"
                      value={customPlanCurrencyCode}
                      onChange={(event) =>
                        setCustomPlanCurrencyCode(event.target.value.toUpperCase())
                      }
                      placeholder="INR"
                    />
                    <small className="pm-field-note">ISO 4217 code (e.g. INR, USD).</small>
                  </div>
                  <div className="pm-field">
                    <label htmlFor="custom-plan-trial">Free trial (days)</label>
                    <input
                      id="custom-plan-trial"
                      type="number"
                      min="0"
                      step="1"
                      value={customPlanTrialDays}
                      onChange={(event) => setCustomPlanTrialDays(event.target.value)}
                      placeholder="0"
                    />
                  </div>
                </div>
                <div className="pm-preview" aria-live="polite">
                  <span className="pm-preview-icon">
                    <CalendarDays size={18} aria-hidden="true" />
                  </span>
                  <div>
                    <span>Plan summary</span>
                    <strong>
                      {customPlanCurrencyCode || 'INR'} {customPlanPrice || 'Not set'} /{' '}
                      {customPlanBillingCycle === 'YEARLY' ? 'year' : 'month'}
                    </strong>
                    <small>
                      {customPlanTrialDays || 0} trial days · {item.branchName}
                    </small>
                  </div>
                </div>
              </section>

              <section className="pm-section">
                <div className="pm-section-head">
                  <span className="pm-section-icon">
                    <Users size={19} aria-hidden="true" />
                  </span>
                  <div>
                    <h3>Usage limits</h3>
                    <p>Set monthly visit and system user allowances</p>
                  </div>
                </div>
                <div className="pm-grid">
                  <div className="pm-field">
                    <label htmlFor="custom-plan-visits">Monthly visits limit</label>
                    <input
                      id="custom-plan-visits"
                      type="number"
                      min="0"
                      step="1"
                      value={customPlanMonthlyVisitLimit}
                      onChange={(event) => setCustomPlanMonthlyVisitLimit(event.target.value)}
                      placeholder="Unlimited"
                    />
                    <small className="pm-field-note">
                      Maximum patient visits per month. Leave blank for unlimited.
                    </small>
                  </div>
                  <div className="pm-field">
                    <label htmlFor="custom-plan-users">System users limit</label>
                    <input
                      id="custom-plan-users"
                      type="number"
                      min="0"
                      step="1"
                      value={customPlanUserLimit}
                      onChange={(event) => setCustomPlanUserLimit(event.target.value)}
                      placeholder="Unlimited"
                    />
                    <small className="pm-field-note">
                      Maximum employee and management accounts. Leave blank for unlimited.
                    </small>
                  </div>
                </div>
              </section>

              <section className="pm-section">
                <div className="pm-section-head">
                  <span className="pm-section-icon">
                    <FileText size={19} aria-hidden="true" />
                  </span>
                  <div>
                    <h3>Description</h3>
                    <p>Optional details for this branch-specific plan</p>
                  </div>
                </div>
                <div className="pm-field pm-field--wide">
                  <label htmlFor="custom-plan-description">Plan description</label>
                  <textarea
                    id="custom-plan-description"
                    rows={3}
                    maxLength={2000}
                    value={customPlanDescription}
                    onChange={(event) => setCustomPlanDescription(event.target.value)}
                    placeholder="Briefly describe what this plan provides..."
                  />
                </div>
              </section>
              <div className="pm-notice">
                <Info size={17} aria-hidden="true" />
                <p>
                  Submitting the recommendation sends these terms to the Hospital Owner. The current
                  subscription changes only if the Owner accepts.
                </p>
              </div>
            </div>
          </div>
        )}
        {noSuitableRecommendation && !isCustomPlan && (
          <p role="alert" className="col-span-6 text-xs text-amber-800">
            No other active plan is available. Choose a custom plan or configure another active
            plan.
          </p>
        )}
        {plans.isError && (
          <p role="alert" className="col-span-12 text-xs text-red-700">
            Unable to load active plans for this hospital company. Check the connection and retry.
          </p>
        )}
        {recommendedPlan &&
          (exceedsLimit(visitsEstimate, recommendedPlan.monthlyVisitLimit) ||
            exceedsLimit(usersEstimate, recommendedPlan.userLimit)) && (
            <p className="col-span-12 text-xs text-amber-800">
              This plan is below the current estimates. The Owner will review its limits.
            </p>
          )}
        {hasMismatch && recommendedPlanId && (
          <p className="col-span-12 text-xs text-slate-600">
            The recommendation is sent to the Hospital Owner; the current plan changes only after
            acceptance.
          </p>
        )}

        <section
          className={`${isCustomPlan ? 'col-span-12' : 'col-span-6'} rounded-2xl border border-slate-200 bg-white p-4 shadow-sm`}
        >
          <div className="mb-2 border-b border-slate-100 pb-2">
            <h3 className="text-base font-semibold text-slate-900">Verification report</h3>
            <p className="mt-0.5 text-xs text-slate-500">
              Record the site findings in the verification report.
            </p>
          </div>
          <label className="block text-xs font-semibold text-slate-800">
            Report
            <textarea
              value={report}
              onChange={(event) => {
                setReport(event.target.value);
                onClearError?.();
              }}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal"
              rows="4"
            />
          </label>
          {error && (
            <p role="alert" className="mt-2 text-xs text-red-700">
              {error}
            </p>
          )}
          <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
            <p className="text-xs text-slate-500">
              {hasMismatch && !recommendedPlanId
                ? 'Choose a recommended plan to submit this report.'
                : 'The Owner reviews any plan recommendation before it applies.'}
            </p>
            <button
              disabled={
                pending ||
                plans.isLoading ||
                plans.isError ||
                (hasMismatch &&
                  (!recommendedPlanId || (noSuitableRecommendation && !isCustomPlan))) ||
                (isCustomPlan && (!customPlanName.trim() || customPlanPrice === ''))
              }
              className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white shadow-sm hover:bg-blue-700 disabled:cursor-not-allowed disabled:bg-slate-300 disabled:text-slate-600 disabled:shadow-none"
            >
              {pending ? 'Submitting...' : 'Submit verification report'}
            </button>
          </div>
        </section>
      </form>
    </main>
  );
}

export function ActivateBranchDialog({ item, pending, error, onSave, onClose }) {
  return (
    <Shell title="Approve branch request" onClose={onClose}>
      <div className="mt-4 space-y-4">
        <p className="text-sm text-slate-600">
          Approve <strong>{item.branchName}</strong> to enable the Hospital Admin invitation.
          The subscription starts after the Admin&apos;s first successful login.
        </p>
        {error && (
          <p role="alert" className="text-sm text-red-700">
            {error}
          </p>
        )}
        <button
          onClick={onSave}
          disabled={pending}
          className="w-full rounded-lg bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
        >
          {pending ? 'Approving...' : 'Approve branch & enable invite'}
        </button>
      </div>
    </Shell>
  );
}

export function VerifyPaymentDialog({ item, pending, error, onSave, onClose }) {
  const [notes, setNotes] = useState('');
  return (
    <Shell title="Verify submitted payment" onClose={onClose}>
      <div className="mt-4 space-y-3 text-sm">
        <p>
          Transaction: <strong>{item.paymentReference || '—'}</strong>
        </p>
        <p>
          Amount:{' '}
          <strong>
            {item.amountDue} {item.currencyCode}
          </strong>
        </p>
        <p>
          Receipt:{' '}
          <a
            className="text-blue-700 underline"
            href={item.paymentReceiptReference}
            target="_blank"
            rel="noreferrer"
          >
            Open receipt/reference
          </a>
        </p>
        <textarea
          value={notes}
          onChange={(event) => setNotes(event.target.value)}
          placeholder="Verification notes"
          className="w-full rounded-lg border p-2"
          rows="3"
        />
        {error && (
          <p role="alert" className="text-red-700">
            {error}
          </p>
        )}
        <div className="flex gap-2">
          <button
            disabled={pending}
            onClick={() => onSave({ verified: false, notes })}
            className="flex-1 rounded-lg border border-red-200 px-3 py-2 font-semibold text-red-700"
          >
            Reject
          </button>
          <button
            disabled={pending}
            onClick={() => onSave({ verified: true, notes })}
            className="flex-1 rounded-lg bg-emerald-600 px-3 py-2 font-semibold text-white"
          >
            Verify payment
          </button>
        </div>
      </div>
    </Shell>
  );
}

export function ClientInterestDialog({ pending, error, onSave, onClose }) {
  const [reason, setReason] = useState('');
  return (
    <Shell title="Client interest" onClose={onClose}>
      <div className="mt-4 space-y-3 text-sm">
        <p>Mark as not interested to close the onboarding while preserving its history.</p>
        <textarea
          required
          value={reason}
          onChange={(event) => setReason(event.target.value)}
          placeholder="Reason / remarks"
          className="w-full rounded-lg border p-2"
          rows="3"
        />
        {error && (
          <p role="alert" className="text-red-700">
            {error}
          </p>
        )}
        <button
          disabled={pending || !reason.trim()}
          onClick={() => onSave({ interested: false, reason })}
          className="w-full rounded-lg bg-red-600 px-3 py-2.5 font-semibold text-white disabled:opacity-50"
        >
          Mark not interested
        </button>
      </div>
    </Shell>
  );
}
