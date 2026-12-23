import { useState } from 'react';
import { MailCheck } from 'lucide-react';
import { useNavigate, useSearchParams, Link as RouterLink } from 'react-router-dom';
import {
  Box,
  Card,
  Alert,
  Stack,
  Button,
  Typography,
  CardContent,
  CircularProgress,
} from '@mui/material';

import { AuthLayout } from '../layouts/auth';
import { apiFetch } from '../services/apiClient';

export function EmailChangeVerificationPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [loading, setLoading] = useState(false);
  const [verified, setVerified] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const verifyEmail = async () => {
    setLoading(true);
    setError('');
    try {
      const response = await apiFetch('/api/v1/auth/email-change/verify', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token }),
      });
      const body = await response.json();
      if (!response.ok || body.success === false) {
        throw new Error(body.error?.message || body.message || 'Unable to verify this email change.');
      }
      setVerified(true);
    } catch (requestError) {
      setError(requestError.message || 'Unable to verify this email change.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout>
      <Card sx={{ maxWidth: 440, mx: 'auto', mt: 8 }}>
        <CardContent>
          <Stack spacing={2} alignItems="center">
            <MailCheck size={30} aria-hidden="true" />
            <Typography variant="h5">Verify your email address</Typography>
            {verified ? (
              <>
                <Alert severity="success">
                  Your email address is verified. You can now sign in with the new address.
                </Alert>
                <Button variant="contained" onClick={() => navigate('/login')} fullWidth>
                  Go to login
                </Button>
              </>
            ) : (
              <>
                {error && <Alert severity="error">{error}</Alert>}
                {!token && (
                  <Alert severity="error">
                    This verification link is missing its token. Request a new email change.
                  </Alert>
                )}
                <Typography variant="body2" textAlign="center">
                  Confirm that you want to use the new email address for your HMS account.
                </Typography>
                <Box width="100%">
                  <Button
                    variant="contained"
                    onClick={verifyEmail}
                    disabled={loading || !token}
                    fullWidth
                  >
                    {loading ? <CircularProgress size={20} /> : 'Verify email address'}
                  </Button>
                </Box>
                <Button component={RouterLink} to="/login" disabled={loading}>
                  Return to login
                </Button>
              </>
            )}
          </Stack>
        </CardContent>
      </Card>
    </AuthLayout>
  );
}
