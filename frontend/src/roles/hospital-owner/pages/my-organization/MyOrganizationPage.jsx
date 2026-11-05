import './MyOrganizationPage.css';

import { useState } from 'react';
import { Link } from 'react-router-dom';

import {
  Box,
  Tab,
  Card,
  Chip,
  Tabs,
  Alert,
  Stack,
  Avatar,
  Button,
  Drawer,
  TextField,
  Typography,
  LinearProgress,
} from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';

import { usePageSearch } from 'src/components/search/PageSearchContext';

import {
  saveProfile,
  exportProfile,
  profileLabels,
  editableFields,
  validateProfile,
  loadOrganization,
  readinessPercent,
  profileCompletion,
} from '../../demo/organizationDemoService';

export function MyOrganizationPage() {
  const [loaded] = useState(() => {
    try {
      return { data: loadOrganization() };
    } catch (error) {
      return { error: error.message };
    }
  });
  const [data, setData] = useState(loaded.data);
  const [tab, setTab] = useState(0);
  const filter = 'All';
  const { query: search } = usePageSearch();
  const [draft, setDraft] = useState(null);
  const [errors, setErrors] = useState({});
  const [notice, setNotice] = useState('');
  const [failure, setFailure] = useState('');
  if (!data)
    return (
      <DashboardContent>
        <Alert severity="error">{loaded.error}</Alert>
      </DashboardContent>
    );
  const { profile, branches, activity } = data;
  const completion = profileCompletion(profile);
  const active = branches.filter((b) => b.status === 'Active').length;
  const loggedIn = branches.filter((b) => b.admin.firstLoginAt).length;
  const filtered = branches.filter(
    (b) =>
      (filter === 'All' || b.status === filter) &&
      `${b.name} ${b.id} ${b.city}`.toLowerCase().includes(search.toLowerCase())
  );
  const details = (keys) => (
    <Box component="dl" className="owner-org-details">
      {keys.map((key) => (
        <Box key={key}>
          <Typography component="dt" variant="body2" color="text.secondary">
            {profileLabels[key]}
          </Typography>
          <Typography component="dd" variant="body2">
            {profile[key] || 'Not provided'}
          </Typography>
        </Box>
      ))}
    </Box>
  );
  const section = (title, content, action) => (
    <Card className="owner-org-card">
      <Stack direction="row" justifyContent="space-between" alignItems="center" gap={1}>
        <Typography variant="h6">{title}</Typography>
        {action}
      </Stack>
      {content}
    </Card>
  );
  const branchList = (items, readiness = false) => (
    <Stack spacing={2}>
      {items.map((branch) => (
        <Box className="owner-org-branch" key={branch.id}>
          <Box sx={{ flex: 1, minWidth: 0 }}>
            <Typography variant="subtitle2">{branch.name}</Typography>
            <Typography variant="body2" color="text.secondary">
              {branch.id} - {branch.city} -{' '}
              {branch.parentId ? `Reports to ${branch.parentId}` : 'Head office'}
            </Typography>
            {readiness && (
              <Box sx={{ mt: 1 }}>
                <Typography variant="caption">
                  Setup completion - {readinessPercent(branch)}%
                </Typography>
                <LinearProgress
                  aria-label={`${branch.name} setup completion`}
                  variant="determinate"
                  value={readinessPercent(branch)}
                />
              </Box>
            )}
          </Box>
          <Chip
            size="small"
            label={branch.status}
            color={branch.status === 'Active' ? 'success' : 'warning'}
            variant="soft"
          />
          <Button
            component={Link}
            to={`/hospital-owner/organization/branches/${encodeURIComponent(branch.id)}`}
            size="small"
          >
            View Branch
          </Button>
        </Box>
      ))}
      {!items.length && (
        <Typography color="text.secondary">No branches match your filters.</Typography>
      )}
    </Stack>
  );
  const activityList = (items) => (
    <Stack spacing={2}>
      {items.map((item) => (
        <Box className="owner-org-activity" key={item.id}>
          <Typography variant="body2">{item.message}</Typography>
          <Typography variant="caption" color="text.secondary">
            {new Date(item.at).toLocaleString('en-IN')}
          </Typography>
        </Box>
      ))}
      {!items.length && (
        <Typography color="text.secondary">No organization activity yet.</Typography>
      )}
    </Stack>
  );
  const download = () => {
    try {
      const url = URL.createObjectURL(
        new Blob([JSON.stringify(exportProfile(data), null, 2)], { type: 'application/json' })
      );
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = 'organization-demo-profile.json';
      anchor.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      setNotice('Demo profile exported.');
    } catch {
      setFailure('Profile export failed. Please try again.');
    }
  };
  const submit = (event) => {
    event.preventDefault();
    const nextErrors = validateProfile(draft);
    setErrors(nextErrors);
    if (Object.keys(nextErrors).length) return;
    try {
      setData(saveProfile(draft));
      setDraft(null);
      setNotice('Profile saved on this device.');
      setFailure('');
    } catch (error) {
      setFailure(error.message);
    }
  };
  return (
    <DashboardContent>
      <Box className="owner-org-header">
        <Box>
          <Typography variant="h4">My Organization</Typography>
          <Typography color="text.secondary">Your hospital network, at a glance</Typography>
        </Box>
        <Stack direction="row" gap={1}>
          <Button
            variant="outlined"
            onClick={() => {
              setDraft({ ...profile });
              setErrors({});
              setFailure('');
            }}
          >
            Edit Profile
          </Button>
          <Button variant="contained" color="inherit" onClick={download}>
            Export Profile
          </Button>
        </Stack>
      </Box>
      <Alert severity="info" sx={{ mb: 3 }}>
        Demo Mode - Sample data is stored on this device. Subscription activation requires the
        eligible Hospital Admin first login.
      </Alert>
      {notice && (
        <Alert severity="success" onClose={() => setNotice('')} sx={{ mb: 2 }}>
          {notice}
        </Alert>
      )}
      {failure && (
        <Alert severity="error" onClose={() => setFailure('')} sx={{ mb: 2 }}>
          {failure}
        </Alert>
      )}
      <Card className="owner-org-identity">
        <Avatar
          variant="rounded"
          sx={{ width: 72, height: 72, bgcolor: 'primary.main', fontSize: 32 }}
          aria-label="Hospital monogram"
        >
          {profile.hospitalName?.slice(0, 1) || 'H'}
        </Avatar>
        <Box sx={{ flex: 1 }}>
          <Stack direction="row" alignItems="center" gap={1} flexWrap="wrap">
            <Typography variant="h5">{profile.hospitalName}</Typography>
            <Chip
              label={data.status}
              size="small"
              color={data.status === 'Active' ? 'success' : 'default'}
            />
          </Stack>
          <Typography variant="body2" color="text.secondary">
            {profile.hospitalCode} - {profile.city}, {profile.state}
          </Typography>
        </Box>
        <Box className="owner-org-completion">
          <Typography variant="subtitle2">Profile completion - {completion}%</Typography>
          <LinearProgress
            aria-label="Profile completion"
            variant="determinate"
            value={completion}
            sx={{ my: 1, height: 7, borderRadius: 1 }}
          />
          <Typography variant="caption" color="text.secondary">
            Keep your hospital information up to date
          </Typography>
        </Box>
      </Card>
      <Box className="owner-org-kpis">
        {[
          ['Total Branches', branches.length, 'Across your organization', 'primary'],
          ['Active Branches', active, 'Operational branches', 'success'],
          [
            'Pending Setup',
            branches.filter((b) => b.status === 'Pending Setup').length,
            'Awaiting setup completion',
            'warning',
          ],
          ['Admin Logged In', loggedIn, 'First login completed', 'info'],
        ].map(([label, value, caption, color]) => (
          <Card className="owner-org-kpi" key={label}>
            <Box sx={{ bgcolor: `${color}.main`, width: 32, height: 5, borderRadius: 1, mb: 2 }} />
            <Typography variant="body2" color="text.secondary">
              {label}
            </Typography>
            <Typography variant="h3" sx={{ my: 1 }}>
              {value}
            </Typography>
            <Typography variant="caption" color="text.secondary">
              {caption}
            </Typography>
          </Card>
        ))}
      </Box>
      <Tabs
        value={tab}
        onChange={(_, value) => setTab(value)}
        variant="scrollable"
        allowScrollButtonsMobile
        className="owner-org-tabs"
        aria-label="Organization sections"
      >
        {[
          'Overview',
          'Profile & Legal',
          'Branch Hierarchy',
          'Branch Readiness',
          'Activity History',
        ].map((label, index) => (
          <Tab
            key={label}
            id={`org-tab-${index}`}
            aria-controls={`org-panel-${index}`}
            label={label}
          />
        ))}
      </Tabs>
      <Box role="tabpanel" id={`org-panel-${tab}`} aria-labelledby={`org-tab-${tab}`}>
        {tab === 0 && (
          <Box className="owner-org-dashboard">
            {section(
              'Hospital Profile Summary',
              details([
                'hospitalName',
                'hospitalType',
                'establishedYear',
                'officialEmail',
                'contactNumber',
                'city',
              ])
            )}
            {section(
              'Legal & Registration Summary',
              details(['licenseNumber', 'gstin', 'hospitalCode', 'country'])
            )}
            {section(
              'Organization & Branch Hierarchy',
              branchList(branches.slice(0, 3)),
              <Button size="small" onClick={() => setTab(2)}>
                View all
              </Button>
            )}
            {section(
              'Branch Readiness Summary',
              <>
                <Typography variant="body2" color="text.secondary">
                  {branches.filter((b) => readinessPercent(b) === 100).length} of {branches.length}{' '}
                  branches have completed setup
                </Typography>
                {branchList(
                  branches.filter((b) => readinessPercent(b) < 100),
                  true
                )}
              </>,
              <Button size="small" onClick={() => setTab(3)}>
                View all
              </Button>
            )}
            <Box className="owner-org-wide">
              {section(
                'Recent Organization Activity',
                activityList(activity.slice(0, 3)),
                <Button size="small" onClick={() => setTab(4)}>
                  View history
                </Button>
              )}
            </Box>
          </Box>
        )}
        {tab === 1 && (
          <Box className="owner-org-dashboard">
            {section(
              'Hospital Profile',
              details(['hospitalName', 'hospitalCode', 'hospitalType', 'establishedYear'])
            )}
            {section('Legal & Registration', details(['licenseNumber', 'gstin']))}
            {section(
              'Contact & Address',
              details([
                'officialEmail',
                'contactNumber',
                'website',
                'address',
                'city',
                'state',
                'pinCode',
                'country',
              ])
            )}
            {section(
              'Hospital Owner',
              details(['ownerName', 'ownerEmail', 'ownerMobile', 'notes'])
            )}
          </Box>
        )}
        {(tab === 2 || tab === 3) &&
          section(
            tab === 2 ? 'Organization & Branch Hierarchy' : 'Branch Readiness',
            <>
              {branchList(filtered, tab === 3)}
            </>
          )}
        {tab === 4 && section('Organization Activity History', activityList(activity))}
      </Box>
      <Drawer
        anchor="right"
        open={!!draft}
        onClose={() => setDraft(null)}
        slotProps={{
          paper: {
            sx: { width: { xs: '100%', sm: 520 } },
            role: 'dialog',
            'aria-modal': true,
            'aria-labelledby': 'edit-profile-title',
          },
        }}
      >
        <Box component="form" onSubmit={submit} className="owner-org-editor" noValidate>
          <Stack direction="row" justifyContent="space-between" alignItems="center">
            <Typography variant="h6" id="edit-profile-title">
              Edit Organization Profile
            </Typography>
            <Button onClick={() => setDraft(null)}>Close</Button>
          </Stack>
          <Typography variant="body2" color="text.secondary">
            Demo Mode - Organization code is read-only. Changes are saved locally.
          </Typography>
          {failure && <Alert severity="error">{failure}</Alert>}
          {draft &&
            editableFields.map((key) => (
              <TextField
                key={key}
                label={profileLabels[key]}
                value={draft[key] || ''}
                required={!['notes', 'website', 'gstin'].includes(key)}
                type={key.toLowerCase().includes('email') ? 'email' : 'text'}
                multiline={['address', 'notes'].includes(key)}
                minRows={key === 'notes' ? 3 : undefined}
                error={!!errors[key]}
                helperText={errors[key]}
                onChange={(e) => setDraft({ ...draft, [key]: e.target.value })}
              />
            ))}
          <Stack direction="row" justifyContent="flex-end" gap={1}>
            <Button onClick={() => setDraft(null)}>Cancel</Button>
            <Button type="submit" variant="contained">
              Save Changes
            </Button>
          </Stack>
        </Box>
      </Drawer>
    </DashboardContent>
  );
}
