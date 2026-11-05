import './StaffDepartmentChangePage.css';

import { useState } from 'react';
import { Link, useParams, useNavigate } from 'react-router-dom';

import { Alert, Button, MenuItem, TextField, Autocomplete } from '@mui/material';

import { useAdmin } from '../../components/AdminContext';
import { useAdminQuery } from '../../hooks/useAdminQuery';
import { demoSnapshot, changeDepartment } from '../../services/adminEnhancements';
import { AdminPage, QueryState, DetailsSection } from '../../components/AdminPage';

export default function StaffDepartmentChangePage() {
  const context = useAdmin();
  const { id } = useParams();
  const navigate = useNavigate();
  const query = useAdminQuery(['department-change', id], (ctx) => demoSnapshot(ctx), 'USER_UPDATE');
  const person = query.data?.staff.find((row) => row.id === id);
  const [values, setValues] = useState({
    departmentId: '',
    workUnit: '',
    effectiveDate: new Date().toLocaleDateString('en-CA'),
    reason: '',
  });
  const workUnits = [
    ...new Set((query.data?.staff || []).map((row) => row.workUnit).filter(Boolean)),
  ];
  const [review, setReview] = useState(false);
  const [error, setError] = useState('');
  return (
    <AdminPage title="Change Department" permission="USER_UPDATE">
      <QueryState query={query}>
        {person ? (
          <form
            onSubmit={(event) => {
              event.preventDefault();
              setError('');
              if (!review) {
                setReview(true);
                return;
              }
              try {
                changeDepartment(context, id, values);
                navigate('/hospital-admin/staff/' + id);
              } catch (failure) {
                setError(failure.message);
                setReview(false);
              }
            }}
          >
            <DetailsSection
              title="Current Assignment"
              value={{
                staff: person.firstName + ' ' + person.lastName,
                branch: context.branch.name,
                department: person.departmentNames,
                workUnit: person.workUnit,
              }}
            />
            <Alert severity="info">
              Same-branch changes apply on the selected effective date. Existing shifts stay
              unchanged; review their department coverage after this change.
            </Alert>
            {error && <Alert severity="error">{error}</Alert>}
            <div className="admin-form-grid">
              <Autocomplete
                options={query.data.departments.filter((row) => row.status === 'ACTIVE')}
                getOptionLabel={(row) => row.name}
                value={query.data.departments.find((row) => row.id === values.departmentId) || null}
                onChange={(_, row) => {
                  setReview(false);
                  setValues({ ...values, departmentId: row?.id || '' });
                }}
                renderInput={(params) => <TextField {...params} label="New Department" required />}
              />
              {['workUnit', 'effectiveDate', 'reason'].map((key) => (
                <TextField
                  key={key}
                  required
                  select={key === 'workUnit'}
                  label={
                    key === 'workUnit'
                      ? 'New Work Unit'
                      : key === 'reason'
                        ? 'Change Reason'
                        : 'Effective Date'
                  }
                  type={key === 'effectiveDate' ? 'date' : 'text'}
                  slotProps={{ inputLabel: { shrink: true } }}
                  multiline={key === 'reason'}
                  value={values[key]}
                  onChange={(event) => {
                    setReview(false);
                    setValues({ ...values, [key]: event.target.value });
                  }}
                >
                  {key === 'workUnit' &&
                    workUnits.map((unit) => (
                      <MenuItem key={unit} value={unit}>
                        {unit}
                      </MenuItem>
                    ))}
                </TextField>
              ))}
            </div>
            {review && <DetailsSection title="Review Summary" value={values} />}
            <Button type="submit" variant="contained">
              {review ? 'Confirm Department Change' : 'Review Change'}
            </Button>
            <Button component={Link} to={'/hospital-admin/staff/' + id}>
              Cancel
            </Button>
          </form>
        ) : (
          <Alert severity="error">Staff unavailable in this branch.</Alert>
        )}
      </QueryState>
    </AdminPage>
  );
}
