import './OwnerPlanRecommendations.css';

import { useState, useEffect, useCallback } from 'react';
import { X, Check, Clock3, ShieldCheck } from 'lucide-react';

import { ownerOnboardingApi } from '../../services/api/ownerOnboardingApi';

function formatPrice(amount, currencyCode) {
  if (amount === null || amount === undefined) return null;
  const currency = currencyCode || 'INR';
  try {
    return new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(Number(amount));
  } catch {
    return `${amount} ${currency}`;
  }
}

export default function OwnerPlanRecommendations() {
  const [recommendations, setRecommendations] = useState([]);
  const [reasons, setReasons] = useState({});
  const [loading, setLoading] = useState(true);
  const [submittingId, setSubmittingId] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadRecommendations = useCallback(async () => {
    setLoading(true);
    try {
      setRecommendations(await ownerOnboardingApi.list());
      setError('');
    } catch (loadError) {
      setError(loadError.message || 'Plan recommendations could not be loaded.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadRecommendations();
  }, [loadRecommendations]);

  async function submitDecision(item, decision) {
    const reason = (reasons[item.id] || '').trim();
    if (decision === 'REJECT' && !reason) {
      setError('Enter a reason before rejecting this recommendation.');
      return;
    }
    setSubmittingId(item.id);
    setError('');
    setNotice('');
    try {
      await ownerOnboardingApi.decide(item.id, decision, reason || undefined);
      setNotice(
        decision === 'ACCEPT'
          ? 'Recommendation accepted. The branch is now awaiting Super Admin final approval.'
          : 'Recommendation declined. The branch request has been returned to Super Admin.'
      );
      await loadRecommendations();
    } catch (decisionError) {
      setError(decisionError.message || 'Your plan decision could not be saved.');
    } finally {
      setSubmittingId('');
    }
  }

  if (!loading && !recommendations.length && !error && !notice) return null;

  return (
    <section className="owner-plan-recommendations panel" aria-labelledby="owner-plan-recommendations-title">
      <div className="owner-plan-recommendations__header">
        <div>
          <span className="owner-plan-recommendations__eyebrow">
            <ShieldCheck size={14} /> OWNER ACTION REQUIRED
          </span>
          <h2 id="owner-plan-recommendations-title">Branch plan recommendation</h2>
          <p>Review the Site Visit recommendation before Super Admin final approval.</p>
        </div>
      </div>

      {error && <div className="owner-plan-recommendations__message owner-plan-recommendations__message--error" role="alert">{error}</div>}
      {notice && <div className="owner-plan-recommendations__message owner-plan-recommendations__message--success" role="status">{notice}</div>}

      {loading ? (
        <p className="owner-plan-recommendations__empty">Loading recommendations…</p>
      ) : recommendations.length ? (
        <div className="owner-plan-recommendations__list">
          {recommendations.map((item) => {
            const price = formatPrice(item.recommendedPlanPrice, item.recommendedPlanCurrencyCode);
            const submitting = submittingId === item.id;
            return (
              <article className="owner-plan-recommendations__item" key={item.id}>
                <div className="owner-plan-recommendations__summary">
                  <div>
                    <span className="owner-plan-recommendations__label">Branch</span>
                    <strong>{item.branchName || 'Branch'}</strong>
                  </div>
                  <div>
                    <span className="owner-plan-recommendations__label">Recommended plan</span>
                    <strong>{item.recommendedPlanName || 'Plan recommendation'}</strong>
                  </div>
                  {price && (
                    <div>
                      <span className="owner-plan-recommendations__label">Plan price</span>
                      <strong>{price}</strong>
                    </div>
                  )}
                  {item.visitStatus && (
                    <div className="owner-plan-recommendations__visit">
                      <Clock3 size={14} />
                      Site visit: {item.visitStatus.replaceAll('_', ' ').toLowerCase()}
                    </div>
                  )}
                </div>
                {item.verificationReport && (
                  <div className="owner-plan-recommendations__report">
                    <span className="owner-plan-recommendations__label">Site Visit report</span>
                    <p>{item.verificationReport}</p>
                  </div>
                )}
                <label className="owner-plan-recommendations__reason">
                  Reason (required if declining)
                  <textarea
                    value={reasons[item.id] || ''}
                    onChange={(event) => setReasons((current) => ({ ...current, [item.id]: event.target.value }))}
                    maxLength={500}
                    rows={2}
                    placeholder="Explain why this recommendation should be declined."
                    aria-label={`Reason for ${item.branchName || 'branch'}`}
                  />
                </label>
                <div className="owner-plan-recommendations__actions">
                  <button
                    type="button"
                    className="primary-button"
                    onClick={() => submitDecision(item, 'ACCEPT')}
                    disabled={submitting}
                  >
                    <Check size={16} />
                    {submitting ? 'Saving…' : 'Accept recommendation'}
                  </button>
                  <button
                    type="button"
                    className="secondary-button"
                    onClick={() => submitDecision(item, 'REJECT')}
                    disabled={submitting || !(reasons[item.id] || '').trim()}
                  >
                    <X size={16} />
                    Decline recommendation
                  </button>
                </div>
              </article>
            );
          })}
        </div>
      ) : (
        <p className="owner-plan-recommendations__empty">No plan decisions are waiting for you.</p>
      )}
    </section>
  );
}
