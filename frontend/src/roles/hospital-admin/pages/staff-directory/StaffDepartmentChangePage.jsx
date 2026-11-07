import { useState } from 'react';
import { Link, useParams, useNavigate } from 'react-router-dom';

import { Alert, Button, TextField, Autocomplete } from '@mui/material';

import { useAdmin } from '../../components/AdminContext';
import { useAdminQuery } from '../../hooks/useAdminQuery';
import { directory } from '../../services/adminService';
import { AdminPage, QueryState, DetailsSection } from '../../components/AdminPage';

export default function StaffDepartmentChangePage() {
  const context = useAdmin();
  const { id } = useParams();
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const query = useAdminQuery(
    ['department-change', id],
    (ctx) => directory(ctx.api, ctx.session, ctx.branch),
    'USER_VIEW'
  );
  const staff = query.data || [];
  const person = staff.find((row) => row.id === id);
  const [values, setValues] = useState({
    departmentId: '',
    workUnit: '',
    effectiveDate: new Date().toLocaleDateString('en-CA'),
    reason: '',
  });
  const [review, setReview] = useState(false);
  if (!person) {
    return (
      <AdminPage title="Change Department" permission="USER_UPDATE">
        <Alert severity="error">Staff unavailable in this branch.</Alert>
      </AdminPage>
    );
  }
  return (
    <AdminPage title="Change Department" permission="USER_UPDATE">
      <QueryState query={query}>
        <form
          onSubmit={(event) => {
            event.preventDefault();
            setError('');
            if (!review) {
              setReview(true);
              return;
            }
            setError('Backend department change API is not yet available.');
          }}
        >
          <DetailsSection
            title="Current Assignment"
            value={{
              staff: person.firstName + ' ' + person.lastName,
              branch: context.branch?.name,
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
              options={[]}
              getOptionLabel={(row) => row.name}
              value={null}
              onChange={() => {}}
              renderInput={(params) => <TextField {...params} label="New Department" required disabled />}
              disabled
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
                disabled
              >
                {key === 'workUnit' && []}
              </TextField>
            ))}
            {review && <DetailsSection title="Review Summary" value={values} />}
            <Button type="submit" variant="contained" disabled>
              {review ? 'Confirm Department Change' : 'Review Change'}
            </Button>
            <Button component={Link} to={'/hospital-admin/staff/' + id}>
              Cancel
            </Button>
          </div>
        </form>
      </QueryState>
    </AdminPage>
  );
}
