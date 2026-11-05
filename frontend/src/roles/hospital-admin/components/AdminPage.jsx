import { Link } from 'react-router-dom';

import {
  Box,
  Card,
  Chip,
  Alert,
  Stack,
  Button,
  Skeleton,
  Typography,
  Breadcrumbs,
} from '@mui/material';

import { DashboardContent } from 'src/layouts/dashboard';
import { requestError } from 'src/roles/hospital-admin/services/demoResponse';

import { can, useAdmin } from './AdminContext';

export function AdminPage({ title, children, action, description, permission }) {
  const { session, branch } = useAdmin();
  return (
    <DashboardContent className="hospital-admin-page">
      <Alert severity="info" sx={{ mb: 2 }}>
        Demo Mode - synthetic records and local changes only. No backend requests or real account
        changes.
      </Alert>
      <Breadcrumbs>
        <Typography component={Link} to="/hospital-admin">
          Hospital Admin
        </Typography>
        <Typography>{title}</Typography>
      </Breadcrumbs>
      <Box className="admin-page-heading">
        <Box>
          <Typography variant="h4">{title}</Typography>
          <Typography color="text.secondary">
            {description || branch?.name || 'Assigned branch workspace'}
          </Typography>
        </Box>
        {action}
      </Box>
      {!session ? (
        <Alert
          severity="info"
          action={
            <Button component={Link} to="/sign-in">
              Sign in
            </Button>
          }
        >
          Sign in to access your authorized branch records.
        </Alert>
      ) : !can(session, permission) ? (
        <Alert severity="error">Permission denied.</Alert>
      ) : !branch ? (
        <Alert severity="error">An assigned branch session is required.</Alert>
      ) : (
        children
      )}
    </DashboardContent>
  );
}
export function QueryState({ query, children }) {
  return query.isPending ? (
    <Skeleton variant="rounded" height={240} />
  ) : query.isError ? (
    <Alert severity="error" action={<Button onClick={() => query.refetch()}>Retry</Button>}>
      {requestError(query.error)}
    </Alert>
  ) : (
    children
  );
}
export function StatusChip({ value }) {
  const text = String(value ?? 'Not provided');
  return (
    <Chip
      size="small"
      label={text.replaceAll('_', ' ')}
      color={
        /^(ACTIVE|ACCEPTED|VERIFIED|COMPLETED|SUCCESS|AVAILABLE)$/.test(text)
          ? 'success'
          : /DISABLED|REJECTED|REVOKED|EXPIRED|SUSPENDED/.test(text)
            ? 'error'
            : /PENDING|IN_PROGRESS|SENT|UNVERIFIED|MAINTENANCE/.test(text)
              ? 'warning'
              : 'default'
      }
    />
  );
}
export function SummaryCards({ entries }) {
  return (
    <Box className="admin-summary-grid">
      {entries.map(([label, value]) => (
        <Card key={label} sx={{ p: 2.5 }}>
          <Typography color="text.secondary">{label}</Typography>
          <Typography variant="h4">{value ?? 'Unavailable'}</Typography>
        </Card>
      ))}
    </Box>
  );
}
const protectedKey = /password|token|secret|storageKey|storagePath|contentBase64|photo/i;
export function DetailsSection({ title, value }) {
  const entries = Object.entries(value ?? {}).filter(([key]) => !protectedKey.test(key));
  return (
    <Card className="admin-section">
      <Typography variant="h6">{title}</Typography>
      {entries.length ? (
        <Box className="admin-details-grid">
          {entries.map(([key, item]) => (
            <Box key={key}>
              <Typography variant="caption" color="text.secondary">
                {key === 'id'
                  ? 'Record ID'
                  : key.replace(/([A-Z])/g, ' $1').replace(/^./, (letter) => letter.toUpperCase())}
              </Typography>
              <Typography component="div" sx={{ overflowWrap: 'anywhere' }}>
                {item == null ? (
                  'Not provided'
                ) : typeof item === 'boolean' ? (
                  item ? (
                    'Yes'
                  ) : (
                    'No'
                  )
                ) : Array.isArray(item) ? (
                  item.map((entry, index) => (
                    <Box key={entry?.id ?? index}>
                      {typeof entry === 'object' ? (
                        <DetailsSection
                          title={entry.label || entry.name || `Record ${index + 1}`}
                          value={entry}
                        />
                      ) : (
                        String(entry)
                      )}
                    </Box>
                  ))
                ) : typeof item === 'object' ? (
                  <DetailsSection value={item} />
                ) : (
                  String(item)
                )}
              </Typography>
            </Box>
          ))}
        </Box>
      ) : (
        <Typography color="text.secondary">No authorized information available.</Typography>
      )}
    </Card>
  );
}
export function SectionQuery({ title, query }) {
  return (
    <Stack spacing={2}>
      <Typography variant="h6">{title}</Typography>
      <QueryState query={query}>
        <DetailsSection value={query.data} />
      </QueryState>
    </Stack>
  );
}
