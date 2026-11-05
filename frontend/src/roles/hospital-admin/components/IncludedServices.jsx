import { Controller, useFieldArray } from 'react-hook-form';

import { Box, Button, MenuItem, TextField, Typography } from '@mui/material';

export function IncludedServices({ form, options = [] }) {
  const { fields, append, remove } = useFieldArray({
    control: form.control,
    name: 'includedServices',
  });
  return (
    <Box className="admin-full-width">
      <Typography variant="h6">Included Services</Typography>
      {fields.map((field, index) => (
        <Box className="admin-toolbar" key={field.id}>
          <Controller
            name={`includedServices.${index}.serviceId`}
            control={form.control}
            render={({ field: input, fieldState }) => (
              <TextField
                label="Authorized Service"
                value={`${form.watch(`includedServices.${index}.serviceType`)}:${input.value}`}
                select
                onChange={(event) => {
                  const [type, id] = event.target.value.split(':');
                  input.onChange(id);
                  form.setValue(`includedServices.${index}.serviceType`, type);
                }}
                error={!!fieldState.error}
                helperText={fieldState.error?.message}
              >
                {options.map((option) => (
                  <MenuItem
                    key={`${option.type}:${option.id}`}
                    value={`${option.type}:${option.id}`}
                  >
                    {option.type}: {option.name}
                  </MenuItem>
                ))}
              </TextField>
            )}
          />
          <TextField
            {...form.register(`includedServices.${index}.quantity`)}
            type="number"
            label="Quantity"
            slotProps={{ htmlInput: { min: 1 } }}
          />
          <TextField
            {...form.register(`includedServices.${index}.coverageNotes`)}
            label="Coverage Notes"
          />
          <Button onClick={() => remove(index)}>Remove</Button>
        </Box>
      ))}
      <Button
        onClick={() =>
          append({ serviceType: 'LAB', serviceId: '', quantity: 1, coverageNotes: '' })
        }
      >
        Add Included Service
      </Button>
      <Typography color="error">
        {form.formState.errors.includedServices?.message ||
          form.formState.errors.includedServices?.root?.message}
      </Typography>
    </Box>
  );
}
