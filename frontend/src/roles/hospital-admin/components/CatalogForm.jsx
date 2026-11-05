import { toast } from 'react-hot-toast';
import { useState, useEffect } from 'react';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';

import { Box, Card, Alert, Stack, Button, MenuItem, TextField } from '@mui/material';

import { requestError } from 'src/roles/hospital-admin/services/demoResponse';

import { useAdmin } from './AdminContext';
import { AdminPage, QueryState } from './AdminPage';
import { IncludedServices } from './IncludedServices';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { catalogPath } from '../constants/catalogRoutes';
import { catalogs, catalogSchema } from '../schemas/catalogSchema';
import { saveCatalog, catalogRecord, catalogOptions } from '../services/catalogService';

export function CatalogForm({ kind, editing = false }) {
  const { id } = useParams();
  const [params] = useSearchParams();
  const { api, session, branch } = useAdmin();
  const navigate = useNavigate();
  const client = useQueryClient();
  const config = catalogs[kind];
  const [error, setError] = useState('');
  const [review, setReview] = useState(false);
  const form = useForm({
    resolver: zodResolver(catalogSchema(kind)),
    defaultValues: Object.fromEntries(
      config.fields.map((field) => [
        field.name,
        field.type === 'services' || field.type === 'equipment'
          ? []
          : field.name === 'status'
            ? kind === 'ipd-packages'
              ? 'DRAFT'
              : kind === 'beds'
                ? 'AVAILABLE'
                : 'ACTIVE'
            : '',
      ])
    ),
  });
  const query = useAdminQuery(['catalog-form', kind, id], async (ctx) => ({
    record: editing ? await catalogRecord(ctx.api, ctx.session, ctx.branch, kind, id) : null,
    options: await catalogOptions(ctx.api, ctx.session, ctx.branch, kind),
  }));
  useEffect(() => {
    if (query.data) {
      const record = query.data.record;
      form.reset(
        Object.fromEntries(
          config.fields.map((field) => [
            field.name,
            field.type === 'branch'
              ? branch?.name
              : (record?.[field.name] ??
                params.get(field.name) ??
                (field.type === 'services' || field.type === 'equipment'
                  ? []
                  : field.name === 'status'
                    ? kind === 'ipd-packages'
                      ? 'DRAFT'
                      : kind === 'beds'
                        ? 'AVAILABLE'
                        : 'ACTIVE'
                    : '')),
          ])
        )
      );
    }
  }, [query.data, form, config, branch?.name, kind, params]);
  const submit = async (values) => {
    if (!review) {
      setReview(true);
      return;
    }
    try {
      setError('');
      const result = await saveCatalog(api, session, branch, kind, values, query.data.record);
      if (!result?.id) throw new Error('The demo store did not return the saved record.');
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
      toast.success('Demo catalog saved.');
      navigate(`${catalogPath(kind)}/${result.id}`);
    } catch (failure) {
      setError(requestError(failure));
      setReview(false);
    }
  };
  return (
    <AdminPage title={`${editing ? 'Edit' : 'Add'} ${config.title}`}>
      <QueryState query={query}>
        <Card className="admin-section">
          <Alert severity="info">
            Local demo catalog metadata only. No prices, real account changes or clinical occupancy
            actions.
          </Alert>
          {error && <Alert severity="error">{error}</Alert>}
          <Box component="form" noValidate onSubmit={form.handleSubmit(submit)}>
            <Box className="admin-form-grid">
              {config.fields.map((field) =>
                field.type === 'services' ? (
                  <IncludedServices
                    key={field.name}
                    form={form}
                    options={query.data?.options.services}
                  />
                ) : (
                  <Controller
                    key={field.name}
                    name={field.name}
                    control={form.control}
                    render={({ field: input, fieldState }) => {
                      const options = query.data?.options[field.type];
                      const disabled =
                        review ||
                        ['branch', 'readonly', 'unsupported'].includes(field.type) ||
                        (kind === 'beds' && editing && field.name === 'status');
                      return (
                        <TextField
                          {...input}
                          label={field.label}
                          value={
                            field.type === 'unsupported'
                              ? 'Not supported by current API'
                              : (input.value ?? '')
                          }
                          type={['number', 'integer'].includes(field.type) ? 'number' : 'text'}
                          multiline={field.type === 'textarea'}
                          minRows={field.type === 'textarea' ? 3 : undefined}
                          disabled={disabled}
                          select={
                            Boolean(options || field.options) &&
                            !(kind === 'beds' && editing && field.name === 'status')
                          }
                          slotProps={{ select: { multiple: field.type === 'equipment' } }}
                          error={!!fieldState.error}
                          helperText={fieldState.error?.message}
                        >
                          {(options || field.options)?.map((option) => (
                            <MenuItem key={option.id ?? option} value={option.id ?? option}>
                              {option.name ?? option.label ?? option.roomNumber ?? option}
                            </MenuItem>
                          ))}
                        </TextField>
                      );
                    }}
                  />
                )
              )}
            </Box>
            {review && (
              <Alert severity="warning" sx={{ mt: 2 }}>
                Review these metadata changes before confirming. Package edits create a new
                definition version.
              </Alert>
            )}
            <Stack direction="row" spacing={2} justifyContent="flex-end" sx={{ mt: 3 }}>
              <Button
                disabled={form.formState.isSubmitting}
                onClick={() => (review ? setReview(false) : navigate(-1))}
              >
                {review ? 'Back to Form' : 'Cancel'}
              </Button>
              <Button type="submit" variant="contained" disabled={form.formState.isSubmitting}>
                {form.formState.isSubmitting
                  ? 'Saving...'
                  : review
                    ? 'Confirm Changes'
                    : 'Review Changes'}
              </Button>
            </Stack>
          </Box>
        </Card>
      </QueryState>
    </AdminPage>
  );
}
