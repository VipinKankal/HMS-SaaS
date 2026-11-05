import { Controller } from 'react-hook-form';

import { MenuItem, TextField } from '@mui/material';

export function StaffFields({ fields, form, options }) {
  return fields.map(([name, label, type]) => (
    <Controller
      key={name}
      name={name}
      control={form.control}
      render={({ field, fieldState }) => {
        if (type === 'file' || type === 'photo')
          return (
            <TextField
              type="file"
              label={label}
              slotProps={{
                inputLabel: { shrink: true },
                htmlInput: {
                  accept: type === 'photo' ? '.png,.jpg,.jpeg' : '.pdf,.png,.jpg,.jpeg',
                },
              }}
              onChange={(event) => {
                const file = event.target.files?.[0];
                if (
                  file &&
                  (file.size > (type === 'photo' ? 1024 * 1024 : 5 * 1024 * 1024) ||
                    !(
                      type === 'photo'
                        ? ['image/jpeg', 'image/png']
                        : ['application/pdf', 'image/jpeg', 'image/png']
                    ).includes(file.type))
                ) {
                  form.setError(name, {
                    message: 'Choose a supported file within the demo size limit.',
                  });
                  return;
                }
                form.clearErrors(name);
                field.onChange(file || null);
              }}
              helperText={
                fieldState.error?.message ||
                (field.value?.name
                  ? `Selected: ${field.value.name}`
                  : type === 'photo'
                    ? 'PNG or JPEG, up to 1 MB.'
                    : 'PDF, PNG or JPEG, up to 5 MB.')
              }
              error={!!fieldState.error}
            />
          );
        const list = options[type];
        const readOnly = ['branch', 'generated', 'indicator'].includes(type);
        return (
          <TextField
            {...field}
            value={
              readOnly
                ? type === 'branch'
                  ? options.branchName
                  : type === 'generated'
                    ? 'Assigned on demo creation'
                    : 'Derived from selected demo role'
                : (field.value ?? '')
            }
            label={label}
            type={['date', 'number', 'email', 'tel'].includes(type) ? type : 'text'}
            multiline={type === 'textarea'}
            minRows={type === 'textarea' ? 3 : undefined}
            select={Array.isArray(list) && !readOnly}
            disabled={readOnly}
            error={!!fieldState.error}
            helperText={fieldState.error?.message}
            slotProps={{ inputLabel: { shrink: true } }}
          >
            {Array.isArray(list) && !readOnly
              ? [
                  <MenuItem key="empty" value="">
                    Select
                  </MenuItem>,
                  ...list.map((option) => (
                    <MenuItem key={option.value ?? option} value={option.value ?? option}>
                      {option.label ?? option}
                    </MenuItem>
                  )),
                ]
              : undefined}
          </TextField>
        );
      }}
    />
  ));
}
