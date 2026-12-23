import { useState, useEffect } from 'react';
import { Eye, EyeOff, CheckCircle2 } from 'lucide-react';
import { useSearchParams, Link as RouterLink } from 'react-router-dom';
import {
  Box,
  Link,
  Alert,
  Stack,
  Button,
  TextField,
  IconButton,
  Typography,
  InputAdornment,
} from '@mui/material';

import { apiFetch } from '../../../services/apiClient';

export function HospitalForgotPasswordPage() {
  const [searchParams] = useSearchParams();
  const [step, setStep] = useState(searchParams.get('otp') === '1' ? 'otp' : 'email');
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [resetToken, setResetToken] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [cooldownUntil, setCooldownUntil] = useState(0);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    if (!cooldownUntil) return undefined;
    const timer = setInterval(
      () => setSecondsLeft(Math.max(0, Math.ceil((cooldownUntil - Date.now()) / 1000))),
      1000
    );
    return () => clearInterval(timer);
  }, [cooldownUntil]);

  async function post(path, payload) {
    const response = await apiFetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok || body.success === false) {
      const retryAfter = Number(response.headers.get('Retry-After'));
      if (response.status === 429 && Number.isFinite(retryAfter) && retryAfter > 0) {
        const minutes = Math.max(1, Math.ceil(retryAfter / 60));
        throw new Error(
          `Too many attempts. Try again in about ${minutes} minute${minutes === 1 ? '' : 's'}, or wait before requesting another OTP.`
        );
      }
      const failure = new Error(body.error?.message || body.message || 'Request failed. Please try again.');
      failure.code = body.error?.code || body.code;
      throw failure;
    }
    return body.data;
  }

  async function requestOtp(event) {
    event?.preventDefault();
    setBusy(true);
    setError('');
    setNotice('');
    try {
      await post('/api/v1/auth/forgot-password', { email: email.trim() });
      setStep('otp');
      setOtp('');
      setCooldownUntil(Date.now() + 60_000);
      setSecondsLeft(60);
      setNotice('If this email is registered, a six-digit code has been sent.');
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  async function verifyOtp(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    setNotice('');
    try {
      const data = await post('/api/v1/auth/verify-reset-otp', { email: email.trim(), otp });
      setResetToken(data.resetToken);
      setStep('password');
      setOtp('');
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  async function resetPassword(event) {
    event.preventDefault();
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }
    setBusy(true);
    setError('');
    try {
      await post('/api/v1/auth/reset-password', { token: resetToken, newPassword: password });
      setPassword('');
      setConfirmPassword('');
      setResetToken('');
      setStep('success');
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  const passwordAdornment = (
    <InputAdornment position="end">
      <IconButton
        edge="end"
        aria-label={showPassword ? 'Hide password' : 'Show password'}
        onClick={() => setShowPassword((value) => !value)}
      >
        {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
      </IconButton>
    </InputAdornment>
  );

  return (
    <Box sx={{ width: '100%' }}>
      <Stack spacing={3}>
        <Box sx={{ textAlign: 'center' }}>
          {step === 'success' && (
            <CheckCircle2 size={52} color="#22c55e" style={{ marginBottom: 12 }} />
          )}
          <Typography variant="h4">
            {
              {
                email: 'Forgot Password',
                otp: 'Verify OTP',
                password: 'Create New Password',
                success: 'Password Reset Successfully',
              }[step]
            }
          </Typography>
          <Typography color="text.secondary" sx={{ mt: 1 }}>
            {
              {
                email: 'Enter your registered hospital email.',
                otp: email ? `Enter the code sent to ${email}.` : 'Enter your registered email and the code from your email.',
                password: 'Choose a new password for your hospital account.',
                success: 'Your old sessions have been signed out.',
              }[step]
            }
          </Typography>
        </Box>
        {error && <Alert severity="error">{error}</Alert>}
        {notice && <Alert severity="info">{notice}</Alert>}
        {step === 'email' && (
          <Box component="form" onSubmit={requestOtp}>
            <Stack spacing={2.5}>
              <TextField
                label="Registered Email"
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                required
                fullWidth
                autoComplete="email"
              />
              <Button type="submit" variant="contained" size="large" disabled={busy}>
                {busy ? 'Sending...' : 'Send OTP'}
              </Button>
              <Link component={RouterLink} to="/login" align="center">
                Back to Login
              </Link>
            </Stack>
          </Box>
        )}
        {step === 'otp' && (
          <Box component="form" onSubmit={verifyOtp}>
            <Stack spacing={2.5}>
              <TextField
                label="Registered Email"
                type="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                required
                fullWidth
                autoComplete="email"
              />
              <TextField
                label="6-Digit OTP"
                value={otp}
                onChange={(event) => setOtp(event.target.value.replace(/\D/g, '').slice(0, 6))}
                required
                fullWidth
                inputProps={{ inputMode: 'numeric', pattern: '[0-9]{6}', maxLength: 6 }}
              />
              <Button
                type="submit"
                variant="contained"
                size="large"
                disabled={busy || otp.length !== 6}
              >
                {busy ? 'Verifying...' : 'Verify OTP'}
              </Button>
              <Button type="button" onClick={requestOtp} disabled={busy || secondsLeft > 0}>
                Resend OTP{secondsLeft > 0 ? ` (${secondsLeft}s)` : ''}
              </Button>
              <Button
                type="button"
                onClick={() => {
                  setStep('email');
                  setOtp('');
                  setError('');
                  setNotice('');
                }}
              >
                Change Email
              </Button>
            </Stack>
          </Box>
        )}
        {step === 'password' && (
          <Box component="form" onSubmit={resetPassword}>
            <Stack spacing={2.5}>
              <TextField
                label="New Password"
                type={showPassword ? 'text' : 'password'}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
                fullWidth
                autoComplete="new-password"
                slotProps={{ input: { endAdornment: passwordAdornment } }}
              />
              <TextField
                label="Confirm Password"
                type={showPassword ? 'text' : 'password'}
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
                required
                fullWidth
                autoComplete="new-password"
              />
              <Button type="submit" variant="contained" size="large" disabled={busy}>
                {busy ? 'Resetting...' : 'Reset Password'}
              </Button>
            </Stack>
          </Box>
        )}
        {step === 'success' && (
          <Button component={RouterLink} to="/login" variant="contained" size="large">
            Return to Hospital Login
          </Button>
        )}
      </Stack>
    </Box>
  );
}
