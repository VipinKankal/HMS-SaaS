import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { login as loginApi } from '../../services/auth';
import { setAuthenticatedSession } from '../../lib/session';
import { useToast } from '../../hooks/useToast';
import { Button } from '../../components/Button';
import { Input } from '../../components/Input';

export default function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const { showToast } = useToast();

  const handleLogin = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    try {
      const auth = await loginApi({ email, password, rememberMe });
      setAuthenticatedSession(auth);
      navigate('/internal/dashboard');
    } catch (err) {
      const apiError = err instanceof Error ? err : new Error(String(err));
      const message = apiError.message || 'Invalid credentials';
      setError(message);
      showToast({
        title: 'Login failed',
        description: message,
        type: 'destructive',
      });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-background flex items-center justify-center p-4">
      <div className="max-w-md w-full space-y-6 p-8 bg-white rounded-xl shadow-xl">
        <h2 className="text-2xl font-bold tracking-tight">Sign in to HMS SaaS</h2>

        <form onSubmit={handleLogin} className="space-y-4">
          <Input
            type="email"
            placeholder="Email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />

          <Input
            type="password"
            placeholder="Password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />

          <div className="flex items-center gap-2">
            <input
              type="checkbox"
              id="remember"
              checked={rememberMe}
              onChange={(e) => setRememberMe(e.target.checked)}
              className="rounded border border-slate-300 py-1 px-2 cursor-pointer"
            />
            <label htmlFor="remember" className="text-sm text-slate-600 cursor-pointer">
              Remember Me
            </label>
          </div>

          {error && (
            <p role="alert" className="text-sm text-red-600">
              {error}
            </p>
          )}

          <Button
            type="submit"
            disabled={loading}
            className="w-full"
          >
            {loading ? 'Signing in...' : 'Sign In'}
          </Button>
        </form>

        <div className="mt-4 text-center">
          <a href="/forgot-password" className="text-sm text-brand-600 hover:text-brand-700">
            Forgot Password?
          </a>
        </div>
      </div>
    </div>
  );
}