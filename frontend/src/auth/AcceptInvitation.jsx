import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { invitationService } from '../api/invitation.api';
import { Button } from '../shared/ui/Button';
import { Input } from '../shared/ui/Input';
import { useToast } from '../shared/hooks/useToast';

const emptyForm = () => ({
  password: '',
  confirmPassword: '',
});

export default function AcceptInvitation() {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const requestedType = params.get('type');
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [form, setForm] = useState(emptyForm());
  const [ownerDetails, setOwnerDetails] = useState({ firstName: '', lastName: '', phone: '' });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const validation = useQuery({
    queryKey: ['invitation', 'validate', token, requestedType],
    queryFn: async () => {
      const flows = requestedType === 'owner' ? ['OWNER', 'STAFF'] : ['STAFF', 'OWNER'];
      let lastError;
      for (const flow of flows) {
        try {
          const data = flow === 'OWNER'
            ? await invitationService.validateOwner(token)
            : await invitationService.validateStaff(token);
          return { ...data, invitationType: flow };
        } catch (flowError) {
          lastError = flowError;
          if (flowError.code !== 'INVITATION_NOT_FOUND' && flowError.status !== 404) throw flowError;
        }
      }
      throw lastError;
    },
    enabled: Boolean(token),
    retry: false,
  });

  const invitation = validation.data || null;

  const set = (field) => (e) => setForm((prev) => ({ ...prev, [field]: e.target.value }));

  if (!token) {
    return (
      <Shell title="Invalid link">
        <p className="text-slate-600">
          This invitation link is missing its token. Please use the link from your email.
        </p>
      </Shell>
    );
  }

  if (validation.isLoading) {
    return (
      <Shell title="Loading invitation">
        <p className="text-slate-600">Checking your invitation…</p>
      </Shell>
    );
  }

  if (validation.isError) {
    return (
      <Shell title="Invitation unavailable">
        <p className="text-slate-600">
          We could not find this invitation. It may have been revoked or the link is incorrect.
        </p>
        <div className="mt-4">
          <Button onClick={() => navigate('/login')}>Back to Sign In</Button>
        </div>
      </Shell>
    );
  }

  if (!invitation?.valid) {
    return (
      <Shell title="Invitation expired">
        <p className="text-slate-600">
          {invitation?.status === 'EXPIRED'
            ? 'This invitation has expired. Please ask the hospital administrator to send a new one.'
            : 'This invitation is no longer valid. Please ask the hospital administrator to send a new one.'}
        </p>
        <div className="mt-4">
          <Button onClick={() => navigate('/login')}>Back to Sign In</Button>
        </div>
      </Shell>
    );
  }

  const submit = async (event) => {
    event.preventDefault();
    setError(null);

    if (form.password.length < 8) {
      setError('Password must be at least 8 characters.');
      return;
    }
    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setBusy(true);
    try {
      if (invitation.invitationType === 'OWNER') {
        await invitationService.acceptOwner({
          token, email: invitation.email, firstName: ownerDetails.firstName,
          lastName: ownerDetails.lastName, phone: ownerDetails.phone || null,
          password: form.password,
        });
      } else {
        await invitationService.acceptStaff({ token, password: form.password });
      }
      showToast({
        title: 'Account created',
        description: 'You can now sign in with your new password.',
        type: 'success',
      });
      // The validated invitation is bound to this hospital; direct the owner to its tenant URL.
      window.location.assign(invitation.hospitalLoginUrl || '/login');
    } catch (err) {
      setError(err.message || 'Could not accept the invitation.');
    } finally {
      setBusy(false);
    }
  };

  const subtitle = 'Set up your account';

  return (
    <Shell title={subtitle}>
      <dl className="mb-6 space-y-1 text-sm">
        <div className="flex justify-between">
          <dt className="text-slate-500">Hospital</dt>
          <dd className="font-medium text-slate-900">{invitation.organizationName || '—'}</dd>
        </div>
        {invitation.branchName && (
          <div className="flex justify-between">
            <dt className="text-slate-500">Branch</dt>
            <dd className="font-medium text-slate-900">{invitation.branchName}</dd>
          </div>
        )}
        <div className="flex justify-between">
          <dt className="text-slate-500">Invited email</dt>
          <dd className="font-medium text-slate-900">{invitation.email}</dd>
        </div>
      </dl>

      <form onSubmit={submit} className="space-y-4">
        {invitation.invitationType === 'OWNER' && (
          <>
            <Input label="First name" required value={ownerDetails.firstName}
              onChange={(e) => setOwnerDetails((current) => ({ ...current, firstName: e.target.value }))} />
            <Input label="Last name" required value={ownerDetails.lastName}
              onChange={(e) => setOwnerDetails((current) => ({ ...current, lastName: e.target.value }))} />
            <Input label="Phone (optional)" value={ownerDetails.phone}
              onChange={(e) => setOwnerDetails((current) => ({ ...current, phone: e.target.value }))} />
          </>
        )}
        <Input
          type="password"
          label="Password"
          required
          value={form.password}
          onChange={set('password')}
        />
        <Input
          type="password"
          label="Confirm password"
          required
          value={form.confirmPassword}
          onChange={set('confirmPassword')}
        />

        {error && (
          <p role="alert" className="text-sm text-red-600">
            {error}
          </p>
        )}

        <Button type="submit" disabled={busy} className="w-full">
          {busy ? 'Creating account…' : 'Create Account'}
        </Button>
      </form>

      <div className="mt-4 text-center">
        <a href="/login" className="text-sm text-brand-600 hover:text-brand-700">
          Already have an account? Sign in
        </a>
      </div>
    </Shell>
  );
}

function Shell({ title, children }) {
  return (
    <div className="min-h-screen bg-background flex items-center justify-center p-4">
      <div className="max-w-md w-full space-y-6 p-8 bg-white rounded-xl shadow-xl">
        <h2 className="text-2xl font-bold tracking-tight">{title}</h2>
        {children}
      </div>
    </div>
  );
}
