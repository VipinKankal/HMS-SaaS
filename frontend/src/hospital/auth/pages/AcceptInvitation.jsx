import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { invitationService } from '../../../services/invitation';
import { Button } from '../../../components/Button';
import { Input } from '../../../components/Input';
import { useToast } from '../../../hooks/useToast';

const emptyForm = () => ({
  firstName: '',
  middleName: '',
  lastName: '',
  phone: '',
  password: '',
  confirmPassword: '',
});

export default function AcceptInvitation() {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const navigate = useNavigate();
  const { showToast } = useToast();

  const [form, setForm] = useState(emptyForm());
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const validation = useQuery({
    queryKey: ['invitation', 'validate', token],
    queryFn: () => invitationService.validate(token),
    enabled: Boolean(token),
    retry: false,
  });

  const invitation = validation.data || null;

  const set = (field) => (e) => setForm((prev) => ({ ...prev, [field]: e.target.value }));

  if (!token) {
    return (
      <Shell title="Invalid link">
        <p className="text-slate-600">This invitation link is missing its token. Please use the link from your email.</p>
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

    if (!form.firstName.trim() || !form.lastName.trim()) {
      setError('First and last name are required.');
      return;
    }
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
      await invitationService.accept({
        token,
        email: invitation.email,
        firstName: form.firstName.trim(),
        middleName: form.middleName.trim() || null,
        lastName: form.lastName.trim(),
        phone: form.phone.trim() || null,
        password: form.password,
      });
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

  const isOwner = invitation.roleCode === 'HOSPITAL_OWNER';
  const subtitle = isOwner
    ? 'Set up your owner account'
    : 'Set up your administrator account';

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
        <Input label="First name" required value={form.firstName} onChange={set('firstName')} />
        <Input label="Middle name" value={form.middleName} onChange={set('middleName')} />
        <Input label="Last name" required value={form.lastName} onChange={set('lastName')} />
        <Input label="Phone" value={form.phone} onChange={set('phone')} />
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
