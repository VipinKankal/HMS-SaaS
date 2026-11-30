import './OwnerAdminInvitations.css';

import { useState, useEffect, useCallback } from 'react';
import { Clock3, MailPlus, ShieldCheck } from 'lucide-react';

import { ownerInvitationApi } from '../../services/api/ownerInvitationApi';

export default function OwnerAdminInvitations({ organizationId, branch }) {
  const [email, setEmail] = useState('');
  const [invitations, setInvitations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadInvitations = useCallback(async () => {
    if (!organizationId) {
      setInvitations([]);
      setLoading(false);
      setError('Hospital account details could not be loaded. Sign in again and retry.');
      return;
    }
    setLoading(true);
    try {
      setInvitations(await ownerInvitationApi.list(organizationId));
      setError('');
    } catch (loadError) {
      setError(loadError.message || 'Pending invitations could not be loaded.');
    } finally {
      setLoading(false);
    }
  }, [organizationId]);

  useEffect(() => {
    loadInvitations();
  }, [loadInvitations]);

  async function submitInvitation(event) {
    event.preventDefault();
    if (!branch?.id || !organizationId) return;
    setSubmitting(true);
    setError('');
    setSuccess('');
    try {
      await ownerInvitationApi.create({
        organizationId,
        email: email.trim(),
        branchId: branch.id,
      });
      setEmail('');
      setSuccess(`Hospital Admin invitation queued for ${email.trim()}.`);
      await loadInvitations();
    } catch (submitError) {
      setError(submitError.message || 'Hospital Admin invitation could not be sent.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="owner-admin-invitations panel" aria-labelledby="owner-admin-invitations-title">
      <div className="owner-admin-invitations__header">
        <div>
          <span className="owner-admin-invitations__eyebrow">
            <ShieldCheck size={14} /> ADMIN ACCESS
          </span>
          <h2 id="owner-admin-invitations-title">Hospital Admin invitations</h2>
          <p>Invite an admin to the fixed main branch.</p>
        </div>
        <div className="owner-admin-invitations__branch">
          Main branch <strong>{branch?.name || 'Loading…'}</strong>
        </div>
      </div>

      <form className="owner-admin-invitations__form" onSubmit={submitInvitation}>
        <label>
          Admin email
          <input
            type="text"
            inputMode="email"
            pattern="[^@\s]+@[^@\s]+\.[^@\s]+"
            name="hospital-admin-invitation-email"
            autoComplete="off"
            autoCorrect="off"
            autoCapitalize="none"
            spellCheck={false}
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            placeholder="admin@example.com"
            required
            aria-label="Admin email"
          />
        </label>
        <button type="submit" className="primary-button" disabled={submitting || loading || !branch?.id}>
          <MailPlus size={16} />
          {submitting ? 'Sending…' : 'Send invitation'}
        </button>
      </form>

      {error && <div className="owner-admin-invitations__message owner-admin-invitations__message--error" role="alert">{error}</div>}
      {success && <div className="owner-admin-invitations__message owner-admin-invitations__message--success" role="status">{success}</div>}

      <div className="owner-admin-invitations__list">
        <h3>Pending invitations</h3>
        {loading ? (
          <p className="owner-admin-invitations__empty">Loading invitations…</p>
        ) : invitations.length ? (
          <ul>
            {invitations.map((invitation) => (
              <li key={invitation.id}>
                <span className="owner-admin-invitations__email">{invitation.email}</span>
                <span className="owner-admin-invitations__status">{invitation.status}</span>
                <span className="owner-admin-invitations__expiry">
                  <Clock3 size={14} />
                  Expires {invitation.expiresAt ? new Date(invitation.expiresAt).toLocaleDateString() : '—'}
                </span>
              </li>
            ))}
          </ul>
        ) : (
          <p className="owner-admin-invitations__empty">No pending Hospital Admin invitations.</p>
        )}
      </div>
    </section>
  );
}
