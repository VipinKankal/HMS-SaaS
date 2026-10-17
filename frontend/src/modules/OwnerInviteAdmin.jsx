import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate, Navigate } from 'react-router-dom';
import { useSession } from '../hooks/useSession';
import { useToast } from '../hooks/useToast';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { invitationService } from '../services/invitation';
import { branchService } from '../services/branch';

export default function OwnerInviteAdmin() {
  const { roles, organization, accessToken, selectedBranch } = useSession();
  const navigate = useNavigate();
  const { showToast } = useToast();

  const isOwner = roles.includes('HOSPITAL_OWNER');
  const orgId = organization?.id;

  const branchesQuery = useQuery({
    queryKey: ['branches', orgId],
    queryFn: () => branchService.list({ organizationId: orgId, status: 'ACTIVE' }),
    enabled: !!orgId && !!accessToken,
  });
  const availableBranches = branchesQuery.data?.content || [];

  const [form, setForm] = useState({
    email: '',
    branchId: selectedBranch?.id || availableBranches[0]?.id || null,
  });
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [sentInvitation, setSentInvitation] = useState(null);

  const goBack = () => navigate('/internal/owner/dashboard');

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError(null);

    if (!form.email.trim()) {
      setError('Admin email is required.');
      return;
    }
    if (!form.branchId) {
      setError('A branch is required for an administrator invitation.');
      return;
    }

    setSubmitting(true);
    try {
      const invitation = await invitationService.create({
        organizationId: orgId,
        email: form.email.trim(),
        roleCode: 'HOSPITAL_ADMIN',
        branchId: form.branchId,
      });
      showToast({
        title: 'Invitation sent',
        description: 'The administrator can accept it using the link in their email.',
        type: 'success',
      });
      setForm((prev) => ({ email: '', branchId: prev.branchId }));
      setSentInvitation(invitation);
    } catch (err) {
      const message = err.message || 'Failed to send admin invitation.';
      setError(message);
      showToast({ title: 'Error', description: message, type: 'destructive' });
    } finally {
      setSubmitting(false);
    }
  };

  if (!accessToken) return <Navigate to="/login" replace />;

  if (!isOwner) return <Navigate to="/login" replace />;

  if (!orgId) {
    return (
      <div className="max-w-md mx-auto p-6">
        <h1 className="text-xl font-bold text-slate-900">Organization Not Found</h1>
      </div>
    );
  }

  return (
    <div className="max-w-md mx-auto">
      <h2 className="text-2xl font-bold text-slate-900 mb-6">Invite Hospital Admin</h2>

      {error && (
        <div
          className="mb-4 rounded-md bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
          role="alert"
        >
          {error}
        </div>
      )}

      {sentInvitation && (
        <div className="mb-4 rounded-md bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-700">
          Invitation sent to <span className="font-medium">{sentInvitation.email}</span>.
          {sentInvitation.inviteUrl && (
            <div className="mt-2 rounded-md bg-white border border-emerald-200 px-3 py-2 break-all">
              <code className="text-xs text-slate-700">{sentInvitation.inviteUrl}</code>
            </div>
          )}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <Input
          label="Admin Email"
          type="email"
          required
          value={form.email}
          onChange={(e) => setForm({ ...form, email: e.target.value })}
          placeholder="admin@hospital.com"
        />

        <Select
          label="Branch"
          value={form.branchId || ''}
          onChange={(v) => setForm({ ...form, branchId: v || null })}
          options={availableBranches.map((branch) => ({
            value: branch.id,
            label: `${branch.name} (${branch.code})`,
          }))}
        />

        <div className="mt-6 flex justify-between">
          <Button variant="secondary" type="button" onClick={goBack}>
            Back to Dashboard
          </Button>
          <Button variant="primary" type="submit" disabled={submitting}>
            {submitting ? 'Sending…' : 'Send Invitation Link'}
          </Button>
        </div>
      </form>
    </div>
  );
}
