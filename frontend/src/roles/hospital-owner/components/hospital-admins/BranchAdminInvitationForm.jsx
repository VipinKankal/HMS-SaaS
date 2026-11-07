import { useRef } from 'react';
import toast from 'react-hot-toast';
import { useForm } from 'react-hook-form';
import { Send, LockKeyhole } from 'lucide-react';
import { zodResolver } from '@hookform/resolvers/zod';

import { Box, Alert, Stack, Button, TextField, Typography, InputAdornment } from '@mui/material';

import { ownerErrorMessage } from '../../services/ownerPortalClient';
import { hospitalAdminInvitationSchema } from '../../schemas/hospitalAdminInvitationSchema';

export function BranchAdminInvitationForm({ branch, mutation, onCancel, onSuccess }) {
  const locked = useRef(false);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm({
    defaultValues: { branchId: branch.branchId, fullName: '', email: '' },
    resolver: zodResolver(hospitalAdminInvitationSchema),
    mode: 'onBlur',
  });
  const submit = async (values) => {
    if (locked.current || mutation.isPending) return;
    locked.current = true;
    try {
      await mutation.mutateAsync({
        type: 'invite',
        values: { ...values, branchId: branch.branchId },
      });
      toast.success('Invitation sent. The administrator will receive a secure setup link by email.');
      onSuccess();
    } catch (error) {
      const message = ownerErrorMessage(error);
      setError('root', { message });
      if (/email/i.test(message)) setError('email', { message });
      toast.error(message);
    } finally {
      locked.current = false;
    }
  };
  return (
    <Box
      component="form"
      noValidate
      onSubmit={handleSubmit(submit)}
      className="owner-admin-invitation"
      aria-label={`Invitation form for ${branch.branchName}`}
    >
      <Typography variant="subtitle1">Branch-wise Hospital Admin Invitation</Typography>
      <Typography variant="body2" color="text.secondary">
        Branch-wise Hospital Admin Invitation
      </Typography>
      <TextField
        label="Assigned Branch (Read-only)"
        value={branch.branchName}
        required
        fullWidth
        slotProps={{
          input: {
            readOnly: true,
            endAdornment: (
              <InputAdornment position="end">
                <LockKeyhole size={18} aria-hidden="true" />
              </InputAdornment>
            ),
          },
        }}
      />
      <TextField
        {...register('fullName')}
        label="Admin Full Name"
        autoFocus
        placeholder="Enter administrator name"
        required
        fullWidth
        error={!!errors.fullName}
        helperText={errors.fullName?.message}
      />
      <TextField
        {...register('email')}
        label="Admin Email"
        placeholder="admin@hospital.com"
        type="email"
        required
        fullWidth
        error={!!errors.email}
        helperText={errors.email?.message}
      />
      {errors.root && <Alert severity="error">{errors.root.message}</Alert>}
      <Stack direction="row" justifyContent="flex-end" gap={1}>
        <Button onClick={onCancel} disabled={mutation.isPending}>
          Cancel
        </Button>
        <Button
          type="submit"
          variant="contained"
          startIcon={<Send size={16} />}
          disabled={mutation.isPending}
        >
          {mutation.isPending ? 'Sending…' : 'Send Invitation'}
        </Button>
      </Stack>
    </Box>
  );
}
