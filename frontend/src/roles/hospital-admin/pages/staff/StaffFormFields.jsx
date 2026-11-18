import { Box, MenuItem, TextField, Typography } from '@mui/material';
import { ROLE_FIELDS, STAFF_ROLES } from './staffValidation';

const common = [
  ['firstName', 'First name'], ['middleName', 'Middle name'], ['lastName', 'Last name'],
  ['email', 'Email'], ['phone', 'Mobile number'], ['employeeCode', 'Employee code'],
  ['gender', 'Gender'], ['dateOfBirth', 'Date of birth'], ['joiningDate', 'Joining date'],
  ['employmentType', 'Employment type'], ['residentialAddress', 'Address'],
];
const labels = { qualification: 'Qualification', specialization: 'Specialization', registrationNumber: 'Registration number', medicalCouncil: 'Medical council', registrationJurisdiction: 'Registration jurisdiction', designation: 'Designation', assignedDesk: 'Desk assignment', laboratorySection: 'Laboratory section', imagingExpertise: 'Modality expertise' };

export function StaffFormFields({ values, errors, onChange, readOnly = false, mode = 'create' }) {
  const set = (name) => (event) => onChange(name, event.target.value);
  return <Box className="staff-form-grid">
    <TextField select label="Staff role" value={values.roleCode || ''} onChange={set('roleCode')} error={Boolean(errors.roleCode)} helperText={errors.roleCode} disabled={readOnly} required>
      {STAFF_ROLES.map((role) => <MenuItem key={role.value} value={role.value}>{role.label}</MenuItem>)}
    </TextField>
    {common.filter(([name]) => mode === 'create' ? !['employeeCode', 'gender', 'dateOfBirth', 'joiningDate', 'employmentType', 'residentialAddress'].includes(name) : ['firstName', 'middleName', 'lastName', 'email', 'phone'].includes(name)).map(([name, label]) => <TextField key={name} label={label} type={name.includes('Date') || name === 'dateOfBirth' ? 'date' : name === 'email' ? 'email' : name === 'phone' ? 'tel' : 'text'} value={values[name] || ''} onChange={set(name)} error={Boolean(errors[name])} helperText={errors[name]} InputLabelProps={name.includes('Date') || name === 'dateOfBirth' ? { shrink: true } : undefined} multiline={name === 'residentialAddress'} minRows={name === 'residentialAddress' ? 3 : undefined} disabled={readOnly} required={['firstName', 'lastName', 'email', 'phone'].includes(name)} />)}
    <Typography className="staff-form-section" variant="h6">Role-specific information</Typography>
    {mode === 'create' && <>
      <TextField select label="Gender" value={values.gender || ''} onChange={set('gender')}><MenuItem value="UNDISCLOSED">Undisclosed</MenuItem><MenuItem value="FEMALE">Female</MenuItem><MenuItem value="MALE">Male</MenuItem><MenuItem value="OTHER">Other</MenuItem></TextField>
      <TextField label="Date of birth" type="date" value={values.dateOfBirth || ''} onChange={set('dateOfBirth')} InputLabelProps={{ shrink: true }} />
      <TextField label="Residential address" value={values.residentialAddress || ''} onChange={set('residentialAddress')} multiline minRows={2} />
      <TextField select label="Employment type" value={values.employmentType || 'FULL_TIME'} onChange={set('employmentType')} required>{['FULL_TIME', 'PART_TIME', 'CONTRACT', 'VISITING'].map((value) => <MenuItem key={value} value={value}>{value.replace('_', ' ')}</MenuItem>)}</TextField>
      <TextField label="Joining date" type="date" value={values.joiningDate || ''} onChange={set('joiningDate')} InputLabelProps={{ shrink: true }} />
      {(ROLE_FIELDS[values.roleCode] || []).filter((name) => name !== 'designation').map((name) => <TextField key={name} label={labels[name] || name} value={values[name] || ''} onChange={set(name)} error={Boolean(errors[name])} helperText={errors[name]} disabled={readOnly} required={name === 'qualification'} />)}
      <TextField label="Designation" value={values.designation || ''} onChange={set('designation')} error={Boolean(errors.designation)} helperText={errors.designation} required />
    </>}
  </Box>;
}
