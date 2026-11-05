import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Grid from '@mui/material/Grid';
import Radio from '@mui/material/Radio';
import Stack from '@mui/material/Stack';
import Button from '@mui/material/Button';
import Switch from '@mui/material/Switch';
import Divider from '@mui/material/Divider';
import MenuItem from '@mui/material/MenuItem';
import TextField from '@mui/material/TextField';
import RadioGroup from '@mui/material/RadioGroup';
import Typography from '@mui/material/Typography';
import FormControlLabel from '@mui/material/FormControlLabel';

import { DashboardContent } from 'src/layouts/dashboard';

const Field = ({ children }) => <Grid size={{ xs: 12, md: 6 }}>{children}</Grid>;
const Title = ({ children }) => <Typography variant="h6">{children}</Typography>;

function CreateAddOnPlanPage() {
  const navigate = useNavigate();
  const [pricingType, setPricingType] = useState('RECURRING');
  const [status, setStatus] = useState('ACTIVE');
  return (
    <DashboardContent maxWidth="md">
      <Box sx={{ mb: 5 }}>
        <Typography variant="h4">Create Add-on Plan</Typography>
        <Typography variant="body2" color="text.secondary">
          Demo form · no plan is saved
        </Typography>
      </Box>
      <Card component="form" onSubmit={(event) => event.preventDefault()} sx={{ p: 3 }}>
        <Stack spacing={3}>
          <Box>
            <Title>1. Basic Information</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth required label="Add-on Name" />
              </Field>
              <Field>
              </Field>
              <Field>
                <TextField select fullWidth required label="Category" defaultValue="">
                  <MenuItem value="" disabled>
                    Select category
                  </MenuItem>
                  <MenuItem value="VISITS">Visits</MenuItem>
                  <MenuItem value="USERS">Users</MenuItem>
                  <MenuItem value="STORAGE">Storage</MenuItem>
                  <MenuItem value="MODULE">Module</MenuItem>
                </TextField>
              </Field>
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>2. Pricing</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth required type="number" label="Price" inputProps={{ min: 0 }} />
              </Field>
              <Field>
                <TextField select fullWidth required label="Currency" defaultValue="INR">
                  <MenuItem value="INR">INR (₹)</MenuItem>
                  <MenuItem value="USD">USD ($)</MenuItem>
                </TextField>
              </Field>
              <Grid size={{ xs: 12 }}>
                <RadioGroup
                  row
                  value={pricingType}
                  onChange={(event) => setPricingType(event.target.value)}
                >
                  <FormControlLabel value="ONE_TIME" control={<Radio />} label="One-time" />
                  <FormControlLabel value="RECURRING" control={<Radio />} label="Recurring" />
                </RadioGroup>
              </Grid>
              {pricingType === 'RECURRING' && (
                <>
                  <Field>
                    <TextField select fullWidth label="Billing Cycle" defaultValue="MONTHLY">
                      <MenuItem value="MONTHLY">Monthly</MenuItem>
                      <MenuItem value="YEARLY">Yearly</MenuItem>
                      <MenuItem value="CUSTOM">Custom</MenuItem>
                    </TextField>
                  </Field>
                  <Field>
                    <TextField
                      fullWidth
                      type="number"
                      label="Custom Duration (Months)"
                      inputProps={{ min: 1 }}
                    />
                  </Field>
                </>
              )}
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>3. Limits</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth type="number" label="Extra Visits" inputProps={{ min: 0 }} />
              </Field>
              <Field>
                <TextField fullWidth type="number" label="Extra Users" inputProps={{ min: 0 }} />
              </Field>
              <Field>
                <TextField
                  fullWidth
                  type="number"
                  label="Extra Storage (GB)"
                  inputProps={{ min: 0 }}
                />
              </Field>
              <Field>
                <TextField
                  fullWidth
                  type="number"
                  label="Warning Threshold (%)"
                  inputProps={{ min: 0, max: 100 }}
                />
              </Field>
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>4. Eligibility</Title>
            <Grid container spacing={2} sx={{ mt: 1 }}>
              <Field>
                <TextField fullWidth label="Extra Modules" placeholder="OPD, Billing" />
              </Field>
              <Field>
                <TextField
                  fullWidth
                  label="Applicable Base Plans"
                  placeholder="Basic, Professional"
                />
              </Field>
              <Field>
                <TextField select fullWidth label="Reset Policy" defaultValue="BILLING_CYCLE">
                  <MenuItem value="BILLING_CYCLE">Each billing cycle</MenuItem>
                  <MenuItem value="NEVER">Never</MenuItem>
                </TextField>
              </Field>
              <Field>
                <TextField select fullWidth label="Start Policy" defaultValue="IMMEDIATE">
                  <MenuItem value="IMMEDIATE">Immediate</MenuItem>
                  <MenuItem value="NEXT_CYCLE">Next billing cycle</MenuItem>
                </TextField>
              </Field>
              <Field>
                <TextField fullWidth type="number" label="Min Quantity" inputProps={{ min: 1 }} />
              </Field>
              <Field>
                <TextField fullWidth type="number" label="Max Quantity" inputProps={{ min: 1 }} />
              </Field>
            </Grid>
          </Box>
          <Divider />
          <Box>
            <Title>5. Validity & Status</Title>
            <Stack spacing={1} sx={{ mt: 1 }}>
              <FormControlLabel control={<Switch />} label="Stackable" />
              <FormControlLabel control={<Switch />} label="Carry Forward" />
              <FormControlLabel control={<Switch />} label="Auto Renewal" />
              <RadioGroup row value={status} onChange={(event) => setStatus(event.target.value)}>
                <FormControlLabel value="ACTIVE" control={<Radio />} label="Active" />
                <FormControlLabel value="INACTIVE" control={<Radio />} label="Inactive" />
                <FormControlLabel value="DRAFT" control={<Radio />} label="Draft" />
              </RadioGroup>
            </Stack>
          </Box>
          <Divider />
          <Box>
            <Title>6. Description</Title>
            <TextField fullWidth multiline minRows={4} label="Description" sx={{ mt: 1 }} />
          </Box>
          <Stack direction="row" justifyContent="flex-end" spacing={1}>
            <Button color="inherit" onClick={() => navigate('/super-admin/add-on-plans')}>
              Cancel
            </Button>
            <Button type="submit" variant="contained">
              Create Add-on Plan
            </Button>
          </Stack>
        </Stack>
      </Card>
    </DashboardContent>
  );
}
export { CreateAddOnPlanPage };
