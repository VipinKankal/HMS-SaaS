import { toast } from 'react-hot-toast';
import { useEffect, useMemo, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { Alert, Box, Button, Card, Stack, TextField } from '@mui/material';

import { useAdmin } from './AdminContext';
import { AdminPage, QueryState } from './AdminPage';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { read, write, staffBase } from '../services/adminService';
import { managementForms, managementSchema, managementPayload } from '../schemas/managementSchema';

export function ManagementForm({ mode }) {
  const { api, session } = useAdmin();
  const id = session?.user?.id;
  const navigate = useNavigate();
  const client = useQueryClient();
  const config = managementForms[mode];
  const [error, setError] = useState('');
  const [confirm, setConfirm] = useState(false);
  const defaults = useMemo(() => Object.fromEntries(config.fields.map(({ name }) => [name, ''])), [config]);
  const form = useForm({ resolver: zodResolver(managementSchema(mode)), defaultValues: defaults });
  const query = useAdminQuery(
    ['form', mode, id],
    async (ctx) => ({
      record: mode === 'editStaff' ? await read(ctx.api, `${staffBase}/${id}/profile`) : {},
      options: {},
    }),
    config.permission,
    mode !== 'editStaff' || Boolean(id)
  );

  useEffect(() => {
    if (query.data) form.reset({ ...defaults, ...query.data.record });
  }, [query.data, form, defaults]);

  const submit = async (values) => {
    if (!confirm) { setConfirm(true); return; }
    try {
      setError('');
      const path = mode === 'password' ? '/api/v1/auth/change-password' : `${staffBase}/${id}/profile`;
      await write(api, mode === 'password' ? 'post' : 'patch', path, managementPayload(mode, values));
      toast.success(mode === 'password' ? 'Password change submitted.' : 'Profile updated.');
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
      navigate('/hospital-admin/profile');
    } catch (failure) {
      setError(failure?.response?.data?.message || failure?.message || 'Unable to complete the request.');
      setConfirm(false);
    }
  };

  return (
    <AdminPage title={config.title} permission={config.permission}>
      <QueryState query={query}>
        <Card className="admin-section">
          <Alert severity="info">Changes are submitted to the backend through your authenticated account.</Alert>
          {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
          <Box component="form" onSubmit={form.handleSubmit(submit)} noValidate>
            <Box className="admin-form-grid">
              {config.fields.map((item) => (
                <Controller
                  key={item.name}
                  name={item.name}
                  control={form.control}
                  render={({ field, fieldState }) => (
                    <TextField
                      {...field}
                      label={item.label}
                      type={item.type}
                      disabled={confirm}
                      error={!!fieldState.error}
                      helperText={fieldState.error?.message}
                    />
                  )}
                />
              ))}
            </Box>
            {confirm && <Alert severity="warning" sx={{ mt: 2 }}>Review the changes, then confirm to submit.</Alert>}
            <Stack direction="row" spacing={2} justifyContent="flex-end" sx={{ mt: 3 }}>
              <Button disabled={form.formState.isSubmitting} onClick={() => (confirm ? setConfirm(false) : navigate(-1))}>
                {confirm ? 'Back to Form' : 'Cancel'}
              </Button>
              <Button type="submit" variant="contained" disabled={form.formState.isSubmitting}>
                {form.formState.isSubmitting ? 'Saving...' : confirm ? 'Confirm Change' : 'Review Changes'}
              </Button>
            </Stack>
          </Box>
        </Card>
      </QueryState>
    </AdminPage>
  );
}
