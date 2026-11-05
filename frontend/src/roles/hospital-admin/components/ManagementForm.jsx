import { toast } from 'react-hot-toast';
import { useMemo, useState, useEffect } from 'react';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';

import {
  Box,
  Card,
  Alert,
  Stack,
  Button,
  MenuItem,
  Checkbox,
  TextField,
  FormControlLabel,
} from '@mui/material';

import { requestError } from 'src/roles/hospital-admin/services/demoResponse';

import { can, useAdmin } from './AdminContext';
import { AdminPage, QueryState } from './AdminPage';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { read, write, readAll, loadList, directory, staffBase } from '../services/adminService';
import { managementForms, managementSchema, managementPayload } from '../schemas/managementSchema';

const getMonday = () => {
  const date = new Date();
  date.setDate(date.getDate() - ((date.getDay() + 6) % 7));
  return date.toLocaleDateString('en-CA');
};
export function ManagementForm({ mode, self = false }) {
  const { id: routeId } = useParams();
  const [params] = useSearchParams();
  const { api, branch, session } = useAdmin();
  const id = self ? session?.user?.id : routeId;
  const navigate = useNavigate();
  const client = useQueryClient();
  const config = managementForms[mode];
  const [error, setError] = useState('');
  const [confirm, setConfirm] = useState(false);
  const defaults = useMemo(
    () =>
      Object.fromEntries(
        config.fields.map((field) => [field.name, field.type === 'checkbox' ? false : ''])
      ),
    [config]
  );
  const form = useForm({ resolver: zodResolver(managementSchema(mode)), defaultValues: defaults });
  const query = useAdminQuery(
    ['form', mode, id, params.toString()],
    async (ctx) => {
      let record = {};
      const options = {
        workUnit: [
          'Main Building',
          'Outpatient Wing',
          'Diagnostics Block',
          'Front Office',
          'Finance Office',
        ],
      };
      const types = config.fields.map((field) => field.type);
      if (types.includes('staff'))
        options.staff = (await directory(ctx.api, ctx.session, ctx.branch)).map((row) => ({
          value: row.id,
          label: `${row.firstName} ${row.lastName}`,
        }));
      if (types.includes('department'))
        options.department = (
          await readAll(ctx.api, '/api/v1/departments', {
            branchId: ctx.branch.id,
            status: 'ACTIVE',
          })
        ).map((row) => ({ value: row.id, label: row.name }));
      if (types.includes('role'))
        options.role = (await read(ctx.api, `${staffBase}/roles/options`))
          .filter((row) =>
            ['DOCTOR', 'RECEPTIONIST', 'LABORATORY_STAFF', 'RADIOLOGY_STAFF'].includes(
              row.code
            )
          )
          .map((row) => ({ value: row.code, label: row.name }));
      if (types.includes('shift'))
        options.definitions = await read(ctx.api, `${staffBase}/shifts/definitions`, {
          branchId: ctx.branch.id,
        });
      options.shift = options.definitions
        ?.filter((row) => row.status === 'ACTIVE')
        .map((row) => ({ value: row.id, label: row.name }));
      if (mode === 'editStaff') {
        if (!id) throw new Error('Select a staff record.');
        record = await read(ctx.api, `${staffBase}/${id}/profile`);
        record = { ...record, departmentId: record.departments?.[0]?.departmentId || '' };
      }
      if (mode === 'access') {
        if (!id) throw new Error('Select a staff record.');
        record = await read(ctx.api, `${staffBase}/${id}/access`);
        options.accessStatus = [
          ...(can(ctx.session, 'USER_UPDATE') &&
          ['SUSPENDED', 'DISABLED'].includes(record.accountStatus)
            ? ['ACTIVE']
            : []),
          ...(can(ctx.session, 'USER_DISABLE') ? ['SUSPENDED', 'DISABLED'] : []),
        ];
        record = { currentStatus: record.accountStatus, status: params.get('action') || '' };
      }
      if (mode === 'editShift') {
        record = (
          await loadList(ctx.api, ctx.session, ctx.branch, 'shifts', {
            weekStart: params.get('weekStart') || getMonday(),
          })
        ).find((row) => row.id === id);
        if (!record) throw new Error('Shift not found in the selected week.');
      }
      if (mode === 'verifyDocument') {
        record = (await loadList(ctx.api, ctx.session, ctx.branch, 'documents')).find(
          (row) => row.metadataId === id
        );
        if (!record) throw new Error('Document not found.');
        record = {
          ...record,
          currentStatus: record.verificationStatus,
          expiresAt: record.expiresAt?.slice(0, 10) || '',
        };
      }
      if (mode === 'checklist') {
        if (!id) throw new Error('Select staff first.');
        const checklist = await read(ctx.api, `${staffBase}/${id}/checklist`);
        record = {
          task: 'ORIENTATION',
          completed:
            checklist.checkpoints.find((item) => item.key === 'ORIENTATION')?.completed ?? false,
        };
      }
      return { record, options };
    },
    config.permission
  );
  useEffect(() => {
    if (query.data) {
      form.reset({
        ...defaults,
        ...query.data.record,
        userId: query.data.record.userId || params.get('staffId') || '',
        staffId: params.get('staffId') || '',
      });
    }
  }, [query.data, form, defaults, params]);
  const definitionId = form.watch('shiftDefinitionId');
  useEffect(() => {
    const definition = query.data?.options.definitions?.find((row) => row.id === definitionId);
    if (definition) {
      form.setValue('startTime', definition.startTime);
      form.setValue('endTime', definition.endTime);
    }
  }, [definitionId, query.data, form]);
  const submit = async (values) => {
    if (!confirm) {
      setConfirm(true);
      return;
    }
    try {
      setError('');
      let path;
      let method = 'post';
      let payload;
      if (mode === 'uploadDocument') {
        if (!can(session, 'USER_UPDATE'))
          throw new Error('USER_UPDATE is required for staff documents.');
        const contentBase64 = await new Promise((resolve, reject) => {
          const reader = new FileReader();
          reader.onload = () => resolve(String(reader.result).split(',')[1]);
          reader.onerror = () => reject(new Error('Unable to read file.'));
          reader.readAsDataURL(values.file);
        });
        path = `${staffBase}/documents`;
        payload = {
          staffId: values.staffId,
          category: values.category,
          title: values.title,
          fileName: values.file.name,
          mimeType: values.file.type,
          contentBase64,
          issueDate: values.issueDate || null,
          expiresAt: values.expiry ? new Date(`${values.expiry}T23:59:59`).toISOString() : null,
          remarks: values.remarks || '',
          replacesMetadataId: params.get('replaceId') || null,
        };
      } else {
        payload = managementPayload(mode, values);
        const paths = {
          editStaff: `${staffBase}/${id}/profile`,
          access: `${staffBase}/${id}/access/status`,
          role: `${staffBase}/${id}/role`,
          assignShift: `${staffBase}/shifts/assignments`,
          editShift: `${staffBase}/shifts/assignments/${id}`,
          verifyDocument: `${staffBase}/documents/${id}/verify`,
          checklist: `${staffBase}/${id}/checklist`,
          password: '/api/v1/auth/change-password',
          shiftDefinition: `${staffBase}/shifts/definitions`,
        };
        path = paths[mode];
        if (
          ['editStaff', 'access', 'role', 'editShift', 'verifyDocument', 'checklist'].includes(mode)
        )
          method = 'patch';
      }
      await write(
        api,
        method,
        path,
        payload,
        ['assignShift', 'shiftDefinition'].includes(mode) ? { branchId: branch.id } : undefined
      );
      toast.success(
        mode === 'password'
          ? 'Password change simulated. No password was stored or changed.'
          : 'Demo change saved.'
      );
      await client.invalidateQueries({ queryKey: ['hospital-admin'] });
      await client.invalidateQueries({ queryKey: ['owner-doctor-pricing'] });
      if (mode === 'password') {
        navigate('/hospital-admin/profile');
      } else
        navigate(
          '/hospital-admin/' +
            (mode === 'editStaff' || mode === 'role'
              ? `staff/${id}`
              : mode === 'access'
                ? 'access'
                : mode.includes('Shift') || mode === 'shiftDefinition'
                  ? 'shifts'
                  : mode === 'checklist'
                    ? `checklists/${id}`
                    : 'documents')
        );
    } catch (failure) {
      setError(requestError(failure));
      setConfirm(false);
    }
  };
  return (
    <AdminPage title={config.title} permission={config.permission}>
      <QueryState query={query}>
        <Card className="admin-section">
          <Alert severity="info">
            Demo changes are saved locally. No real account, credential or backend record is
            changed.
          </Alert>
          {error && <Alert severity="error">{error}</Alert>}
          <Box component="form" onSubmit={form.handleSubmit(submit)} noValidate>
            <Box className="admin-form-grid">
              {config.fields.map((field) => (
                <Controller
                  key={field.name}
                  name={field.name}
                  control={form.control}
                  render={({ field: input, fieldState }) =>
                    field.type === 'checkbox' ? (
                      <Box>
                        <FormControlLabel
                          control={
                            <Checkbox
                              checked={!!input.value}
                              onChange={(event) => input.onChange(event.target.checked)}
                            />
                          }
                          label={field.label}
                        />
                        {fieldState.error && (
                          <Alert severity="error">{fieldState.error.message}</Alert>
                        )}
                      </Box>
                    ) : field.type === 'file' ? (
                      <TextField
                        type="file"
                        label={field.label}
                        slotProps={{
                          inputLabel: { shrink: true },
                          htmlInput: { accept: '.pdf,.png,.jpg,.jpeg' },
                        }}
                        onChange={(event) => input.onChange(event.target.files?.[0])}
                        error={!!fieldState.error}
                        helperText={fieldState.error?.message || 'PDF, PNG or JPEG. Maximum 5 MB.'}
                      />
                    ) : (
                      <TextField
                        {...input}
                        value={
                          field.type === 'unsupported'
                            ? 'Not supported by current API'
                            : (input.value ?? '')
                        }
                        label={field.label}
                        type={
                          ['password', 'date', 'time', 'email', 'tel'].includes(field.type)
                            ? field.type
                            : 'text'
                        }
                        disabled={['readonly', 'unsupported'].includes(field.type) || confirm}
                        select={!!(query.data?.options[field.type] || field.options)}
                        multiline={field.type === 'textarea'}
                        slotProps={{ inputLabel: { shrink: true } }}
                        error={!!fieldState.error}
                        helperText={fieldState.error?.message}
                      >
                        {(query.data?.options[field.type] || field.options)?.map((option) => (
                          <MenuItem key={option.value ?? option} value={option.value ?? option}>
                            {option.label ?? option}
                          </MenuItem>
                        ))}
                      </TextField>
                    )
                  }
                />
              ))}
            </Box>
            {confirm && (
              <Alert severity="warning" sx={{ mt: 2 }}>
                Review the selected record and values. Confirm to submit this change.
              </Alert>
            )}
            <Stack direction="row" spacing={2} justifyContent="flex-end" sx={{ mt: 3 }}>
              <Button
                disabled={form.formState.isSubmitting}
                onClick={() => (confirm ? setConfirm(false) : navigate(-1))}
              >
                {confirm ? 'Back to Form' : 'Cancel'}
              </Button>
              <Button type="submit" variant="contained" disabled={form.formState.isSubmitting}>
                {form.formState.isSubmitting
                  ? 'Saving...'
                  : confirm
                    ? 'Confirm Change'
                    : 'Review Changes'}
              </Button>
            </Stack>
          </Box>
        </Card>
      </QueryState>
    </AdminPage>
  );
}
